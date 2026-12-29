package com.spendee.controller.api;

import com.spendee.dto.MonthlyReportResponse;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.BudgetAndDailyLimitService;
import com.spendee.service.CurrentUserService;
import com.spendee.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportApiController {

    private final ReportService reportService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final CurrentUserService currentUserService;

    public ReportApiController(
            ReportService reportService,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            CurrentUserService currentUserService) {
        this.reportService = reportService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/monthly")
    public MonthlyReportResponse monthlyReport(@RequestParam(required = false) String month) {
        return reportService.buildMonthlyReport(requireUser(), month);
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) String month) {
        User user = requireUser();
        String resolvedMonth = budgetAndDailyLimitService.resolveMonth(month);
        byte[] csv = reportService.exportTransactionsCsv(user, resolvedMonth);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"finbuddy-transactions-" + resolvedMonth + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(@RequestParam(required = false) String month) {
        User user = requireUser();
        String resolvedMonth = budgetAndDailyLimitService.resolveMonth(month);
        byte[] pdf = reportService.exportMonthlyPdf(user, resolvedMonth);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"finbuddy-report-" + resolvedMonth + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
