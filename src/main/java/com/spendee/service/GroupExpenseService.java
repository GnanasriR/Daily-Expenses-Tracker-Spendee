package com.spendee.service;

import com.spendee.dto.*;
import com.spendee.dto.ExpenseGroupDetailDto.*;
import com.spendee.exception.BusinessValidationException;
import com.spendee.exception.ResourceNotFoundException;
import com.spendee.model.*;
import com.spendee.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class GroupExpenseService {

    private final ExpenseGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupExpenseRepository groupExpenseRepository;
    private final ExpenseSplitRepository splitRepository;
    private final SettlementRepository settlementRepository;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final ValidationService validationService;

    public GroupExpenseService(
            ExpenseGroupRepository groupRepository,
            GroupMemberRepository memberRepository,
            GroupExpenseRepository groupExpenseRepository,
            ExpenseSplitRepository splitRepository,
            SettlementRepository settlementRepository,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            ValidationService validationService) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.groupExpenseRepository = groupExpenseRepository;
        this.splitRepository = splitRepository;
        this.settlementRepository = settlementRepository;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.validationService = validationService;
    }

    @Transactional(readOnly = true)
    public List<ExpenseGroupSummaryDto> getUserGroups(User user) {
        List<ExpenseGroup> groups = groupRepository.findByCreatedByIdOrderByCreatedAtDesc(user.getId());
        List<ExpenseGroupSummaryDto> summaries = new ArrayList<>();
        for (ExpenseGroup g : groups) {
            ExpenseGroupDetailDto detail = buildDetail(g, user);
            BigDecimal pendingTotal = detail.pendingBalances().stream()
                    .map(SimplifiedDebtDto::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
            summaries.add(new ExpenseGroupSummaryDto(
                    g.getId(),
                    g.getName(),
                    g.getDescription(),
                    detail.members().size(),
                    detail.expenses().size(),
                    detail.totalSpent(),
                    pendingTotal,
                    g.getCreatedAt()
            ));
        }
        return summaries;
    }

    @Transactional(readOnly = true)
    public ExpenseGroupDetailDto getGroupDetail(User user, Long groupId) {
        ExpenseGroup group = requireGroup(user, groupId);
        return buildDetail(group, user);
    }

    @Transactional
    public ExpenseGroupDetailDto createGroup(User user, CreateGroupRequest request) {
        ExpenseGroup group = new ExpenseGroup();
        group.setName(request.getName().trim());
        group.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        group.setCreatedBy(user);
        ExpenseGroup savedGroup = groupRepository.save(group);

        String ownerDisplay = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName().trim()
                : user.getUsername();

        GroupMember ownerMember = new GroupMember();
        ownerMember.setGroup(savedGroup);
        ownerMember.setName(ownerDisplay);
        ownerMember.setEmail(user.getEmail());
        ownerMember.setLinkedUser(user);
        memberRepository.save(ownerMember);

        Set<String> seenNames = new HashSet<>();
        seenNames.add(ownerDisplay.toLowerCase());

        if (request.getMembers() != null) {
            for (CreateGroupRequest.MemberInput m : request.getMembers()) {
                if (m.getName() == null || m.getName().isBlank()) {
                    continue;
                }
                String name = m.getName().trim();
                if (!seenNames.add(name.toLowerCase())) {
                    continue;
                }
                GroupMember member = new GroupMember();
                member.setGroup(savedGroup);
                member.setName(name);
                member.setEmail(m.getEmail() != null && !m.getEmail().isBlank() ? m.getEmail().trim() : null);
                memberRepository.save(member);
            }
        }

        return buildDetail(requireGroup(user, savedGroup.getId()), user);
    }

    @Transactional
    public ExpenseGroupDetailDto addMember(User user, Long groupId, AddMemberRequest request) {
        ExpenseGroup group = requireGroup(user, groupId);
        String name = request.getName().trim();
        boolean duplicate = memberRepository.findByGroupIdOrderByIdAsc(groupId).stream()
                .anyMatch(m -> m.getName().equalsIgnoreCase(name));
        if (duplicate) {
            throw new BusinessValidationException("Member '" + name + "' already exists in this group.");
        }
        GroupMember member = new GroupMember();
        member.setGroup(group);
        member.setName(name);
        member.setEmail(request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim() : null);
        memberRepository.save(member);
        return buildDetail(group, user);
    }

    @Transactional
    public ExpenseGroupDetailDto addGroupExpense(User user, Long groupId, GroupExpenseRequest request) {
        ExpenseGroup group = requireGroup(user, groupId);
        List<GroupMember> allMembers = memberRepository.findByGroupIdOrderByIdAsc(groupId);
        if (allMembers.isEmpty()) {
            throw new BusinessValidationException("Group has no members.");
        }

        GroupMember payer = memberRepository.findByIdAndGroupId(request.getPaidByMemberId(), groupId)
                .orElseThrow(() -> new BusinessValidationException("Selected payer does not belong to this group."));

        BigDecimal totalAmount = request.getTotalAmount().setScale(2, RoundingMode.HALF_UP);

        Map<Long, BigDecimal> splitMap = new LinkedHashMap<>();
        if (request.getSplitType() == SplitType.EQUAL) {
            List<GroupMember> participants;
            if (request.getParticipantMemberIds() != null && !request.getParticipantMemberIds().isEmpty()) {
                Set<Long> requestedIds = new LinkedHashSet<>(request.getParticipantMemberIds());
                participants = allMembers.stream().filter(m -> requestedIds.contains(m.getId())).toList();
                if (participants.size() != requestedIds.size()) {
                    throw new BusinessValidationException("All selected participants must belong to this group.");
                }
            } else {
                participants = allMembers;
            }
            if (participants.isEmpty()) {
                throw new BusinessValidationException("At least one participant is required.");
            }
            long totalCents = totalAmount.movePointRight(2).longValueExact();
            int count = participants.size();
            long baseCents = totalCents / count;
            int remainder = (int) (totalCents % count);

            for (int i = 0; i < count; i++) {
                long memberCents = baseCents + (i < remainder ? 1 : 0);
                splitMap.put(participants.get(i).getId(), BigDecimal.valueOf(memberCents, 2));
            }
        } else {
            if (request.getCustomSplits() == null || request.getCustomSplits().isEmpty()) {
                throw new BusinessValidationException("Custom split amounts are required.");
            }
            Map<Long, GroupMember> memberById = new HashMap<>();
            for (GroupMember m : allMembers) {
                memberById.put(m.getId(), m);
            }
            BigDecimal sum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            for (Map.Entry<Long, BigDecimal> entry : request.getCustomSplits().entrySet()) {
                if (!memberById.containsKey(entry.getKey())) {
                    throw new BusinessValidationException("Custom split references a member outside this group.");
                }
                BigDecimal share = entry.getValue() != null
                        ? entry.getValue().setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                if (share.compareTo(BigDecimal.ZERO) < 0) {
                    throw new BusinessValidationException("Split share cannot be negative.");
                }
                if (share.compareTo(BigDecimal.ZERO) > 0) {
                    splitMap.put(entry.getKey(), share);
                    sum = sum.add(share);
                }
            }
            if (splitMap.isEmpty()) {
                throw new BusinessValidationException("At least one member must have a positive share.");
            }
            if (sum.compareTo(totalAmount) != 0) {
                throw new BusinessValidationException(
                        "Custom split shares (" + sum + ") must equal total amount (" + totalAmount + ").");
            }
        }

        GroupExpense expense = new GroupExpense();
        expense.setGroup(group);
        expense.setDescription(request.getDescription().trim());
        expense.setTotalAmount(totalAmount);
        expense.setPaidByMember(payer);
        expense.setSplitType(request.getSplitType());
        expense.setExpenseDate(request.getExpenseDate() != null ? request.getExpenseDate() : LocalDate.now());
        GroupExpense savedExpense = groupExpenseRepository.save(expense);

        Map<Long, GroupMember> memberMap = new HashMap<>();
        for (GroupMember m : allMembers) {
            memberMap.put(m.getId(), m);
        }

        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<Long, BigDecimal> entry : splitMap.entrySet()) {
            ExpenseSplit split = new ExpenseSplit();
            split.setGroupExpense(savedExpense);
            split.setMember(memberMap.get(entry.getKey()));
            split.setShareAmount(entry.getValue());
            boolean isPayerSelf = entry.getKey().equals(payer.getId());
            split.setSettled(isPayerSelf);
            split.setSettledAt(isPayerSelf ? now : null);
            splitRepository.save(split);
        }

        budgetAndDailyLimitService.evaluateAlertsAfterExpense(user, savedExpense.getExpenseDate());
        return buildDetail(group, user);
    }

    @Transactional
    public ExpenseGroupDetailDto markSplitSettled(User user, Long groupId, Long splitId) {
        ExpenseGroup group = requireGroup(user, groupId);
        ExpenseSplit split = splitRepository.findByIdAndGroupExpenseGroupId(splitId, groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense split not found."));

        if (!split.isSettled()) {
            GroupMember payer = split.getGroupExpense().getPaidByMember();
            GroupMember debtor = split.getMember();
            if (!payer.getId().equals(debtor.getId())) {
                Settlement settlement = new Settlement();
                settlement.setGroup(group);
                settlement.setFromMember(debtor);
                settlement.setToMember(payer);
                settlement.setAmount(split.getShareAmount().setScale(2, RoundingMode.HALF_UP));
                settlement.setNote("Settled split for: " + split.getGroupExpense().getDescription());
                settlement.setSettledAt(LocalDateTime.now());
                settlementRepository.save(settlement);
            }
            split.setSettled(true);
            split.setSettledAt(LocalDateTime.now());
            splitRepository.save(split);
        }

        return buildDetail(group, user);
    }

    @Transactional
    public ExpenseGroupDetailDto recordSettlement(User user, Long groupId, SettlementRequest request) {
        ExpenseGroup group = requireGroup(user, groupId);
        if (request.getFromMemberId().equals(request.getToMemberId())) {
            throw new BusinessValidationException("Payer and recipient must be different members.");
        }
        GroupMember from = memberRepository.findByIdAndGroupId(request.getFromMemberId(), groupId)
                .orElseThrow(() -> new BusinessValidationException("From member not found in group."));
        GroupMember to = memberRepository.findByIdAndGroupId(request.getToMemberId(), groupId)
                .orElseThrow(() -> new BusinessValidationException("To member not found in group."));

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        Settlement settlement = new Settlement();
        settlement.setGroup(group);
        settlement.setFromMember(from);
        settlement.setToMember(to);
        settlement.setAmount(amount);
        settlement.setNote(request.getNote() != null ? request.getNote().trim() : null);
        settlement.setSettledAt(LocalDateTime.now());
        settlementRepository.save(settlement);

        // If debtor's net balance is now >= 0, mark their unsettled splits as settled
        ExpenseGroupDetailDto detail = buildDetail(group, user);
        Optional<MemberBalanceDto> fromBalance = detail.memberBalances().stream()
                .filter(b -> b.memberId().equals(from.getId()))
                .findFirst();
        if (fromBalance.isPresent() && fromBalance.get().netBalance().compareTo(BigDecimal.ZERO) >= 0) {
            List<GroupExpense> expenses = groupExpenseRepository.findByGroupIdOrderByExpenseDateDescIdDesc(groupId);
            for (GroupExpense ge : expenses) {
                for (ExpenseSplit sp : splitRepository.findByGroupExpenseId(ge.getId())) {
                    if (sp.getMember().getId().equals(from.getId()) && !sp.isSettled()) {
                        sp.setSettled(true);
                        sp.setSettledAt(LocalDateTime.now());
                        splitRepository.save(sp);
                    }
                }
            }
        }

        return buildDetail(group, user);
    }

    @Transactional
    public void deleteGroupExpense(User user, Long groupId, Long expenseId) {
        requireGroup(user, groupId);
        GroupExpense expense = groupExpenseRepository.findByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group expense not found."));
        groupExpenseRepository.delete(expense);
    }

    @Transactional
    public void deleteGroup(User user, Long groupId) {
        ExpenseGroup group = requireGroup(user, groupId);
        groupRepository.delete(group);
    }

    private ExpenseGroup requireGroup(User user, Long groupId) {
        return groupRepository.findByIdAndCreatedById(groupId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Expense group not found."));
    }

    private ExpenseGroupDetailDto buildDetail(ExpenseGroup group, User user) {
        List<GroupMember> members = memberRepository.findByGroupIdOrderByIdAsc(group.getId());
        List<GroupExpense> expenses = groupExpenseRepository.findByGroupIdOrderByExpenseDateDescIdDesc(group.getId());
        List<Settlement> settlements = settlementRepository.findByGroupIdOrderBySettledAtDescIdDesc(group.getId());

        Map<Long, BigDecimal> paidMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> shareMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> settPaidMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> settRecvMap = new LinkedHashMap<>();
        Map<Long, String> memberNames = new LinkedHashMap<>();

        for (GroupMember m : members) {
            paidMap.put(m.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            shareMap.put(m.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            settPaidMap.put(m.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            settRecvMap.put(m.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            memberNames.put(m.getId(), m.getName());
        }

        BigDecimal totalSpent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<GroupExpenseDto> expenseDtos = new ArrayList<>();

        for (GroupExpense ge : expenses) {
            BigDecimal amt = ge.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
            totalSpent = totalSpent.add(amt);
            Long payerId = ge.getPaidByMember().getId();
            paidMap.put(payerId, paidMap.getOrDefault(payerId, BigDecimal.ZERO).add(amt));

            List<ExpenseSplit> splits = splitRepository.findByGroupExpenseId(ge.getId());
            List<ExpenseSplitDto> splitDtos = new ArrayList<>();
            for (ExpenseSplit sp : splits) {
                Long mid = sp.getMember().getId();
                BigDecimal sAmt = sp.getShareAmount().setScale(2, RoundingMode.HALF_UP);
                shareMap.put(mid, shareMap.getOrDefault(mid, BigDecimal.ZERO).add(sAmt));
                splitDtos.add(new ExpenseSplitDto(
                        sp.getId(),
                        mid,
                        sp.getMember().getName(),
                        sAmt,
                        sp.isSettled()
                ));
            }
            expenseDtos.add(new GroupExpenseDto(
                    ge.getId(),
                    ge.getDescription(),
                    amt,
                    payerId,
                    ge.getPaidByMember().getName(),
                    ge.getSplitType(),
                    ge.getExpenseDate(),
                    splitDtos
            ));
        }

        List<SettlementDto> settlementDtos = new ArrayList<>();
        for (Settlement s : settlements) {
            BigDecimal amt = s.getAmount().setScale(2, RoundingMode.HALF_UP);
            Long fromId = s.getFromMember().getId();
            Long toId = s.getToMember().getId();
            settPaidMap.put(fromId, settPaidMap.getOrDefault(fromId, BigDecimal.ZERO).add(amt));
            settRecvMap.put(toId, settRecvMap.getOrDefault(toId, BigDecimal.ZERO).add(amt));

            settlementDtos.add(new SettlementDto(
                    s.getId(),
                    fromId,
                    s.getFromMember().getName(),
                    toId,
                    s.getToMember().getName(),
                    amt,
                    s.getNote(),
                    s.getSettledAt()
            ));
        }

        List<MemberBalanceDto> balances = new ArrayList<>();
        for (GroupMember m : members) {
            Long mid = m.getId();
            BigDecimal paid = paidMap.get(mid).setScale(2, RoundingMode.HALF_UP);
            BigDecimal share = shareMap.get(mid).setScale(2, RoundingMode.HALF_UP);
            BigDecimal sPaid = settPaidMap.get(mid).setScale(2, RoundingMode.HALF_UP);
            BigDecimal sRecv = settRecvMap.get(mid).setScale(2, RoundingMode.HALF_UP);
            BigDecimal net = paid.subtract(share).add(sPaid).subtract(sRecv).setScale(2, RoundingMode.HALF_UP);
            balances.add(new MemberBalanceDto(mid, m.getName(), paid, share, sPaid, sRecv, net));
        }

        List<SimplifiedDebtDto> pendingDebts = computeSimplifiedDebts(balances);
        List<GroupMemberDto> memberDtos = members.stream()
                .map(m -> new GroupMemberDto(
                        m.getId(),
                        m.getName(),
                        m.getEmail(),
                        m.getLinkedUser() != null && m.getLinkedUser().getId().equals(user.getId())
                ))
                .toList();

        return new ExpenseGroupDetailDto(
                group.getId(),
                group.getName(),
                group.getDescription(),
                totalSpent.setScale(2, RoundingMode.HALF_UP),
                memberDtos,
                balances,
                pendingDebts,
                expenseDtos,
                settlementDtos,
                validationService.extractCurrencySymbol(user.getCurrency())
        );
    }

    private List<SimplifiedDebtDto> computeSimplifiedDebts(List<MemberBalanceDto> balances) {
        record Node(Long id, String name, BigDecimal amount) {}

        Deque<Node> debtors = new ArrayDeque<>();
        Deque<Node> creditors = new ArrayDeque<>();

        for (MemberBalanceDto b : balances) {
            if (b.netBalance().compareTo(new BigDecimal("0.01")) >= 0) {
                creditors.add(new Node(b.memberId(), b.memberName(), b.netBalance()));
            } else if (b.netBalance().compareTo(new BigDecimal("-0.01")) <= 0) {
                debtors.add(new Node(b.memberId(), b.memberName(), b.netBalance().abs()));
            }
        }

        List<SimplifiedDebtDto> debts = new ArrayList<>();
        while (!debtors.isEmpty() && !creditors.isEmpty()) {
            Node debtor = debtors.poll();
            Node creditor = creditors.poll();
            BigDecimal settledAmt = debtor.amount().min(creditor.amount()).setScale(2, RoundingMode.HALF_UP);

            if (settledAmt.compareTo(BigDecimal.ZERO) > 0) {
                debts.add(new SimplifiedDebtDto(
                        debtor.id(), debtor.name(),
                        creditor.id(), creditor.name(),
                        settledAmt
                ));
            }

            BigDecimal debtorRem = debtor.amount().subtract(settledAmt);
            BigDecimal creditorRem = creditor.amount().subtract(settledAmt);
            if (debtorRem.compareTo(new BigDecimal("0.01")) >= 0) {
                debtors.addFirst(new Node(debtor.id(), debtor.name(), debtorRem));
            }
            if (creditorRem.compareTo(new BigDecimal("0.01")) >= 0) {
                creditors.addFirst(new Node(creditor.id(), creditor.name(), creditorRem));
            }
        }
        return debts;
    }
}
