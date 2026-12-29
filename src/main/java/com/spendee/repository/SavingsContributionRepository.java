package com.spendee.repository;

import com.spendee.model.SavingsContribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface SavingsContributionRepository extends JpaRepository<SavingsContribution, Long> {

    List<SavingsContribution> findBySavingsGoalIdOrderByContributionDateDescIdDesc(Long savingsGoalId);

    @Query("SELECT c FROM SavingsContribution c JOIN FETCH c.savingsGoal " +
           "WHERE c.user.id = :userId AND c.contributionDate BETWEEN :start AND :end " +
           "ORDER BY c.contributionDate DESC, c.id DESC")
    List<SavingsContribution> findByUserIdAndContributionDateBetweenWithGoal(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM SavingsContribution c " +
           "WHERE c.user.id = :userId AND c.contributionDate BETWEEN :start AND :end")
    BigDecimal sumAmountByUserBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM SavingsContribution c WHERE c.user.id = :userId")
    BigDecimal sumAllAmountByUser(@Param("userId") Integer userId);

    @Query("SELECT MIN(c.contributionDate) FROM SavingsContribution c WHERE c.user.id = :userId")
    LocalDate findEarliestContributionDate(@Param("userId") Integer userId);
}
