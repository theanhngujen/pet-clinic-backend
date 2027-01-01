package com.phs.notifications.repository;

import com.phs.notifications.entity.NotificationKind;
import com.phs.notifications.entity.SentNotification;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SentNotificationRepository extends JpaRepository<SentNotification, UUID> {

    boolean existsByKindAndSubjectId(NotificationKind kind, UUID subjectId);
}
