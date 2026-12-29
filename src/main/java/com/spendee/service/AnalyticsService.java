package com.spendee.service;

import com.spendee.dto.AnalyticsResponse;
import com.spendee.dto.AnalyticsResponse.*;
import com.spendee.model.PaymentMethod;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.repository.ExpenseSplitRepository;
import com.spendee.repository.SavingsContributionRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AnalyticsService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter MONTH_LABEL_FMT = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_LABEL_FMT = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    private final TransactionRepository transactionRepository;
    private final SavingsContributionRepository contributionRepository;
    private final ExpenseSplitRepository splitRepository;
    private final LegacyExpenseSyncService legacyExpenseSyncService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final ValidationService validationService;

    public AnalyticsService(
            TransactionRepository transactionRepository,
            SavingsContributionRepository contributionRepository,
            ExpenseSplitRepository splitRepository,
            LegacyExpenseSyncService legacyExpenseSyncService,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            ValidationService validationService) {
        this.transactionRepository = transactionRepository;
        this.contributionRepository = contributionRepository;
        this.splitRepository = splitRepository;
        this.legacyExpenseSyncService = legacyExpenseSyncService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.validationService = validationService;
    }

    @Transactional
    public AnalyticsResponse getAnalytics(User user, String monthParam) {
        legacyExpenseSyncService.syncForUser(user);
        String month = budgetAndDailyLimitService.resolveMonth(monthParam);
        YearMonth ym = YearMonth.parse(month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        LocalDate today = LocalDate.now();

        BigDecimal todaySpent = transactionRepository.sumAmountByUserAndTypeBetween(
                user.getId(), TransactionType.EXPENSE, today, today)
                .add(contributionRepository.sumAmountByUserBetween(user.getId(), today, today))
                .add(splitRepository.sumUserShareBetween(user.getId(), today, today))
                .setScale(2, RoundingMode.HALF_UP);

        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = weekStart.plusDays(6);
        BigDecimal weekSpent = transactionRepository.sumAmountByUserAndTypeBetween(
                user.getId(), TransactionType.EXPENSE, weekStart, weekEnd)
                .add(contributionRepository.sumAmountByUserBetween(user.getId(), weekStart, weekEnd))
                .add(splitRepository.sumUserShareBetween(user.getId(), weekStart, weekEnd))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal monthTxSpent = transactionRepository.sumAmountByUserAndTypeBetween(
                user.getId(), TransactionType.EXPENSE, start, end).setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthContributions = contributionRepository.sumAmountByUserBetween(
                user.getId(), start, end).setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthSplits = splitRepository.sumUserShareBetween(
                user.getId(), start, end).setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthSpent = monthTxSpent.add(monthContributions).add(monthSplits)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal loggedIncome = transactionRepository.sumAmountByUserAndTypeBetween(
                user.getId(), TransactionType.INCOME, start, end).setScale(2, RoundingMode.HALF_UP);
        BigDecimal profileIncome = BigDecimal.valueOf(validationService.parseDoubleOrZero(user.getIncome()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal effectiveIncome = loggedIncome.compareTo(BigDecimal.ZERO) > 0 ? loggedIncome : profileIncome;

        BigDecimal monthSavings = effectiveIncome.subtract(monthSpent).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal savingsPct = effectiveIncome.compareTo(BigDecimal.ZERO) > 0
                ? monthSavings.multiply(HUNDRED).divide(effectiveIncome, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        int daysElapsed;
        YearMonth currentYm = YearMonth.from(today);
        if (ym.equals(currentYm)) {
            daysElapsed = today.getDayOfMonth();
        } else if (ym.isBefore(currentYm)) {
            daysElapsed = ym.lengthOfMonth();
        } else {
            daysElapsed = 0;
        }
        BigDecimal avgDailySpending = daysElapsed > 0
                ? monthSpent.divide(BigDecimal.valueOf(daysElapsed), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<CategoryBreakdownItem> categoryBreakdown = buildCategoryBreakdown(user.getId(), start, end, monthTxSpent);
        String highestCat = categoryBreakdown.isEmpty() ? "None" : categoryBreakdown.get(0).categoryName();
        BigDecimal highestCatAmt = categoryBreakdown.isEmpty()
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : categoryBreakdown.get(0).amount();

        List<Object[]> dailyRows = transactionRepository.sumDailyExpenseBetween(user.getId(), start, end);
        Map<LocalDate, BigDecimal> dailyMap = new LinkedHashMap<>();
        LocalDate highestDay = null;
        BigDecimal highestDayAmt = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (Object[] row : dailyRows) {
            LocalDate d = (LocalDate) row[0];
            BigDecimal amt = ((BigDecimal) row[1]).setScale(2, RoundingMode.HALF_UP);
            dailyMap.put(d, amt);
            if (amt.compareTo(highestDayAmt) > 0) {
                highestDayAmt = amt;
                highestDay = d;
            }
        }

        List<DailyTrendItem> dailyTrend = new ArrayList<>();
        int maxDay = ym.equals(currentYm) ? today.getDayOfMonth() : ym.lengthOfMonth();
        for (int day = 1; day <= maxDay; day++) {
            LocalDate d = ym.atDay(day);
            dailyTrend.add(new DailyTrendItem(
                    d,
                    d.format(DAY_LABEL_FMT),
                    dailyMap.getOrDefault(d, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
            ));
        }

        YearMonth prevYm = ym.minusMonths(1);
        BigDecimal previousMonthSpent = transactionRepository.sumAmountByUserAndTypeBetween(
                user.getId(), TransactionType.EXPENSE, prevYm.atDay(1), prevYm.atEndOfMonth())
                .add(contributionRepository.sumAmountByUserBetween(user.getId(), prevYm.atDay(1), prevYm.atEndOfMonth()))
                .add(splitRepository.sumUserShareBetween(user.getId(), prevYm.atDay(1), prevYm.atEndOfMonth()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthChangeAmount = monthSpent.subtract(previousMonthSpent).setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthChangePct;
        if (previousMonthSpent.compareTo(BigDecimal.ZERO) > 0) {
            monthChangePct = monthChangeAmount.multiply(HUNDRED)
                    .divide(previousMonthSpent, 2, RoundingMode.HALF_UP);
        } else if (monthSpent.compareTo(BigDecimal.ZERO) > 0) {
            monthChangePct = HUNDRED.setScale(2, RoundingMode.HALF_UP);
        } else {
            monthChangePct = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        List<MonthlyTrendItem> monthlyTrend = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth m = ym.minusMonths(i);
            BigDecimal mInc = transactionRepository.sumAmountByUserAndTypeBetween(
                    user.getId(), TransactionType.INCOME, m.atDay(1), m.atEndOfMonth()).setScale(2, RoundingMode.HALF_UP);
            if (mInc.compareTo(BigDecimal.ZERO) == 0 && profileIncome.compareTo(BigDecimal.ZERO) > 0 && m.equals(currentYm)) {
                mInc = profileIncome;
            }
            BigDecimal mExp = transactionRepository.sumAmountByUserAndTypeBetween(
                    user.getId(), TransactionType.EXPENSE, m.atDay(1), m.atEndOfMonth()).setScale(2, RoundingMode.HALF_UP);
            monthlyTrend.add(new MonthlyTrendItem(m.toString(), m.format(MONTH_LABEL_FMT), mInc, mExp));
        }

        List<PaymentMethodBreakdownItem> paymentBreakdown = buildPaymentMethodBreakdown(user.getId(), start, end);

        return new AnalyticsResponse(
                month,
                todaySpent,
                weekSpent,
                monthSpent,
                effectiveIncome,
                monthSavings,
                savingsPct,
                avgDailySpending,
                highestCat,
                highestCatAmt,
                highestDay,
                highestDayAmt,
                previousMonthSpent,
                monthChangeAmount,
                monthChangePct,
                categoryBreakdown,
                monthlyTrend,
                dailyTrend,
                paymentBreakdown,
                validationService.extractCurrencySymbol(user.getCurrency())
        );
    }

    public List<CategoryBreakdownItem> buildCategoryBreakdown(Integer userId, LocalDate start, LocalDate end, BigDecimal totalExpense) {
        List<Object[]> rows = transactionRepository.sumExpenseGroupedByCategoryBetween(userId, start, end);
        List<CategoryBreakdownItem> list = new ArrayList<>();
        for (Object[] row : rows) {
            String name = (String) row[0];
            String color = (String) row[1];
            BigDecimal amt = ((BigDecimal) row[2]).setScale(2, RoundingMode.HALF_UP);
            long count = ((Number) row[3]).longValue();
            BigDecimal pct = totalExpense.compareTo(BigDecimal.ZERO) > 0
                    ? amt.multiply(HUNDRED).divide(totalExpense, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            list.add(new CategoryBreakdownItem(name, color, amt, count, pct));
        }
        return list;
    }

    public List<PaymentMethodBreakdownItem> buildPaymentMethodBreakdown(Integer userId, LocalDate start, LocalDate end) {
        List<Object[]> rows = transactionRepository.sumExpenseGroupedByPaymentMethodBetween(userId, start, end);
        List<PaymentMethodBreakdownItem> list = new ArrayList<>();
        for (Object[] row : rows) {
            PaymentMethod pm = (PaymentMethod) row[0];
            BigDecimal amt = ((BigDecimal) row[1]).setScale(2, RoundingMode.HALF_UP);
            long count = ((Number) row[2]).longValue();
            list.add(new PaymentMethodBreakdownItem(pm.name(), pm.getDisplayName(), amt, count));
        }
        return list;
    }
}
