package com.ticketapp.notificationservice.notification;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface NotificationRepository extends MongoRepository<NotificationRecord, String> {
    List<NotificationRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
}
