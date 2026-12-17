package com.spendee.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "budgets",
    indexes = {
        @Index(name = "idx_budgets_user_month", columnList = "user_id, budget_month"),
        @Index(name = "idx_budgets_category", columnList = "category_id")
    }
)
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "budget_month", nullable = false, length = 7)
    private String budgetMonth;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "alert_80_sent", nullable = false)
    private boolean alert80Sent = false;

    @Column(name = "alert_90_sent", nullable = false)
    private boolean alert90Sent = false;

    @Column(name = "alert_100_sent", nullable = false)
    private boolean alert100Sent = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Budget() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getBudgetMonth() {
        return budgetMonth;
    }

    public void setBudgetMonth(String budgetMonth) {
        this.budgetMonth = budgetMonth;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public boolean isAlert80Sent() {
        return alert80Sent;
    }

    public void setAlert80Sent(boolean alert80Sent) {
        this.alert80Sent = alert80Sent;
    }

    public boolean isAlert90Sent() {
        return alert90Sent;
    }

    public void setAlert90Sent(boolean alert90Sent) {
        this.alert90Sent = alert90Sent;
    }

    public boolean isAlert100Sent() {
        return alert100Sent;
    }

    public void setAlert100Sent(boolean alert100Sent) {
        this.alert100Sent = alert100Sent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
