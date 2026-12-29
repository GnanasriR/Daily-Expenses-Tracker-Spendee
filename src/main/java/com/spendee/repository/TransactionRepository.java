package com.spendee.repository;

import com.spendee.model.Transaction;
import com.spendee.model.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndUserId(Long id, Integer userId);

    Optional<Transaction> findByLegacyExpenseId(Integer legacyExpenseId);

    boolean existsByUserIdAndCategoryId(Integer userId, Long categoryId);

    boolean existsByRecurringExpenseIdAndTransactionDate(Long recurringExpenseId, LocalDate transactionDate);

    List<Transaction> findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
            Integer userId, LocalDate startDate, LocalDate endDate);

    Page<Transaction> findByUserIdOrderByTransactionDateDescIdDesc(Integer userId, Pageable pageable);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = :type AND t.transactionDate BETWEEN :start AND :end")
    BigDecimal sumAmountByUserAndTypeBetween(
            @Param("userId") Integer userId,
            @Param("type") TransactionType type,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = :type")
    BigDecimal sumAllAmountByUserAndType(
            @Param("userId") Integer userId,
            @Param("type") TransactionType type);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = 'EXPENSE' AND t.category.id = :categoryId " +
           "AND t.transactionDate BETWEEN :start AND :end")
    BigDecimal sumExpenseByUserAndCategoryBetween(
            @Param("userId") Integer userId,
            @Param("categoryId") Long categoryId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(c.name, 'Uncategorized'), COALESCE(c.color, '#145374'), COALESCE(SUM(t.amount), 0), COUNT(t) " +
           "FROM Transaction t LEFT JOIN t.category c " +
           "WHERE t.user.id = :userId AND t.type = 'EXPENSE' AND t.transactionDate BETWEEN :start AND :end " +
           "GROUP BY c.id, c.name, c.color ORDER BY SUM(t.amount) DESC")
    List<Object[]> sumExpenseGroupedByCategoryBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT t.paymentMethod, COALESCE(SUM(t.amount), 0), COUNT(t) " +
           "FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = 'EXPENSE' AND t.transactionDate BETWEEN :start AND :end " +
           "GROUP BY t.paymentMethod ORDER BY SUM(t.amount) DESC")
    List<Object[]> sumExpenseGroupedByPaymentMethodBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = 'EXPENSE' AND t.recurringExpense IS NULL " +
           "AND t.transactionDate BETWEEN :start AND :end")
    BigDecimal sumRegularExpenseBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = 'EXPENSE' AND t.recurringExpense IS NOT NULL " +
           "AND t.transactionDate BETWEEN :start AND :end")
    BigDecimal sumRecurringExpenseBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @Query("SELECT MIN(t.transactionDate) FROM Transaction t WHERE t.user.id = :userId")
    LocalDate findEarliestTransactionDate(@Param("userId") Integer userId);

    @Query("SELECT t.transactionDate, COALESCE(SUM(t.amount), 0) " +
           "FROM Transaction t " +
           "WHERE t.user.id = :userId AND t.type = 'EXPENSE' AND t.transactionDate BETWEEN :start AND :end " +
           "GROUP BY t.transactionDate ORDER BY t.transactionDate ASC")
    List<Object[]> sumDailyExpenseBetween(
            @Param("userId") Integer userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);
}
