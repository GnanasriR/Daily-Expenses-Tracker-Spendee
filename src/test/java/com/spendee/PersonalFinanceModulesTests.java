package com.spendee;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spendee.model.User;
import com.spendee.repository.*;
import com.spendee.service.RecurringExpenseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PersonalFinanceModulesTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SavingsContributionRepository savingsContributionRepository;

    @Autowired
    private SavingsGoalRepository savingsGoalRepository;

    @Autowired
    private RecurringExpenseRepository recurringExpenseRepository;

    @Autowired
    private SettlementRepository settlementRepository;

    @Autowired
    private ExpenseSplitRepository expenseSplitRepository;

    @Autowired
    private GroupExpenseRepository groupExpenseRepository;

    @Autowired
    private GroupMemberRepository groupMemberRepository;

    @Autowired
    private ExpenseGroupRepository expenseGroupRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RecurringExpenseService recurringExpenseService;

    @BeforeEach
    void cleanDb() {
        settlementRepository.deleteAll();
        expenseSplitRepository.deleteAll();
        groupExpenseRepository.deleteAll();
        groupMemberRepository.deleteAll();
        expenseGroupRepository.deleteAll();
        savingsContributionRepository.deleteAll();
        savingsGoalRepository.deleteAll();
        notificationRepository.deleteAll();
        budgetRepository.deleteAll();
        transactionRepository.deleteAll();
        recurringExpenseRepository.deleteAll();
        categoryRepository.deleteAll();
        expenseRepository.deleteAll();
        userRepository.deleteAll();
    }

    private MockHttpSession createAndLogin(String username, String email) throws Exception {
        User user = new User(username, email, passwordEncoder.encode("Secret@123"));
        user.setCurrency("INR (₹)");
        user.setIncome("50000");
        userRepository.save(user);

        MvcResult login = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username_or_email", username)
                        .param("password", "Secret@123"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    @Test
    void apiRequiresAuthAndAllNewPagesRenderWhenAuthenticated() throws Exception {
        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        MockHttpSession session = createAndLogin("ui_user", "ui@example.com");
        for (String page : new String[]{"/transactions", "/budgets", "/analytics", "/goals", "/recurring", "/groups", "/reports"}) {
            mockMvc.perform(get(page).session(session))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void transactionsFilteringSortingPaginationAndUserIsolationWork() throws Exception {
        MockHttpSession alice = createAndLogin("alice_tx", "alicetx@example.com");
        MockHttpSession bob = createAndLogin("bob_tx", "bobtx@example.com");

        // Create custom category
        MvcResult catRes = mockMvc.perform(post("/api/categories")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Coffee\",\"type\":\"EXPENSE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long coffeeCatId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();

        // Add Income & Expense transactions
        mockMvc.perform(post("/api/transactions")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INCOME\",\"description\":\"Monthly Salary\",\"amount\":60000,\"paymentMethod\":\"BANK_TRANSFER\",\"transactionDate\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isCreated());

        MvcResult txRes = mockMvc.perform(post("/api/transactions")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"description\":\"Artisan Espresso\",\"amount\":250.50,\"categoryId\":" + coffeeCatId + ",\"paymentMethod\":\"UPI\",\"transactionDate\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long txId = objectMapper.readTree(txRes.getResponse().getContentAsString()).get("id").asLong();

        // Search & filter
        mockMvc.perform(get("/api/transactions")
                        .session(alice)
                        .param("search", "espresso")
                        .param("paymentMethod", "UPI")
                        .param("sortBy", "amount")
                        .param("sortDir", "desc")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].description").value("Artisan Espresso"))
                .andExpect(jsonPath("$.filteredExpenseTotal").value(250.50));

        // Update transaction
        mockMvc.perform(put("/api/transactions/" + txId)
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"description\":\"Espresso Updated\",\"amount\":300.00,\"categoryId\":" + coffeeCatId + ",\"paymentMethod\":\"CREDIT_CARD\",\"transactionDate\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Espresso Updated"));

        // Cross-user isolation: Bob cannot edit or delete Alice's transaction
        mockMvc.perform(delete("/api/transactions/" + txId)
                        .session(bob)
                        .with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/transactions/" + txId)
                        .session(alice)
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void budgetsTrigger80_90_100AlertsAndDailyLimitHandlesZeroAndNegativeBalances() throws Exception {
        MockHttpSession session = createAndLogin("budget_user", "budget@example.com");
        String month = YearMonth.now().toString();
        LocalDate today = LocalDate.now();
        int remainingDays = today.lengthOfMonth() - today.getDayOfMonth() + 1;

        // Set overall monthly budget = 1000.00
        mockMvc.perform(post("/api/budgets")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"budgetMonth\":\"" + month + "\",\"amount\":1000.00}"))
                .andExpect(status().isCreated());

        // Spend 850.00 -> triggers 80% alert, remaining = 150.00
        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"description\":\"Bulk Groceries\",\"amount\":850.00,\"paymentMethod\":\"UPI\",\"transactionDate\":\"" + today + "\"}"))
                .andExpect(status().isCreated());

        BigDecimal expectedDaily = new BigDecimal("150.00")
                .divide(BigDecimal.valueOf(remainingDays), 2, RoundingMode.HALF_UP);

        mockMvc.perform(get("/api/budgets").session(session).param("month", month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallBudget.utilizationPct").value(85.0))
                .andExpect(jsonPath("$.overallBudget.alertLevel").value("80%"))
                .andExpect(jsonPath("$.dailyLimit.remainingDays").value(remainingDays))
                .andExpect(jsonPath("$.dailyLimit.recommendedDailyLimit").value(expectedDaily.doubleValue()));

        // Spend 300.00 more -> total 1150.00 (115% -> exceeded, negative remaining = -150.00, daily limit = 0.00)
        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"description\":\"Urgent Repair\",\"amount\":300.00,\"paymentMethod\":\"CASH\",\"transactionDate\":\"" + today + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budgets").session(session).param("month", month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallBudget.exceeded").value(true))
                .andExpect(jsonPath("$.exceededBudgets", hasSize(1)))
                .andExpect(jsonPath("$.dailyLimit.negativeBudget").value(true))
                .andExpect(jsonPath("$.dailyLimit.recommendedDailyLimit").value(0.0))
                .andExpect(jsonPath("$.dailyLimit.limitExceeded").value(true));

        // Notifications should have recorded alerts
        mockMvc.perform(get("/api/notifications").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(2)));
    }

    @Test
    void savingsGoalsTrackContributionsAndCompletion() throws Exception {
        MockHttpSession session = createAndLogin("goal_user", "goal@example.com");

        MvcResult created = mockMvc.perform(post("/api/goals")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Buy a Laptop\",\"targetAmount\":50000,\"targetDate\":\"" + LocalDate.now().plusMonths(6) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long goalId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/goals/" + goalId + "/contributions")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":20000,\"note\":\"First deposit\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.savedAmount").value(20000.0))
                .andExpect(jsonPath("$.remainingAmount").value(30000.0))
                .andExpect(jsonPath("$.completionPct").value(40.0))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/goals/" + goalId + "/contributions")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":30000,\"note\":\"Final deposit\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completionPct").value(100.0))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void recurringSchedulerGeneratesTransactionsWithoutDuplicates() throws Exception {
        MockHttpSession session = createAndLogin("rec_user", "rec@example.com");
        LocalDate today = LocalDate.now();

        mockMvc.perform(post("/api/recurring")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Broadband Plan\",\"amount\":999.00,\"paymentMethod\":\"UPI\",\"frequency\":\"MONTHLY\",\"startDate\":\"" + today + "\",\"nextPaymentDate\":\"" + today + "\"}"))
                .andExpect(status().isCreated());

        // First run generates 1 transaction and advances nextPaymentDate by 1 month
        int firstRun = recurringExpenseService.processDueRecurringExpenses();
        assertEquals(1, firstRun);

        // Second run must generate 0 (no duplicate!)
        int secondRun = recurringExpenseService.processDueRecurringExpenses();
        assertEquals(0, secondRun);

        mockMvc.perform(get("/api/recurring").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.all[0].nextPaymentDate").value(today.plusMonths(1).toString()))
                .andExpect(jsonPath("$.upcoming", hasSize(1)));
    }

    @Test
    void groupExpenseSplittingCalculatesExactBigDecimalSplitsAndSettlements() throws Exception {
        MockHttpSession session = createAndLogin("group_user", "group@example.com");

        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Weekend Trip\",\"description\":\"Shared bills\",\"members\":[{\"name\":\"Rahul\"},{\"name\":\"Priya\"}]}"))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode groupJson = objectMapper.readTree(groupRes.getResponse().getContentAsString());
        long groupId = groupJson.get("id").asLong();
        long ownerId = groupJson.get("members").get(0).get("id").asLong();
        long rahulId = groupJson.get("members").get(1).get("id").asLong();
        long priyaId = groupJson.get("members").get(2).get("id").asLong();

        // Split 100.00 equally among 3 members -> 33.34 + 33.33 + 33.33 = 100.00
        MvcResult expRes = mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Cab\",\"totalAmount\":100.00,\"paidByMemberId\":" + ownerId + ",\"splitType\":\"EQUAL\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pendingBalances", hasSize(2)))
                .andReturn();

        JsonNode afterExp = objectMapper.readTree(expRes.getResponse().getContentAsString());
        BigDecimal splitSum = BigDecimal.ZERO;
        for (JsonNode sp : afterExp.get("expenses").get(0).get("splits")) {
            splitSum = splitSum.add(sp.get("shareAmount").decimalValue());
        }
        assertEquals(0, new BigDecimal("100.00").compareTo(splitSum));

        // Mismatched custom split must return 400
        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Bad Split\",\"totalAmount\":100.00,\"paidByMemberId\":" + ownerId + ",\"splitType\":\"CUSTOM\",\"customSplits\":{\"" + rahulId + "\":40.00,\"" + priyaId + "\":40.00}}"))
                .andExpect(status().isBadRequest());

        // Settle Rahul's share -> pendingBalances drops to 1 (Priya)
        mockMvc.perform(post("/api/groups/" + groupId + "/settlements")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromMemberId\":" + rahulId + ",\"toMemberId\":" + ownerId + ",\"amount\":33.33,\"note\":\"UPI\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pendingBalances", hasSize(1)))
                .andExpect(jsonPath("$.settlements", hasSize(1)));
    }

    @Test
    void analyticsAndReportsExportCsvAndPdf() throws Exception {
        MockHttpSession session = createAndLogin("report_user", "report@example.com");
        LocalDate today = LocalDate.now();
        LocalDate prevMonth = today.minusMonths(1);
        String month = YearMonth.from(today).toString();

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"description\":\"=Current Expense\",\"amount\":1200.00,\"paymentMethod\":\"DEBIT_CARD\",\"transactionDate\":\"" + today + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"description\":\"Prev Month Expense\",\"amount\":800.00,\"paymentMethod\":\"CASH\",\"transactionDate\":\"" + prevMonth + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/analytics").session(session).param("month", month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthSpent").value(1200.0))
                .andExpect(jsonPath("$.previousMonthSpent").value(800.0))
                .andExpect(jsonPath("$.monthChangeAmount").value(400.0))
                .andExpect(jsonPath("$.monthChangePct").value(50.0));

        MvcResult csvRes = mockMvc.perform(get("/api/reports/export/csv").session(session).param("month", month))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andReturn();
        String csv = csvRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(csv.contains("Date,Type,Description,Category,Payment Method,Amount,Recurring"));
        assertTrue(csv.contains("'=Current Expense")); // CSV injection neutralized

        MvcResult pdfRes = mockMvc.perform(get("/api/reports/export/pdf").session(session).param("month", month))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));
    }
}
