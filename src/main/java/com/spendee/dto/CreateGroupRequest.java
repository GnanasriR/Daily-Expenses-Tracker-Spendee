package com.spendee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public class CreateGroupRequest {

    @NotBlank(message = "Group name is required.")
    @Size(max = 120, message = "Group name must be 120 characters or fewer.")
    private String name;

    @Size(max = 255, message = "Description must be 255 characters or fewer.")
    private String description;

    private List<MemberInput> members;

    public static class MemberInput {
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<MemberInput> getMembers() {
        return members;
    }

    public void setMembers(List<MemberInput> members) {
        this.members = members;
    }
}
