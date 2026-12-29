package com.spendee.repository;

import com.spendee.model.ExpenseSplit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {

    List<ExpenseSplit> findByGroupExpenseId(Long groupExpenseId);

    Optional<ExpenseSplit> findByIdAndGroupExpenseGroupId(Long splitId, Long groupId);

    @Query("SELECT es FROM ExpenseSplit es " +
           "JOIN FETCH es.groupExpense ge " +
           "JOIN FETCH ge.group g " +
           "WHERE es.member.linkedUser.id = :userId " +
           "AND ge.expenseDate BETWEEN :start AND :end " +
           "ORDER BY ge.expenseDate DESC, es.id DESC")
    List<ExpenseSplit> findUserSplitsBetweenWithExpense(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(es.shareAmount), 0) FROM ExpenseSplit es " +
           "WHERE es.member.linkedUser.id = :userId " +
           "AND es.groupExpense.expenseDate BETWEEN :start AND :end")
    BigDecimal sumUserShareBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(es.shareAmount), 0) FROM ExpenseSplit es " +
           "WHERE es.member.linkedUser.id = :userId")
    BigDecimal sumAllUserShare(@Param("userId") Integer userId);

    @Query("SELECT MIN(es.groupExpense.expenseDate) FROM ExpenseSplit es " +
           "WHERE es.member.linkedUser.id = :userId")
    LocalDate findEarliestUserSplitDate(@Param("userId") Integer userId);
}
