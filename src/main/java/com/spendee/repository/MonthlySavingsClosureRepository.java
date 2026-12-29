package com.spendee.repository;

import com.spendee.model.MonthlySavingsClosure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MonthlySavingsClosureRepository extends JpaRepository<MonthlySavingsClosure, Long> {

    boolean existsByUserIdAndClosureMonth(Integer userId, String closureMonth);

    Optional<MonthlySavingsClosure> findByUserIdAndClosureMonth(Integer userId, String closureMonth);

    List<MonthlySavingsClosure> findByUserIdOrderByClosureMonthDesc(Integer userId);
}
