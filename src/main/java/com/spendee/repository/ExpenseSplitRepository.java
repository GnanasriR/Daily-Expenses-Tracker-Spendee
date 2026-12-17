package com.spendee.repository;

import com.spendee.model.ExpenseSplit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {

    List<ExpenseSplit> findByGroupExpenseId(Long groupExpenseId);

    Optional<ExpenseSplit> findByIdAndGroupExpenseGroupId(Long splitId, Long groupId);
}
