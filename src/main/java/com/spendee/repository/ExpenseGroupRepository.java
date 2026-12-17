package com.spendee.repository;

import com.spendee.model.ExpenseGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, Long> {

    List<ExpenseGroup> findByCreatedByIdOrderByCreatedAtDesc(Integer createdById);

    Optional<ExpenseGroup> findByIdAndCreatedById(Long id, Integer createdById);
}
