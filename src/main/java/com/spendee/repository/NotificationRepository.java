package com.spendee.repository;

import com.spendee.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop30ByUserIdOrderByCreatedAtDesc(Integer userId);

    long countByUserIdAndIsReadFalse(Integer userId);

    Optional<Notification> findByIdAndUserId(Long id, Integer userId);

    boolean existsByUserIdAndReferenceKey(Integer userId, String referenceKey);
}
