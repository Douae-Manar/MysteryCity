package com.mysterycity.dto;

import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;

import java.time.LocalDateTime;
import java.util.List;

// Tentative
public record AttemptDTO(
        Long id,
        Long challengeId,
        String challengeTitle,
        Integer score,
        Integer xpEarned,
        Integer correctAnswers,
        Integer totalQuestions,
        Integer timeTaken,
        Boolean completed,
        Boolean passed,
        double successRate,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        List<AttemptAnswerDTO> answers
) {
    // Depuis l'entité
    public static AttemptDTO from(Attempt a) {
        ChallengeRef defi = ChallengeRef.of(a.getChallenge());
        return new AttemptDTO(
                a.getId(),
                defi.id(),
                defi.title(),
                a.getScore(),
                a.getXpEarned(),
                a.getCorrectAnswers(),
                a.getTotalQuestions(),
                a.getTimeTaken(),
                a.getCompleted(),
                a.getPassed(),
                a.getSuccessRate(),
                a.getStartedAt(),
                a.getCompletedAt(),
                a.getAnswers() != null
                        ? a.getAnswers().stream().map(AttemptAnswerDTO::from).toList()
                        : List.of()
        );
    }

    // Référence défi
    private record ChallengeRef(Long id, String title) {
        static ChallengeRef of(com.mysterycity.entity.Challenge c) {
            return c == null ? new ChallengeRef(null, null)
                    : new ChallengeRef(c.getId(), c.getTitle());
        }
    }
}
