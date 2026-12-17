package com.spendee.dto;

import com.spendee.model.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CategoryRequest {

    @NotBlank(message = "Category name is required.")
    @Size(max = 60, message = "Category name must be 60 characters or fewer.")
    private String name;

    @NotNull(message = "Category type is required.")
    private TransactionType type = TransactionType.EXPENSE;

    @Size(max = 20, message = "Color code must be 20 characters or fewer.")
    private String color = "#145374";

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }
}
