package com.truckingsystem.repository;

import com.truckingsystem.entity.InAppNotification;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

public interface InAppNotificationRepository extends Repository<InAppNotification, UUID> {
    InAppNotification save(InAppNotification notification);

    List<InAppNotification> findAllByCompanyIdAndRecipientUserIdOrderByCreatedAtDesc(
            UUID companyId, UUID recipientUserId);

    java.util.Optional<InAppNotification> findByIdAndCompanyIdAndRecipientUserId(
            UUID id, UUID companyId, UUID recipientUserId);
}
