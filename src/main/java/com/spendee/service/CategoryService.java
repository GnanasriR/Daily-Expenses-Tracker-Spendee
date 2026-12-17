package com.spendee.service;

import com.spendee.dto.CategoryDto;
import com.spendee.dto.CategoryRequest;
import com.spendee.exception.BusinessValidationException;
import com.spendee.exception.ResourceNotFoundException;
import com.spendee.model.Category;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.repository.CategoryRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private record SeedCategory(String name, TransactionType type, String color) {}

    private static final List<SeedCategory> DEFAULT_CATEGORIES = List.of(
            new SeedCategory("Food & Dining", TransactionType.EXPENSE, "#145374"),
            new SeedCategory("Groceries", TransactionType.EXPENSE, "#1a6b8f"),
            new SeedCategory("Transport", TransactionType.EXPENSE, "#10375c"),
            new SeedCategory("Utilities & Bills", TransactionType.EXPENSE, "#2a7f9e"),
            new SeedCategory("Rent & Housing", TransactionType.EXPENSE, "#0f3d5b"),
            new SeedCategory("Shopping", TransactionType.EXPENSE, "#3d8ea8"),
            new SeedCategory("Health & Medical", TransactionType.EXPENSE, "#198754"),
            new SeedCategory("Entertainment", TransactionType.EXPENSE, "#5a7a8c"),
            new SeedCategory("Education", TransactionType.EXPENSE, "#245c73"),
            new SeedCategory("Other", TransactionType.EXPENSE, "#7a9aab"),
            new SeedCategory("Salary", TransactionType.INCOME, "#198754"),
            new SeedCategory("Freelance", TransactionType.INCOME, "#145374"),
            new SeedCategory("Investments", TransactionType.INCOME, "#1a6b8f"),
            new SeedCategory("Gift & Bonus", TransactionType.INCOME, "#2a7f9e"),
            new SeedCategory("Other Income", TransactionType.INCOME, "#5a7a8c")
    );

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;

    public CategoryService(CategoryRepository categoryRepository, TransactionRepository transactionRepository) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public void ensureDefaultCategories(User user) {
        List<Category> existing = categoryRepository.findByUserIdOrderByTypeAscNameAsc(user.getId());
        if (!existing.isEmpty()) {
            return;
        }
        for (SeedCategory seed : DEFAULT_CATEGORIES) {
            if (!categoryRepository.existsByUserIdAndNameIgnoreCaseAndType(user.getId(), seed.name(), seed.type())) {
                categoryRepository.save(new Category(user, seed.name(), seed.type(), seed.color(), true));
            }
        }
    }

    @Transactional
    public List<CategoryDto> getUserCategories(User user, TransactionType type) {
        ensureDefaultCategories(user);
        List<Category> categories = type == null
                ? categoryRepository.findByUserIdOrderByTypeAscNameAsc(user.getId())
                : categoryRepository.findByUserIdAndTypeOrderByNameAsc(user.getId(), type);
        return categories.stream().map(this::toDto).toList();
    }

    @Transactional
    public CategoryDto createCategory(User user, CategoryRequest request) {
        ensureDefaultCategories(user);
        String trimmedName = request.getName().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCaseAndType(user.getId(), trimmedName, request.getType())) {
            throw new BusinessValidationException("Category '" + trimmedName + "' already exists for " + request.getType().name().toLowerCase() + ".");
        }
        String color = (request.getColor() != null && !request.getColor().isBlank())
                ? request.getColor().trim()
                : "#145374";
        Category saved = categoryRepository.save(new Category(user, trimmedName, request.getType(), color, false));
        return toDto(saved);
    }

    @Transactional
    public void deleteCategory(User user, Long categoryId) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
        if (category.isDefault()) {
            throw new BusinessValidationException("Default categories cannot be deleted.");
        }
        if (transactionRepository.existsByUserIdAndCategoryId(user.getId(), categoryId)) {
            throw new BusinessValidationException("Cannot delete a category that has existing transactions.");
        }
        categoryRepository.delete(category);
    }

    @Transactional
    public Category getOrFallbackCategory(User user, Long categoryId, TransactionType type) {
        ensureDefaultCategories(user);
        if (categoryId != null) {
            Category category = categoryRepository.findByIdAndUserId(categoryId, user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Selected category not found."));
            if (category.getType() != type) {
                throw new BusinessValidationException("Selected category does not match transaction type " + type + ".");
            }
            return category;
        }
        String fallbackName = type == TransactionType.INCOME ? "Other Income" : "Other";
        return categoryRepository.findByUserIdAndNameIgnoreCaseAndType(user.getId(), fallbackName, type)
                .orElseGet(() -> categoryRepository.findByUserIdAndTypeOrderByNameAsc(user.getId(), type)
                        .stream().findFirst().orElse(null));
    }

    public CategoryDto toDto(Category c) {
        return new CategoryDto(c.getId(), c.getName(), c.getType(), c.getColor(), c.isDefault());
    }
}
