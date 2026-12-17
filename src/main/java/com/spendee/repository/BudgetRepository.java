package com.spendee.repository;

import com.spendee.model.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @Query("SELECT b FROM Budget b LEFT JOIN FETCH b.category WHERE b.user.id = :userId AND b.budgetMonth = :month ORDER BY b.category.id ASC")
    List<Budget> findByUserIdAndBudgetMonthWithCategory(@Param("userId") Integer userId, @Param("month") String month);

    Optional<Budget> findByIdAndUserId(Long id, Integer userId);

    Optional<Budget> findByUserIdAndBudgetMonthAndCategoryIsNull(Integer userId, String budgetMonth);

    Optional<Budget> findByUserIdAndBudgetMonthAndCategoryId(Integer userId, String budgetMonth, Long categoryId);
}
