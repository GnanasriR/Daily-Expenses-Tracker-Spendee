package com.spendee.repository;

import com.spendee.model.SavingsGoal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {

    List<SavingsGoal> findByUserIdOrderByTargetDateAscIdDesc(Integer userId);

    Optional<SavingsGoal> findByIdAndUserId(Long id, Integer userId);
}
