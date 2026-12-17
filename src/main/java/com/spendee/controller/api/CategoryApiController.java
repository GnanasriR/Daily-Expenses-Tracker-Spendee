package com.spendee.controller.api;

import com.spendee.dto.CategoryDto;
import com.spendee.dto.CategoryRequest;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.service.CategoryService;
import com.spendee.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryApiController {

    private final CategoryService categoryService;
    private final CurrentUserService currentUserService;

    public CategoryApiController(CategoryService categoryService, CurrentUserService currentUserService) {
        this.categoryService = categoryService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<CategoryDto> list(@RequestParam(required = false) TransactionType type) {
        return categoryService.getUserCategories(requireUser(), type);
    }

    @PostMapping
    public ResponseEntity<CategoryDto> create(@Valid @RequestBody CategoryRequest request) {
        CategoryDto created = categoryService.createCategory(requireUser(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        categoryService.deleteCategory(requireUser(), id);
        return ResponseEntity.noContent().build();
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
