package com.spendee.repository;

import com.spendee.model.RecurringExpense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringExpenseRepository extends JpaRepository<RecurringExpense, Long> {

    List<RecurringExpense> findByUserIdOrderByNextPaymentDateAscIdDesc(Integer userId);

    Optional<RecurringExpense> findByIdAndUserId(Long id, Integer userId);

    List<RecurringExpense> findByActiveTrueAndNextPaymentDateLessThanEqual(LocalDate date);

    List<RecurringExpense> findByUserIdAndActiveTrueAndNextPaymentDateLessThanEqual(Integer userId, LocalDate date);
}
