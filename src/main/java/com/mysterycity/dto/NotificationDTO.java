package com.mysterycity.dto;

import com.mysterycity.entity.Notification;

import java.time.LocalDateTime;

// Notification
public record NotificationDTO(
        Long id,
        String type,
        String title,
        String message,
        String actionUrl,
        Boolean isRead,
        LocalDateTime readAt,
        LocalDateTime createdAt,
        UserResumeDTO user
) {
    // Depuis l'entité
    public static NotificationDTO from(Notification n) {
        return new NotificationDTO(
                n.getId(),
                n.getType() != null ? n.getType().name() : null,
                n.getTitle(),
                n.getMessage(),
                n.getActionUrl(),
                n.getIsRead(),
                n.getReadAt(),
                n.getCreatedAt(),
                UserResumeDTO.from(n.getUser())
        );
    }
}
