package com.mysterycity.dto;

import com.mysterycity.entity.User;

// Résumé utilisateur
public record UserResumeDTO(Long id, String username) {
    // Depuis l'entité
    public static UserResumeDTO from(User u) {
        return u == null ? null : new UserResumeDTO(u.getId(), u.getUsername());
    }
}
