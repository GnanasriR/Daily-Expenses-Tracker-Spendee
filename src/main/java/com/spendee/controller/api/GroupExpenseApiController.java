package com.spendee.controller.api;

import com.spendee.dto.*;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.GroupExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
public class GroupExpenseApiController {

    private final GroupExpenseService groupExpenseService;
    private final CurrentUserService currentUserService;

    public GroupExpenseApiController(GroupExpenseService groupExpenseService, CurrentUserService currentUserService) {
        this.groupExpenseService = groupExpenseService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<ExpenseGroupSummaryDto> listGroups() {
        return groupExpenseService.getUserGroups(requireUser());
    }

    @GetMapping("/{groupId}")
    public ExpenseGroupDetailDto getGroup(@PathVariable Long groupId) {
        return groupExpenseService.getGroupDetail(requireUser(), groupId);
    }

    @PostMapping
    public ResponseEntity<ExpenseGroupDetailDto> createGroup(@Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupExpenseService.createGroup(requireUser(), request));
    }

    @PostMapping("/{groupId}/members")
    public ResponseEntity<ExpenseGroupDetailDto> addMember(
            @PathVariable Long groupId,
            @Valid @RequestBody AddMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupExpenseService.addMember(requireUser(), groupId, request));
    }

    @PostMapping("/{groupId}/expenses")
    public ResponseEntity<ExpenseGroupDetailDto> addExpense(
            @PathVariable Long groupId,
            @Valid @RequestBody GroupExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupExpenseService.addGroupExpense(requireUser(), groupId, request));
    }

    @PostMapping("/{groupId}/splits/{splitId}/settle")
    public ExpenseGroupDetailDto markSplitSettled(@PathVariable Long groupId, @PathVariable Long splitId) {
        return groupExpenseService.markSplitSettled(requireUser(), groupId, splitId);
    }

    @PostMapping("/{groupId}/settlements")
    public ResponseEntity<ExpenseGroupDetailDto> recordSettlement(
            @PathVariable Long groupId,
            @Valid @RequestBody SettlementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupExpenseService.recordSettlement(requireUser(), groupId, request));
    }

    @DeleteMapping("/{groupId}/expenses/{expenseId}")
    public ResponseEntity<Void> deleteExpense(@PathVariable Long groupId, @PathVariable Long expenseId) {
        groupExpenseService.deleteGroupExpense(requireUser(), groupId, expenseId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{groupId}")
    public ResponseEntity<Void> deleteGroup(@PathVariable Long groupId) {
        groupExpenseService.deleteGroup(requireUser(), groupId);
        return ResponseEntity.noContent().build();
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
