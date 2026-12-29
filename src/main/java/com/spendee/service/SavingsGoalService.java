package com.spendee.service;

import com.spendee.dto.ContributionRequest;
import com.spendee.dto.SavingsGoalDto;
import com.spendee.dto.SavingsGoalRequest;
import com.spendee.exception.ResourceNotFoundException;
import com.spendee.model.*;
import com.spendee.repository.SavingsContributionRepository;
import com.spendee.repository.SavingsGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class SavingsGoalService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SavingsGoalRepository savingsGoalRepository;
    private final SavingsContributionRepository contributionRepository;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final NotificationService notificationService;

    public SavingsGoalService(
            SavingsGoalRepository savingsGoalRepository,
            SavingsContributionRepository contributionRepository,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            NotificationService notificationService) {
        this.savingsGoalRepository = savingsGoalRepository;
        this.contributionRepository = contributionRepository;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<SavingsGoalDto> getGoals(User user) {
        return savingsGoalRepository.findByUserIdOrderByTargetDateAscIdDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public SavingsGoalDto createGoal(User user, SavingsGoalRequest request) {
        SavingsGoal goal = new SavingsGoal();
        goal.setUser(user);
        goal.setTitle(request.getTitle().trim());
        goal.setTargetAmount(request.getTargetAmount().setScale(2, RoundingMode.HALF_UP));
        goal.setSavedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        goal.setTargetDate(request.getTargetDate());
        goal.setStatus(GoalStatus.ACTIVE);
        return toDto(savingsGoalRepository.save(goal));
    }

    @Transactional
    public SavingsGoalDto updateGoal(User user, Long goalId, SavingsGoalRequest request) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found."));
        goal.setTitle(request.getTitle().trim());
        goal.setTargetAmount(request.getTargetAmount().setScale(2, RoundingMode.HALF_UP));
        goal.setTargetDate(request.getTargetDate());
        goal.setStatus(goal.getSavedAmount().compareTo(goal.getTargetAmount()) >= 0
                ? GoalStatus.COMPLETED
                : GoalStatus.ACTIVE);
        return toDto(savingsGoalRepository.save(goal));
    }

    @Transactional
    public void deleteGoal(User user, Long goalId) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found."));
        savingsGoalRepository.delete(goal);
    }

    @Transactional
    public SavingsGoalDto addContribution(User user, Long goalId, ContributionRequest request) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found."));

        BigDecimal contribAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        SavingsContribution contribution = new SavingsContribution();
        contribution.setSavingsGoal(goal);
        contribution.setUser(user);
        contribution.setAmount(contribAmount);
        contribution.setNote(request.getNote() != null ? request.getNote().trim() : null);
        contribution.setContributionDate(request.getContributionDate() != null ? request.getContributionDate() : LocalDate.now());
        contributionRepository.save(contribution);
        budgetAndDailyLimitService.evaluateAlertsAfterExpense(user, contribution.getContributionDate());

        BigDecimal updatedSaved = goal.getSavedAmount().add(contribAmount).setScale(2, RoundingMode.HALF_UP);
        goal.setSavedAmount(updatedSaved);
        if (updatedSaved.compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus(GoalStatus.COMPLETED);
            notificationService.createIfAbsent(
                    user,
                    "Savings Goal Reached!",
                    "Congratulations! You reached your savings goal '" + goal.getTitle() + "'.",
                    NotificationType.GOAL_COMPLETED,
                    NotificationSeverity.SUCCESS,
                    "GOAL_COMPLETED:" + goal.getId()
            );
        } else {
            goal.setStatus(GoalStatus.ACTIVE);
        }
        SavingsGoal savedGoal = savingsGoalRepository.save(goal);
        return toDto(savedGoal);
    }

    public SavingsGoalDto toDto(SavingsGoal goal) {
        BigDecimal target = goal.getTargetAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal saved = goal.getSavedAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = target.subtract(saved).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal pct = target.compareTo(BigDecimal.ZERO) > 0
                ? saved.multiply(HUNDRED).divide(target, 2, RoundingMode.HALF_UP).min(HUNDRED.setScale(2, RoundingMode.HALF_UP))
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<SavingsGoalDto.ContributionDto> contribDtos = contributionRepository
                .findBySavingsGoalIdOrderByContributionDateDescIdDesc(goal.getId())
                .stream()
                .map(c -> new SavingsGoalDto.ContributionDto(
                        c.getId(),
                        c.getAmount().setScale(2, RoundingMode.HALF_UP),
                        c.getNote(),
                        c.getContributionDate()
                ))
                .toList();

        return new SavingsGoalDto(
                goal.getId(),
                goal.getTitle(),
                target,
                saved,
                remaining,
                pct,
                goal.getTargetDate(),
                goal.getStatus(),
                contribDtos
        );
    }
}
