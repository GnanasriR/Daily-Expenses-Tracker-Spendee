package com.spendee.repository;

import com.spendee.model.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Integer> {

    List<Expense> findByOwnerIdAndDateOrderByIdDesc(Integer ownerId, String date);

    List<Expense> findByOwnerIdOrderByIdAsc(Integer ownerId);

    @Query("SELECT COALESCE(SUM(e.amount), 0.0) FROM Expense e WHERE e.owner.id = :ownerId")
    Double sumAmountByOwnerId(@Param("ownerId") Integer ownerId);

    @Query("SELECT COALESCE(SUM(e.amount), 0.0) FROM Expense e WHERE e.owner.id = :ownerId AND e.date = :date")
    Double sumAmountByOwnerIdAndDate(@Param("ownerId") Integer ownerId, @Param("date") String date);

    @Query("SELECT COALESCE(SUM(e.amount), 0.0) FROM Expense e WHERE e.owner.id = :ownerId AND e.date LIKE CONCAT(:monthPrefix, '-%')")
    Double sumAmountByOwnerIdAndMonthPrefix(@Param("ownerId") Integer ownerId, @Param("monthPrefix") String monthPrefix);

    @Query("SELECT e.name, COALESCE(SUM(e.amount), 0.0) FROM Expense e " +
           "WHERE e.owner.id = :ownerId AND e.date LIKE CONCAT(:monthPrefix, '-%') " +
           "GROUP BY e.name ORDER BY e.name ASC")
    List<Object[]> sumGroupedByNameForMonth(@Param("ownerId") Integer ownerId, @Param("monthPrefix") String monthPrefix);
}
