package com.mysterycity.dto;

import com.mysterycity.entity.User;

import java.time.LocalDateTime;

// Utilisateur
public record UserDTO(
        Long id,
        String username,
        String email,
        String role,
        Integer totalXp,
        Integer level,
        String rankTitle,
        Boolean lightMode,
        Integer completedChallenges,
        Integer totalAttempts,
        Integer correctAnswers,
        Integer currentStreak,
        Integer maxStreak,
        Boolean active,
        String provider,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime lastLogin
) {
    // Depuis l'entité
    public static UserDTO from(User u) {
        return new UserDTO(
                u.getId(),
                u.getUsername(),
                u.getEmail(),
                u.getRole() != null ? u.getRole().name() : null,
                u.getTotalXp(),
                u.getLevel(),
                u.getRankTitle(),
                u.getLightMode(),
                u.getCompletedChallenges(),
                u.getTotalAttempts(),
                u.getCorrectAnswers(),
                u.getCurrentStreak(),
                u.getMaxStreak(),
                u.getActive(),
                u.getProvider(),
                u.getCreatedAt(),
                u.getUpdatedAt(),
                u.getLastLogin()
        );
    }
}
