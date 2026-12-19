package com.truckingsystem.pojo;

import java.time.Instant;
import java.util.UUID;

public record InAppNotificationResponse(
        UUID notificationId,
        String notificationType,
        String title,
        String message,
        UUID relatedApplicationId,
        Instant createdAt,
        Instant readAt) {
}
