package com.spendee.service;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.spendee.dto.AnalyticsResponse;
import com.spendee.dto.MonthlyReportResponse;
import com.spendee.dto.TransactionDto;
import com.spendee.model.ExpenseSplit;
import com.spendee.model.PaymentMethod;
import com.spendee.model.SavingsContribution;
import com.spendee.model.Transaction;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.repository.ExpenseSplitRepository;
import com.spendee.repository.SavingsContributionRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class ReportService {

    private static final DateTimeFormatter MONTH_DISPLAY_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final AnalyticsService analyticsService;
    private final TransactionService transactionService;
    private final TransactionRepository transactionRepository;
    private final SavingsContributionRepository contributionRepository;
    private final ExpenseSplitRepository splitRepository;
    private final LegacyExpenseSyncService legacyExpenseSyncService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;

    public ReportService(
            AnalyticsService analyticsService,
            TransactionService transactionService,
            TransactionRepository transactionRepository,
            SavingsContributionRepository contributionRepository,
            ExpenseSplitRepository splitRepository,
            LegacyExpenseSyncService legacyExpenseSyncService,
            BudgetAndDailyLimitService budgetAndDailyLimitService) {
        this.analyticsService = analyticsService;
        this.transactionService = transactionService;
        this.transactionRepository = transactionRepository;
        this.contributionRepository = contributionRepository;
        this.splitRepository = splitRepository;
        this.legacyExpenseSyncService = legacyExpenseSyncService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
    }

    @Transactional
    public MonthlyReportResponse buildMonthlyReport(User user, String monthParam) {
        AnalyticsResponse analytics = analyticsService.getAnalytics(user, monthParam);
        YearMonth ym = YearMonth.parse(analytics.month());
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<TransactionDto> transactions = new ArrayList<>();
        transactionRepository
                .findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(user.getId(), start, end)
                .stream()
                .map(transactionService::toDto)
                .forEach(transactions::add);

        for (SavingsContribution c : contributionRepository
                .findByUserIdAndContributionDateBetweenWithGoal(user.getId(), start, end)) {
            String desc = "Goal: " + c.getSavingsGoal().getTitle()
                    + (c.getNote() != null && !c.getNote().isBlank() ? " (" + c.getNote() + ")" : "");
            transactions.add(new TransactionDto(
                    -100_000L - c.getId(),
                    TransactionType.EXPENSE,
                    desc,
                    c.getAmount(),
                    null,
                    "Savings Goal",
                    "#198754",
                    PaymentMethod.BANK_TRANSFER,
                    "Goal Contribution",
                    c.getContributionDate(),
                    false
            ));
        }

        for (ExpenseSplit es : splitRepository.findUserSplitsBetweenWithExpense(user.getId(), start, end)) {
            String desc = "Split (" + es.getGroupExpense().getGroup().getName() + "): "
                    + es.getGroupExpense().getDescription();
            transactions.add(new TransactionDto(
                    -200_000L - es.getId(),
                    TransactionType.EXPENSE,
                    desc,
                    es.getShareAmount(),
                    null,
                    "Split Expense",
                    "#145374",
                    PaymentMethod.UPI,
                    "Group Split",
                    es.getGroupExpense().getExpenseDate(),
                    false
            ));
        }

        transactions.sort(Comparator.comparing(TransactionDto::transactionDate).reversed());

        return new MonthlyReportResponse(
                analytics.month(),
                ym.format(MONTH_DISPLAY_FMT),
                analytics.monthIncome(),
                analytics.monthSpent(),
                analytics.monthSavings(),
                analytics.savingsPct(),
                analytics.previousMonthSpent(),
                analytics.monthChangeAmount(),
                analytics.monthChangePct(),
                analytics.categoryBreakdown(),
                analytics.paymentMethodBreakdown(),
                transactions,
                analytics.currencySymbol()
        );
    }

    @Transactional
    public byte[] exportTransactionsCsv(User user, String monthParam) {
        legacyExpenseSyncService.syncForUser(user);
        String month = budgetAndDailyLimitService.resolveMonth(monthParam);
        YearMonth ym = YearMonth.parse(month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<Transaction> transactions = transactionRepository
                .findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(user.getId(), start, end);
        List<SavingsContribution> contributions = contributionRepository
                .findByUserIdAndContributionDateBetweenWithGoal(user.getId(), start, end);
        List<ExpenseSplit> splits = splitRepository.findUserSplitsBetweenWithExpense(user.getId(), start, end);

        StringBuilder sb = new StringBuilder();
        sb.append("Date,Type,Description,Category,Payment Method,Amount,Recurring\n");
        for (Transaction tx : transactions) {
            sb.append(tx.getTransactionDate()).append(',')
              .append(tx.getType().name()).append(',')
              .append(csvEscape(tx.getDescription())).append(',')
              .append(csvEscape(tx.getCategory() != null ? tx.getCategory().getName() : "Uncategorized")).append(',')
              .append(csvEscape(tx.getPaymentMethod().getDisplayName())).append(',')
              .append(tx.getAmount().toPlainString()).append(',')
              .append(tx.getRecurringExpense() != null ? "Yes" : "No")
              .append('\n');
        }
        for (SavingsContribution c : contributions) {
            String desc = "Goal: " + c.getSavingsGoal().getTitle()
                    + (c.getNote() != null && !c.getNote().isBlank() ? " (" + c.getNote() + ")" : "");
            sb.append(c.getContributionDate()).append(',')
              .append("SAVINGS_CONTRIBUTION").append(',')
              .append(csvEscape(desc)).append(',')
              .append("Savings Goal").append(',')
              .append("Goal Contribution").append(',')
              .append(c.getAmount().toPlainString()).append(',')
              .append("No")
              .append('\n');
        }
        for (ExpenseSplit es : splits) {
            String desc = "Split (" + es.getGroupExpense().getGroup().getName() + "): "
                    + es.getGroupExpense().getDescription();
            sb.append(es.getGroupExpense().getExpenseDate()).append(',')
              .append("SPLIT_EXPENSE").append(',')
              .append(csvEscape(desc)).append(',')
              .append("Split Expense").append(',')
              .append("Group Split").append(',')
              .append(es.getShareAmount().toPlainString()).append(',')
              .append("No")
              .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public byte[] exportMonthlyPdf(User user, String monthParam) {
        MonthlyReportResponse report = buildMonthlyReport(user, monthParam);
        String sym = safePdfCurrency(report.currencySymbol());

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 40, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Color navy = new Color(16, 55, 92);
            Color primary = new Color(20, 83, 116);
            Color bgLight = new Color(232, 244, 242);

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, navy);
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 11, new Color(90, 122, 140));
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, primary);
            Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font tdFont = FontFactory.getFont(FontFactory.HELVETICA, 9, navy);
            Font tdBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, navy);

            Paragraph title = new Paragraph("FinBuddy Monthly Financial Report", titleFont);
            doc.add(title);
            Paragraph subtitle = new Paragraph(
                    report.monthLabel() + "  |  Account: " + user.getUsername(), subFont);
            subtitle.setSpacingAfter(14);
            doc.add(subtitle);

            // Summary KPI Table
            PdfPTable kpiTable = new PdfPTable(4);
            kpiTable.setWidthPercentage(100);
            kpiTable.setSpacingAfter(14);
            addHeaderCell(kpiTable, "Monthly Income", navy, thFont);
            addHeaderCell(kpiTable, "Total Expenses", navy, thFont);
            addHeaderCell(kpiTable, "Net Savings", navy, thFont);
            addHeaderCell(kpiTable, "Savings Rate", navy, thFont);

            addBodyCell(kpiTable, sym + report.totalIncome(), bgLight, tdBold);
            addBodyCell(kpiTable, sym + report.totalExpense(), bgLight, tdBold);
            addBodyCell(kpiTable, sym + report.netSavings(), bgLight, tdBold);
            addBodyCell(kpiTable, report.savingsPct() + "%", bgLight, tdBold);
            doc.add(kpiTable);

            // Month-over-Month Comparison
            Paragraph compHeader = new Paragraph("Month-over-Month Comparison", sectionFont);
            compHeader.setSpacingAfter(6);
            doc.add(compHeader);
            Paragraph compText = new Paragraph(
                    "Current Month Expenses: " + sym + report.totalExpense()
                            + "   |   Previous Month Expenses: " + sym + report.previousMonthExpense()
                            + "   |   Change: " + formatSigned(report.expenseChangeAmount(), sym)
                            + " (" + report.expenseChangePct() + "%)",
                    tdFont);
            compText.setSpacingAfter(14);
            doc.add(compText);

            // Category Breakdown
            Paragraph catHeader = new Paragraph("Category-wise Expense Breakdown", sectionFont);
            catHeader.setSpacingAfter(6);
            doc.add(catHeader);

            PdfPTable catTable = new PdfPTable(new float[]{4f, 2f, 1.5f, 1.5f});
            catTable.setWidthPercentage(100);
            catTable.setSpacingAfter(14);
            addHeaderCell(catTable, "Category", primary, thFont);
            addHeaderCell(catTable, "Amount", primary, thFont);
            addHeaderCell(catTable, "Count", primary, thFont);
            addHeaderCell(catTable, "Share %", primary, thFont);

            if (report.categoryBreakdown().isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No category expenses recorded for this month.", tdFont));
                empty.setColspan(4);
                empty.setPadding(8);
                catTable.addCell(empty);
            } else {
                for (AnalyticsResponse.CategoryBreakdownItem item : report.categoryBreakdown()) {
                    addBodyCell(catTable, item.categoryName(), Color.WHITE, tdFont);
                    addBodyCell(catTable, sym + item.amount(), Color.WHITE, tdFont);
                    addBodyCell(catTable, String.valueOf(item.count()), Color.WHITE, tdFont);
                    addBodyCell(catTable, item.percentage() + "%", Color.WHITE, tdFont);
                }
            }
            doc.add(catTable);

            // Transactions Table
            Paragraph txHeader = new Paragraph("Transactions (" + report.transactions().size() + ")", sectionFont);
            txHeader.setSpacingAfter(6);
            doc.add(txHeader);

            PdfPTable txTable = new PdfPTable(new float[]{1.6f, 1.2f, 3.2f, 2f, 1.8f, 1.6f});
            txTable.setWidthPercentage(100);
            addHeaderCell(txTable, "Date", primary, thFont);
            addHeaderCell(txTable, "Type", primary, thFont);
            addHeaderCell(txTable, "Description", primary, thFont);
            addHeaderCell(txTable, "Category", primary, thFont);
            addHeaderCell(txTable, "Payment", primary, thFont);
            addHeaderCell(txTable, "Amount", primary, thFont);

            if (report.transactions().isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No transactions recorded for this month.", tdFont));
                empty.setColspan(6);
                empty.setPadding(8);
                txTable.addCell(empty);
            } else {
                for (TransactionDto tx : report.transactions()) {
                    addBodyCell(txTable, tx.transactionDate().toString(), Color.WHITE, tdFont);
                    addBodyCell(txTable, tx.type().name(), Color.WHITE, tdFont);
                    addBodyCell(txTable, tx.description(), Color.WHITE, tdFont);
                    addBodyCell(txTable, tx.categoryName(), Color.WHITE, tdFont);
                    addBodyCell(txTable, tx.paymentMethodLabel(), Color.WHITE, tdFont);
                    addBodyCell(txTable, sym + tx.amount(), Color.WHITE, tdFont);
                }
            }
            doc.add(txTable);

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate PDF report.", e);
        }
    }

    private void addHeaderCell(PdfPTable table, String text, Color bg, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setPadding(7);
        cell.setBorderColor(Color.WHITE);
        table.addCell(cell);
    }

    private void addBodyCell(PdfPTable table, String text, Color bg, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setPadding(6);
        cell.setBorderColor(new Color(205, 230, 226));
        table.addCell(cell);
    }

    private String safePdfCurrency(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return "INR ";
        }
        // Built-in Helvetica WinAnsi does not include the Indian Rupee glyph (₹)
        if ("₹".equals(symbol)) {
            return "Rs. ";
        }
        return symbol + " ";
    }

    private String formatSigned(BigDecimal val, String sym) {
        if (val.compareTo(BigDecimal.ZERO) > 0) {
            return "+" + sym + val;
        }
        if (val.compareTo(BigDecimal.ZERO) < 0) {
            return "-" + sym + val.abs();
        }
        return sym + "0.00";
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                sanitized = "'" + sanitized;
            }
        }
        if (sanitized.contains(",") || sanitized.contains("\"") || sanitized.contains("\n") || sanitized.contains("\r")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }
}
