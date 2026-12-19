package com.truckingsystem.service;

import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.InAppNotification;
import com.truckingsystem.pojo.InAppNotificationResponse;
import com.truckingsystem.repository.InAppNotificationRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class InAppNotificationService {
    private final InAppNotificationRepository notificationRepository;
    private final TenantDatabaseContext tenantDatabaseContext;

    public InAppNotificationService(
            InAppNotificationRepository notificationRepository,
            TenantDatabaseContext tenantDatabaseContext) {
        this.notificationRepository = notificationRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
    }

    @Transactional(readOnly = true)
    public List<InAppNotificationResponse> listMine() {
        TenantContext.Scope scope = requireScope();
        tenantDatabaseContext.activate(scope.companyId());
        return notificationRepository
                .findAllByCompanyIdAndRecipientUserIdOrderByCreatedAtDesc(scope.companyId(), scope.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public InAppNotificationResponse markRead(UUID notificationId) {
        TenantContext.Scope scope = requireScope();
        tenantDatabaseContext.activate(scope.companyId());
        InAppNotification notification = notificationRepository
                .findByIdAndCompanyIdAndRecipientUserId(notificationId, scope.companyId(), scope.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notification.setDeliveryStatus("READ");
            notification = notificationRepository.save(notification);
        }
        return toResponse(notification);
    }

    private TenantContext.Scope requireScope() {
        return TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
    }

    private InAppNotificationResponse toResponse(InAppNotification notification) {
        return new InAppNotificationResponse(
                notification.getId(), notification.getNotificationType(), notification.getTitle(),
                notification.getMessage(), notification.getRelatedApplicationId(),
                notification.getCreatedAt(), notification.getReadAt());
    }
}
