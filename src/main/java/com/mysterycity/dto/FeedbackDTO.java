package com.mysterycity.dto;

import com.mysterycity.entity.Feedback;

import java.time.LocalDateTime;

// Avis
public record FeedbackDTO(
        Long id,
        String feedbackType,
        String gameMode,
        Integer rating,
        String comment,
        Long sessionId,
        Boolean isPublic,
        LocalDateTime createdAt,
        UserResumeDTO user
) {
    // Depuis l'entité
    public static FeedbackDTO from(Feedback f) {
        return new FeedbackDTO(
                f.getId(),
                f.getFeedbackType() != null ? f.getFeedbackType().name() : null,
                f.getGameMode() != null ? f.getGameMode().name() : null,
                f.getRating(),
                f.getComment(),
                f.getSessionId(),
                f.getIsPublic(),
                f.getCreatedAt(),
                UserResumeDTO.from(f.getUser())
        );
    }
}
