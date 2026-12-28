package com.mysterycity.dto;

import com.mysterycity.entity.AttemptAnswer;
import com.mysterycity.entity.Question;

import java.time.LocalDateTime;

// Réponse de tentative
public record AttemptAnswerDTO(
        Long id,
        Long questionId,
        String questionText,
        String userAnswer,
        String correctAnswer,
        Boolean isCorrect,
        Integer pointsEarned,
        Integer timeTaken,
        LocalDateTime answeredAt
) {
    // Depuis l'entité
    public static AttemptAnswerDTO from(AttemptAnswer a) {
        Question q = a.getQuestion();
        return new AttemptAnswerDTO(
                a.getId(),
                q != null ? q.getId() : null,
                q != null ? q.getQuestionText() : null,
                a.getUserAnswer(),
                a.getCorrectAnswer(),
                a.getIsCorrect(),
                a.getPointsEarned(),
                a.getTimeTaken(),
                a.getAnsweredAt()
        );
    }
}
