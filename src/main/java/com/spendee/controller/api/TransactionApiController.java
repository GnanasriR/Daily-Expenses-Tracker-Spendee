package com.spendee.controller.api;

import com.spendee.dto.TransactionDto;
import com.spendee.dto.TransactionPageResponse;
import com.spendee.dto.TransactionRequest;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.PaymentMethod;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/transactions")
public class TransactionApiController {

    private final TransactionService transactionService;
    private final CurrentUserService currentUserService;

    public TransactionApiController(TransactionService transactionService, CurrentUserService currentUserService) {
        this.transactionService = transactionService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public TransactionPageResponse list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "transactionDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return transactionService.searchTransactions(
                requireUser(), search, type, categoryId, paymentMethod,
                startDate, endDate, minAmount, maxAmount, sortBy, sortDir, page, size);
    }

    @PostMapping
    public ResponseEntity<TransactionDto> create(@Valid @RequestBody TransactionRequest request) {
        TransactionDto created = transactionService.createTransaction(requireUser(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public TransactionDto update(@PathVariable Long id, @Valid @RequestBody TransactionRequest request) {
        return transactionService.updateTransaction(requireUser(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        transactionService.deleteTransaction(requireUser(), id);
        return ResponseEntity.noContent().build();
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
