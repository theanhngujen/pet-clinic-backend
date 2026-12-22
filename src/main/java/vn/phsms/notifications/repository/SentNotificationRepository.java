package vn.phsms.notifications.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.notifications.entity.NotificationKind;
import vn.phsms.notifications.entity.SentNotification;

public interface SentNotificationRepository extends JpaRepository<SentNotification, UUID> {

    boolean existsByKindAndSubjectId(NotificationKind kind, UUID subjectId);
}
