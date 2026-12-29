package com.spendee.service;

import com.spendee.dto.MonthlySavingsDto.MonthlyDeductionBreakdown;
import com.spendee.dto.MonthlySavingsDto.MonthlySavingsClosureDto;
import com.spendee.dto.MonthlySavingsDto.SavingsSummaryResponse;
import com.spendee.exception.BusinessValidationException;
import com.spendee.model.*;
import com.spendee.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class MonthlySavingsService {

    private static final Logger log = LoggerFactory.getLogger(MonthlySavingsService.class);

    private final TransactionRepository transactionRepository;
    private final SavingsContributionRepository contributionRepository;
    private final ExpenseSplitRepository splitRepository;
    private final MonthlySavingsClosureRepository closureRepository;
    private final UserRepository userRepository;
    private final RecurringExpenseService recurringExpenseService;
    private final NotificationService notificationService;
    private final ValidationService validationService;

    public MonthlySavingsService(
            TransactionRepository transactionRepository,
            SavingsContributionRepository contributionRepository,
            ExpenseSplitRepository splitRepository,
            MonthlySavingsClosureRepository closureRepository,
            UserRepository userRepository,
            RecurringExpenseService recurringExpenseService,
            NotificationService notificationService,
            ValidationService validationService) {
        this.transactionRepository = transactionRepository;
        this.contributionRepository = contributionRepository;
        this.splitRepository = splitRepository;
        this.closureRepository = closureRepository;
        this.userRepository = userRepository;
        this.recurringExpenseService = recurringExpenseService;
        this.notificationService = notificationService;
        this.validationService = validationService;
    }

    @Transactional(readOnly = true)
    public MonthlyDeductionBreakdown computeBreakdown(User user, YearMonth ym) {
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        BigDecimal loggedIncome = scale(transactionRepository.sumAmountByUserAndTypeBetween(
                user.getId(), TransactionType.INCOME, start, end));
        BigDecimal profileIncome = scale(BigDecimal.valueOf(validationService.parseDoubleOrZero(user.getIncome())));
        BigDecimal effectiveIncome = loggedIncome.compareTo(BigDecimal.ZERO) > 0 ? loggedIncome : profileIncome;

        BigDecimal regularExpenses = scale(transactionRepository.sumRegularExpenseBetween(user.getId(), start, end));
        BigDecimal recurringExpenses = scale(transactionRepository.sumRecurringExpenseBetween(user.getId(), start, end));
        BigDecimal savingsContributions = scale(contributionRepository.sumAmountByUserBetween(user.getId(), start, end));
        BigDecimal splitExpenses = scale(splitRepository.sumUserShareBetween(user.getId(), start, end));

        BigDecimal totalDeductions = scale(regularExpenses
                .add(recurringExpenses)
                .add(savingsContributions)
                .add(splitExpenses));

        BigDecimal remainingIncome = scale(effectiveIncome.subtract(totalDeductions));
        BigDecimal rolloverEligible = remainingIncome.max(BigDecimal.ZERO);

        return new MonthlyDeductionBreakdown(
                ym.toString(),
                effectiveIncome,
                regularExpenses,
                recurringExpenses,
                savingsContributions,
                splitExpenses,
                totalDeductions,
                remainingIncome,
                rolloverEligible
        );
    }

    @Transactional(readOnly = true)
    public BigDecimal sumAllSavingsContributions(Integer userId) {
        return scale(contributionRepository.sumAllAmountByUser(userId));
    }

    @Transactional(readOnly = true)
    public BigDecimal sumAllSplitExpenses(Integer userId) {
        return scale(splitRepository.sumAllUserShare(userId));
    }

    @Transactional
    public SavingsSummaryResponse getSummary(User user) {
        recurringExpenseService.processDueForUser(user);
        processPendingMonthClosures(user);

        User refreshed = userRepository.findById(user.getId()).orElse(user);
        YearMonth currentYm = YearMonth.now();
        MonthlyDeductionBreakdown current = computeBreakdown(refreshed, currentYm);
        List<MonthlySavingsClosureDto> history = closureRepository
                .findByUserIdOrderByClosureMonthDesc(refreshed.getId())
                .stream()
                .map(this::toDto)
                .toList();

        return new SavingsSummaryResponse(
                scale(refreshed.getTotalSavings()),
                current,
                history,
                validationService.extractCurrencySymbol(refreshed.getCurrency())
        );
    }

    @Transactional
    public int processPendingMonthClosures(User user) {
        YearMonth currentYm = YearMonth.now();
        YearMonth lastCompleted = currentYm.minusMonths(1);

        LocalDate earliest = findEarliestActivityDate(user.getId());
        if (earliest == null) {
            return 0;
        }

        YearMonth cursor = YearMonth.from(earliest);
        int closedCount = 0;
        int guard = 0;
        while (!cursor.isAfter(lastCompleted) && guard < 120) {
            guard++;
            if (!closureRepository.existsByUserIdAndClosureMonth(user.getId(), cursor.toString())
                    && hasActivityInMonth(user.getId(), cursor)) {
                closeMonthInternal(user, cursor);
                closedCount++;
            }
            cursor = cursor.plusMonths(1);
        }
        return closedCount;
    }

    @Transactional
    public MonthlySavingsClosureDto closeMonthManually(User user, String monthParam) {
        YearMonth currentYm = YearMonth.now();
        YearMonth targetYm;
        if (monthParam == null || monthParam.isBlank()) {
            targetYm = currentYm.minusMonths(1);
        } else {
            try {
                targetYm = YearMonth.parse(monthParam.trim());
            } catch (Exception e) {
                throw new BusinessValidationException("Invalid month format. Expected YYYY-MM.");
            }
        }
        if (!targetYm.isBefore(currentYm)) {
            throw new BusinessValidationException("Only completed past months can be closed and rolled into total savings.");
        }

        recurringExpenseService.processDueForUser(user);
        Optional<MonthlySavingsClosure> existing = closureRepository
                .findByUserIdAndClosureMonth(user.getId(), targetYm.toString());
        if (existing.isPresent()) {
            return toDto(existing.get());
        }
        return toDto(closeMonthInternal(user, targetYm));
    }

    @Transactional
    public int closePreviousMonthForAllUsers() {
        YearMonth prevYm = YearMonth.now().minusMonths(1);
        List<User> users = userRepository.findAll();
        int closed = 0;
        for (User user : users) {
            try {
                recurringExpenseService.processDueForUser(user);
                if (!closureRepository.existsByUserIdAndClosureMonth(user.getId(), prevYm.toString())) {
                    MonthlyDeductionBreakdown b = computeBreakdown(user, prevYm);
                    if (b.income().compareTo(BigDecimal.ZERO) > 0 || b.totalDeductions().compareTo(BigDecimal.ZERO) > 0) {
                        closeMonthInternal(user, prevYm);
                        closed++;
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed to close monthly savings for user {} month {}: {}", user.getId(), prevYm, ex.getMessage());
            }
        }
        return closed;
    }

    private MonthlySavingsClosure closeMonthInternal(User user, YearMonth ym) {
        User managedUser = userRepository.findById(user.getId()).orElse(user);
        MonthlyDeductionBreakdown b = computeBreakdown(managedUser, ym);

        MonthlySavingsClosure closure = new MonthlySavingsClosure();
        closure.setUser(managedUser);
        closure.setClosureMonth(ym.toString());
        closure.setIncomeAmount(b.income());
        closure.setRegularExpensesAmount(b.regularExpenses());
        closure.setRecurringExpensesAmount(b.recurringExpenses());
        closure.setSavingsContributionsAmount(b.savingsContributions());
        closure.setSplitExpensesAmount(b.splitExpenses());
        closure.setTotalDeductionsAmount(b.totalDeductions());
        closure.setRolledOverAmount(b.rolloverEligible());
        MonthlySavingsClosure saved = closureRepository.save(closure);

        if (b.rolloverEligible().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal nextTotal = scale(managedUser.getTotalSavings().add(b.rolloverEligible()));
            managedUser.setTotalSavings(nextTotal);
            userRepository.save(managedUser);
            user.setTotalSavings(nextTotal);

            String sym = validationService.extractCurrencySymbol(managedUser.getCurrency());
            notificationService.createIfAbsent(
                    managedUser,
                    "Monthly Savings Rolled Over",
                    sym + b.rolloverEligible() + " remaining from " + ym + " was added to your Total Savings ("
                            + sym + nextTotal + ").",
                    NotificationType.MONTHLY_SAVINGS_ROLLOVER,
                    NotificationSeverity.SUCCESS,
                    "SAVINGS_ROLLOVER:" + managedUser.getId() + ":" + ym
            );
        }
        return saved;
    }

    private boolean hasActivityInMonth(Integer userId, YearMonth ym) {
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        if (scale(transactionRepository.sumAmountByUserAndTypeBetween(userId, TransactionType.INCOME, start, end))
                .compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        if (scale(transactionRepository.sumAmountByUserAndTypeBetween(userId, TransactionType.EXPENSE, start, end))
                .compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        if (scale(contributionRepository.sumAmountByUserBetween(userId, start, end))
                .compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        return scale(splitRepository.sumUserShareBetween(userId, start, end))
                .compareTo(BigDecimal.ZERO) > 0;
    }

    private LocalDate findEarliestActivityDate(Integer userId) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate tx = transactionRepository.findEarliestTransactionDate(userId);
        if (tx != null) dates.add(tx);
        LocalDate contrib = contributionRepository.findEarliestContributionDate(userId);
        if (contrib != null) dates.add(contrib);
        LocalDate split = splitRepository.findEarliestUserSplitDate(userId);
        if (split != null) dates.add(split);
        return dates.stream().min(LocalDate::compareTo).orElse(null);
    }

    private MonthlySavingsClosureDto toDto(MonthlySavingsClosure c) {
        return new MonthlySavingsClosureDto(
                c.getId(),
                c.getClosureMonth(),
                scale(c.getIncomeAmount()),
                scale(c.getRegularExpensesAmount()),
                scale(c.getRecurringExpensesAmount()),
                scale(c.getSavingsContributionsAmount()),
                scale(c.getSplitExpensesAmount()),
                scale(c.getTotalDeductionsAmount()),
                scale(c.getRolledOverAmount()),
                c.getClosedAt()
        );
    }

    private BigDecimal scale(BigDecimal val) {
        return (val != null ? val : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
