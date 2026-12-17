package com.spendee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AddMemberRequest {

    @NotBlank(message = "Member name is required.")
    @Size(max = 80, message = "Member name must be 80 characters or fewer.")
    private String name;

    @Size(max = 120, message = "Email must be 120 characters or fewer.")
    private String email;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
