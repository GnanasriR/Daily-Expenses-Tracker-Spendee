package com.spendee;

import com.spendee.model.Expense;
import com.spendee.model.User;
import com.spendee.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SpendeeApplicationTests {

    @Autowired
    private MockMvc mockMvc;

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
    private NotificationRepository notificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        budgetRepository.deleteAll();
        transactionRepository.deleteAll();
        categoryRepository.deleteAll();
        expenseRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void publicRoutesRespondSuccessfully() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/index"));

        mockMvc.perform(get("/index"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Daily Expenses")));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/signup"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedRoutesRedirectToLoginWhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/settings"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/userdetails"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/edit_details"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void signupAutoLogsInAndAllowsProfileAndExpenseFlow() throws Exception {
        MvcResult signupResult = mockMvc.perform(post("/signup")
                        .with(csrf())
                        .param("username", "alice_01")
                        .param("email", "alice@example.com")
                        .param("password", "Secret@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/userdetails"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) signupResult.getRequest().getSession(false);
        assertNotNull(session);

        // Save user details including email update
        mockMvc.perform(post("/userdetails")
                        .session(session)
                        .with(csrf())
                        .param("fullName", "Alice Smith")
                        .param("email", "alice.new@example.com")
                        .param("dob", "1998-05-12")
                        .param("phone", "9876543210")
                        .param("occupation", "Engineer")
                        .param("income", "5000")
                        .param("expenses", "1200")
                        .param("savingsGoal", "1000")
                        .param("currency", "USD ($)")
                        .param("financialGoal", "Emergency Fund"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/index"));

        User updated = userRepository.findByUsernameOrEmail("alice_01", "alice_01").orElseThrow();
        assertEquals("alice.new@example.com", updated.getEmail());
        assertEquals("Alice Smith", updated.getFullName());

        // Add expense with special characters in name
        mockMvc.perform(post("/add_expense")
                        .session(session)
                        .with(csrf())
                        .param("expense-name", "Joe's \"Coffee\" \\ Cafe")
                        .param("expense-amount", "45.50"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/index"));

        // Dashboard renders safely with special characters and monthly stats
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Expense breakdown")))
                .andExpect(content().string(containsString("45.50")));

        // Delete expense via POST
        Expense savedExpense = expenseRepository.findAll().getFirst();
        mockMvc.perform(post("/delete_expense/" + savedExpense.getId())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/index"));

        assertTrue(expenseRepository.findAll().isEmpty());
    }

    @Test
    void loginSupportsEmailAndBcryptHashesAndRejectsNegativeSavingsGoal() throws Exception {
        User user = new User("bob_test", "bob@example.com", passwordEncoder.encode("Pass@1234"));
        userRepository.save(user);

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username_or_email", "bob@example.com")
                        .param("password", "Pass@1234"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/index?login=true"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        // Savings goal > 0 when income is 0 should be rejected
        mockMvc.perform(post("/edit_details")
                        .session(session)
                        .with(csrf())
                        .param("income", "0")
                        .param("savings_goal", "500"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/edit_details"))
                .andExpect(flash().attribute("flashMessage", "Savings goal cannot exceed monthly income."));
    }

    @Test
    void dashboardAggregatesOnlyCurrentMonthExpenses() throws Exception {
        User user = userRepository.save(new User("carol", "carol@example.com", passwordEncoder.encode("Pass@1234")));
        String thisMonth = LocalDate.now().toString();
        String lastYear = LocalDate.now().minusYears(1).toString();
        expenseRepository.save(new Expense("Groceries", 100.0, user, thisMonth));
        expenseRepository.save(new Expense("OldTrip", 999.0, user, lastYear));

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username_or_email", "carol")
                        .param("password", "Pass@1234"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Groceries")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("OldTrip"))));
    }
}
