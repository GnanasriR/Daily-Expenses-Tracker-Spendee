package com.spendee.dto;

import com.spendee.model.SplitType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ExpenseGroupDetailDto(
        Long id,
        String name,
        String description,
        BigDecimal totalSpent,
        List<GroupMemberDto> members,
        List<MemberBalanceDto> memberBalances,
        List<SimplifiedDebtDto> pendingBalances,
        List<GroupExpenseDto> expenses,
        List<SettlementDto> settlements,
        String currencySymbol
) {
    public record GroupMemberDto(
            Long id,
            String name,
            String email,
            boolean owner
    ) {}

    public record MemberBalanceDto(
            Long memberId,
            String memberName,
            BigDecimal totalPaid,
            BigDecimal totalShare,
            BigDecimal settlementsPaid,
            BigDecimal settlementsReceived,
            BigDecimal netBalance
    ) {}

    public record SimplifiedDebtDto(
            Long fromMemberId,
            String fromMemberName,
            Long toMemberId,
            String toMemberName,
            BigDecimal amount
    ) {}

    public record ExpenseSplitDto(
            Long id,
            Long memberId,
            String memberName,
            BigDecimal shareAmount,
            boolean settled
    ) {}

    public record GroupExpenseDto(
            Long id,
            String description,
            BigDecimal totalAmount,
            Long paidByMemberId,
            String paidByMemberName,
            SplitType splitType,
            LocalDate expenseDate,
            List<ExpenseSplitDto> splits
    ) {}

    public record SettlementDto(
            Long id,
            Long fromMemberId,
            String fromMemberName,
            Long toMemberId,
            String toMemberName,
            BigDecimal amount,
            String note,
            LocalDateTime settledAt
    ) {}
}
