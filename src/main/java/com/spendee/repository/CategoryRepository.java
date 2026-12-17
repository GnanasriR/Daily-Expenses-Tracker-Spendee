package com.spendee.repository;

import com.spendee.model.Category;
import com.spendee.model.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByUserIdOrderByTypeAscNameAsc(Integer userId);

    List<Category> findByUserIdAndTypeOrderByNameAsc(Integer userId, TransactionType type);

    Optional<Category> findByIdAndUserId(Long id, Integer userId);

    Optional<Category> findByUserIdAndNameIgnoreCaseAndType(Integer userId, String name, TransactionType type);

    boolean existsByUserIdAndNameIgnoreCaseAndType(Integer userId, String name, TransactionType type);
}
