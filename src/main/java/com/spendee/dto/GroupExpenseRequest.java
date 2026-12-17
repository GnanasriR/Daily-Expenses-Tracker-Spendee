package com.spendee.dto;

import com.spendee.model.SplitType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class GroupExpenseRequest {

    @NotBlank(message = "Expense description is required.")
    @Size(max = 200, message = "Description must be 200 characters or fewer.")
    private String description;

    @NotNull(message = "Total amount is required.")
    @DecimalMin(value = "0.01", message = "Total amount must be greater than zero.")
    @Digits(integer = 13, fraction = 2, message = "Amount can have at most 2 decimal places.")
    private BigDecimal totalAmount;

    @NotNull(message = "Payer member is required.")
    private Long paidByMemberId;

    @NotNull(message = "Split type is required.")
    private SplitType splitType = SplitType.EQUAL;

    private LocalDate expenseDate = LocalDate.now();

    // Used for EQUAL split when only a subset of members participate (if empty/null, includes all group members)
    private List<Long> participantMemberIds;

    // Used for CUSTOM split: memberId -> shareAmount
    private Map<Long, BigDecimal> customSplits;

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Long getPaidByMemberId() {
        return paidByMemberId;
    }

    public void setPaidByMemberId(Long paidByMemberId) {
        this.paidByMemberId = paidByMemberId;
    }

    public SplitType getSplitType() {
        return splitType;
    }

    public void setSplitType(SplitType splitType) {
        this.splitType = splitType;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }

    public List<Long> getParticipantMemberIds() {
        return participantMemberIds;
    }

    public void setParticipantMemberIds(List<Long> participantMemberIds) {
        this.participantMemberIds = participantMemberIds;
    }

    public Map<Long, BigDecimal> getCustomSplits() {
        return customSplits;
    }

    public void setCustomSplits(Map<Long, BigDecimal> customSplits) {
        this.customSplits = customSplits;
    }
}
