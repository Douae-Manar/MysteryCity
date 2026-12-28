package com.mysterycity.service;

import com.mysterycity.entity.Question;
import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

@ApplicationScoped
public class QuizService {

    public static final int PASS_THRESHOLD = 60;

    public static final int POINTS_PER_CORRECT = 20;

    @Inject private ProgressionService progressionService;

    // Évalue le quiz
    public GameResult evaluate(Long challengeId,
                               Map<Long, String> userAnswers,
                               List<Question> questions) {

        Map<Long, String> correct = progressionService.loadCorrectAnswers(challengeId);
        Map<Long, Integer> points = progressionService.loadPoints(challengeId);

        // 2) Compte le nombre de bonnes réponses
        int correctCount = 0;
        int totalScore = 0;

        for (Question q : questions) {
            String userAnswer = userAnswers.get(q.getId());
            String expected   = correct.get(q.getId());

            // Comparaison insensible à la casse: "a" == "A"
            if (userAnswer != null && expected != null
                && userAnswer.trim().equalsIgnoreCase(expected.trim())) {

                correctCount++;
                int pts = points.getOrDefault(q.getId(), POINTS_PER_CORRECT);
                totalScore += pts;
            }
        }

        // Score borné à 100
        totalScore = Math.min(totalScore, 100);

        // 4) Réussite si score >= 60
        boolean success = totalScore >= PASS_THRESHOLD;

        GameResult result = new GameResult(totalScore, success, 0);
        result.setMessage(correctCount + " / " + questions.size() + " bonnes réponses");
        return result;
    }
}

