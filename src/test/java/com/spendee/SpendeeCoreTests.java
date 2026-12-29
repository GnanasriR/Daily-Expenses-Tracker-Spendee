package com.spendee;

import com.spendee.dto.*;
import com.spendee.dto.MonthlySavingsDto.MonthlySavingsClosureDto;
import com.spendee.exception.BusinessValidationException;
import com.spendee.model.*;
import com.spendee.repository.TransactionRepository;
import com.spendee.repository.UserRepository;
import com.spendee.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class SpendeeCoreTests {

    @Autowired private UserRepository userRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private TransactionService transactionService;
    @Autowired private RecurringExpenseService recurringExpenseService;
    @Autowired private SavingsGoalService savingsGoalService;
    @Autowired private GroupExpenseService groupExpenseService;
    @Autowired private BudgetAndDailyLimitService budgetAndDailyLimitService;
    @Autowired private MonthlySavingsService monthlySavingsService;
    @Autowired private DashboardService dashboardService;
    @Autowired private ReportService reportService;

    private User createTestUser(String income) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User user = new User("user_" + suffix, "u_" + suffix + "@example.com", "hashedPassword1!");
        user.setCurrency("INR (₹)");
        user.setIncome(income);
        return userRepository.save(user);
    }

    @Test
    void recurringPaymentIsNotAutoDeductedAndLocksUntilFirstOfNextMonthOnceCleared() {
        User user = createTestUser("20000");
        LocalDate today = LocalDate.now();
        YearMonth currentYm = YearMonth.from(today);
        LocalDate firstOfNextMonth = currentYm.plusMonths(1).atDay(1);

        RecurringExpenseRequest req = new RecurringExpenseRequest();
        req.setDescription("Broadband Bill");
        req.setAmount(new BigDecimal("1000.00"));
        req.setPaymentMethod(PaymentMethod.UPI);
        req.setFrequency(RecurringFrequency.MONTHLY);
        req.setStartDate(today);
        req.setNextPaymentDate(today);

        RecurringExpenseDto created = recurringExpenseService.createRecurring(user, req);
        assertFalse(created.clearedThisMonth());
        assertTrue(created.dueToday());

        // Not deducted until cleared
        assertEquals(0, monthlySavingsService.computeBreakdown(user, currentYm).recurringExpenses().compareTo(BigDecimal.ZERO));

        // Marking cleared posts transaction today and locks until 1st of next month
        RecurringExpenseDto cleared = recurringExpenseService.markCleared(user, created.id());
        assertTrue(cleared.clearedThisMonth());
        assertFalse(cleared.overdue());
        assertFalse(cleared.dueToday());
        assertEquals(firstOfNextMonth, cleared.nextClearAvailableDate());
        assertTrue(cleared.nextPaymentDate().compareTo(firstOfNextMonth) >= 0);

        assertEquals(0, monthlySavingsService.computeBreakdown(user, currentYm).recurringExpenses()
                .compareTo(new BigDecimal("1000.00")));

        // Second clear attempt in same month must fail
        assertThrows(BusinessValidationException.class,
                () -> recurringExpenseService.markCleared(user, created.id()));
    }

    @Test
    void pastDueUnclearedRecurringPaymentShowsAsOverdueAndNotDeducted() {
        User user = createTestUser("15000");
        LocalDate yesterday = LocalDate.now().minusDays(1);

        RecurringExpenseRequest req = new RecurringExpenseRequest();
        req.setDescription("Gym Membership");
        req.setAmount(new BigDecimal("1500.00"));
        req.setPaymentMethod(PaymentMethod.CREDIT_CARD);
        req.setFrequency(RecurringFrequency.MONTHLY);
        req.setStartDate(yesterday);
        req.setNextPaymentDate(yesterday);

        RecurringExpenseDto created = recurringExpenseService.createRecurring(user, req);
        assertTrue(created.overdue());
        assertFalse(created.clearedThisMonth());

        recurringExpenseService.processDueForUser(user);
        BigDecimal totalExp = transactionRepository.sumAllAmountByUserAndType(user.getId(), TransactionType.EXPENSE);
        assertEquals(0, totalExp.compareTo(BigDecimal.ZERO));
    }

    @Test
    void unifiedDeductionsReflectAcrossBudgetDailyLimitDashboardReportsAndCsv() {
        User user = createTestUser("20000");
        LocalDate today = LocalDate.now();
        YearMonth currentYm = YearMonth.from(today);

        // Set overall monthly budget = 10000
        BudgetRequest budgetReq = new BudgetRequest();
        budgetReq.setBudgetMonth(currentYm.toString());
        budgetReq.setAmount(new BigDecimal("10000.00"));
        budgetAndDailyLimitService.saveOrUpdateBudget(user, budgetReq);

        // 1. Regular expense: 2000
        TransactionRequest txReq = new TransactionRequest();
        txReq.setType(TransactionType.EXPENSE);
        txReq.setDescription("Groceries");
        txReq.setAmount(new BigDecimal("2000.00"));
        txReq.setPaymentMethod(PaymentMethod.CASH);
        txReq.setTransactionDate(today);
        transactionService.createTransaction(user, txReq);

        // 2. Cleared recurring payment: 1500
        RecurringExpenseRequest recReq = new RecurringExpenseRequest();
        recReq.setDescription("Internet");
        recReq.setAmount(new BigDecimal("1500.00"));
        recReq.setPaymentMethod(PaymentMethod.UPI);
        recReq.setFrequency(RecurringFrequency.MONTHLY);
        recReq.setStartDate(today);
        recReq.setNextPaymentDate(today);
        RecurringExpenseDto rec = recurringExpenseService.createRecurring(user, recReq);
        recurringExpenseService.markCleared(user, rec.id());

        // 3. Savings goal contribution: 3000
        SavingsGoalRequest goalReq = new SavingsGoalRequest();
        goalReq.setTitle("Laptop Fund");
        goalReq.setTargetAmount(new BigDecimal("50000.00"));
        goalReq.setTargetDate(today.plusMonths(6));
        SavingsGoalDto goal = savingsGoalService.createGoal(user, goalReq);

        ContributionRequest contribReq = new ContributionRequest();
        contribReq.setAmount(new BigDecimal("3000.00"));
        contribReq.setContributionDate(today);
        contribReq.setNote("Monthly save");
        savingsGoalService.addContribution(user, goal.id(), contribReq);

        // 4. Split expense: 1000 split equally between owner + friend => owner share 500
        CreateGroupRequest grpReq = new CreateGroupRequest();
        grpReq.setName("Flatmates");
        CreateGroupRequest.MemberInput friend = new CreateGroupRequest.MemberInput();
        friend.setName("Alex");
        grpReq.setMembers(List.of(friend));
        ExpenseGroupDetailDto grp = groupExpenseService.createGroup(user, grpReq);
        Long ownerMemberId = grp.members().stream().filter(ExpenseGroupDetailDto.GroupMemberDto::owner).findFirst().orElseThrow().id();

        GroupExpenseRequest geReq = new GroupExpenseRequest();
        geReq.setDescription("Dinner");
        geReq.setTotalAmount(new BigDecimal("1000.00"));
        geReq.setPaidByMemberId(ownerMemberId);
        geReq.setSplitType(SplitType.EQUAL);
        geReq.setExpenseDate(today);
        groupExpenseService.addGroupExpense(user, grp.id(), geReq);

        // Expected total deductions = 2000 + 1500 + 3000 + 500 = 7000
        BigDecimal expectedTotal = new BigDecimal("7000.00");
        BigDecimal expectedRemainingIncome = new BigDecimal("13000.00");
        BigDecimal expectedRemainingBudget = new BigDecimal("3000.00");

        BudgetSummaryResponse budgetSummary = budgetAndDailyLimitService.getBudgetSummary(user, currentYm.toString());
        assertEquals(0, budgetSummary.totalSpentThisMonth().compareTo(expectedTotal));
        assertEquals(0, budgetSummary.overallBudget().spentAmount().compareTo(expectedTotal));
        assertEquals(0, budgetSummary.overallBudget().remainingAmount().compareTo(expectedRemainingBudget));

        DailyLimitResponse daily = budgetAndDailyLimitService.calculateDailyLimit(user);
        assertEquals(0, daily.monthSpent().compareTo(expectedTotal));
        assertEquals(0, daily.todaySpent().compareTo(expectedTotal));
        assertEquals(0, daily.remainingBudget().compareTo(expectedRemainingBudget));

        DashboardViewModel vm = dashboardService.buildDashboard(user);
        assertEquals(0, vm.monthlyBreakdown().totalDeductions().compareTo(expectedTotal));
        assertEquals(0, vm.monthlyBreakdown().remainingIncome().compareTo(expectedRemainingIncome));
        assertEquals(0, vm.monthlyBreakdown().splitExpenses().compareTo(new BigDecimal("500.00")));
        assertEquals(0, vm.monthlyBreakdown().savingsContributions().compareTo(new BigDecimal("3000.00")));

        MonthlyReportResponse report = reportService.buildMonthlyReport(user, currentYm.toString());
        assertEquals(0, report.totalExpense().compareTo(expectedTotal));
        assertEquals(0, report.netSavings().compareTo(expectedRemainingIncome));

        String csv = new String(reportService.exportTransactionsCsv(user, currentYm.toString()), StandardCharsets.UTF_8);
        assertTrue(csv.contains("Groceries"));
        assertTrue(csv.contains("Internet"));
        assertTrue(csv.contains("SAVINGS_CONTRIBUTION"));
        assertTrue(csv.contains("Laptop Fund"));
        assertTrue(csv.contains("SPLIT_EXPENSE"));
        assertTrue(csv.contains("Flatmates"));
    }

    @Test
    void endOfMonthClosureIsIdempotentAndRejectsCurrentMonth() {
        User user = createTestUser("10000");
        YearMonth prevYm = YearMonth.now().minusMonths(1);

        TransactionRequest txReq = new TransactionRequest();
        txReq.setType(TransactionType.EXPENSE);
        txReq.setDescription("Rent");
        txReq.setAmount(new BigDecimal("4000.00"));
        txReq.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        txReq.setTransactionDate(prevYm.atDay(15));
        transactionService.createTransaction(user, txReq);

        // Current month cannot be closed manually
        assertThrows(BusinessValidationException.class,
                () -> monthlySavingsService.closeMonthManually(user, YearMonth.now().toString()));

        MonthlySavingsClosureDto first = monthlySavingsService.closeMonthManually(user, prevYm.toString());
        assertEquals(0, first.rolledOverAmount().compareTo(new BigDecimal("6000.00")));
        assertEquals(0, userRepository.findById(user.getId()).orElseThrow().getTotalSavings()
                .compareTo(new BigDecimal("6000.00")));

        // Calling again must NOT double-add
        MonthlySavingsClosureDto second = monthlySavingsService.closeMonthManually(user, prevYm.toString());
        assertEquals(first.id(), second.id());
        assertEquals(0, userRepository.findById(user.getId()).orElseThrow().getTotalSavings()
                .compareTo(new BigDecimal("6000.00")));
    }
}
