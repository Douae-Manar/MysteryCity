package com.mysterycity.dto;

import com.mysterycity.entity.Challenge;

import java.time.LocalDateTime;

// Défi
public record ChallengeDTO(
        Long id,
        String title,
        String description,
        String type,
        String location,
        Integer level,
        Integer xpReward,
        Integer passingScore,
        Integer timeLimit,
        Integer minPlayers,
        Integer maxPlayers,
        Integer sortOrder,
        Boolean active,
        String submodeLabel,
        String bannerImage,
        String gameUrl,
        String difficulty,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    // Depuis l'entité
    public static ChallengeDTO from(Challenge c) {
        Challenge.ChallengeType t = c.getType();
        return new ChallengeDTO(
                c.getId(),
                c.getTitle(),
                c.getDescription(),
                t != null ? t.name() : null,
                c.getLocation() != null ? c.getLocation().name() : null,
                c.getLevel(),
                c.getXpReward(),
                c.getPassingScore(),
                c.getTimeLimit(),
                c.getMinPlayers(),
                c.getMaxPlayers(),
                c.getSortOrder(),
                c.getActive(),
                t != null ? t.getSubmodeLabel() : null,
                t != null ? t.getBannerImage() : null,
                t != null ? t.getGameUrl() : null,
                c.getDifficulty() != null ? c.getDifficulty().name() : null,
                c.getCreatedAt(),
                c.getUpdatedAt()
        );
    }
}
