package com.mysterycity.service;

import com.mysterycity.entity.Question;
import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

@ApplicationScoped
public class LogicService {

    public static final int PASS_THRESHOLD = 60;

    @Inject private ProgressionService progressionService;

    // Évalue énigmes logique
    public GameResult evaluate(Long challengeId,
                               Map<Long, String> userAnswers,
                               List<Question> questions) {

        Map<Long, String> correct = progressionService.loadCorrectAnswers(challengeId);
        Map<Long, Integer> points  = progressionService.loadPoints(challengeId);

        int correctCount = 0;
        int totalScore   = 0;

        for (Question q : questions) {
            String userAnswer = userAnswers.get(q.getId());
            String expected   = correct.get(q.getId());

            // Pas de réponse => 0 point (abandon de la question)
            if (userAnswer == null || userAnswer.isBlank()) continue;

            // Normalisation: espaces + casse + numérique
            boolean ok = isAnswerMatching(userAnswer, expected);

            if (ok) {
                correctCount++;
                totalScore += points.getOrDefault(q.getId(), 20);
            }
        }

        // Score borné à 100
        totalScore = Math.min(totalScore, 100);
        boolean success = totalScore >= PASS_THRESHOLD;

        GameResult r = new GameResult(totalScore, success, 0);
        r.setMessage(correctCount + " / " + questions.size() + " énigmes résolues");
        return r;
    }

    // Évalue objets cachés
    public GameResult evaluateHiddenObjects(int foundCount, int wrongClicks, long timeSeconds) {
        if (foundCount < 0 || foundCount > 6 || wrongClicks < 0 || wrongClicks > 200
                || timeSeconds < 3 || timeSeconds > 600) {
            GameResult rejected = new GameResult(0, false, 0);
            rejected.setMessage("Résultat d'investigation incohérent — partie rejetée");
            return rejected;
        }

        int objectScore = foundCount * 12; // max 72
        int accuracyBonus = (foundCount == 0) ? 0 : Math.max(0, 14 - wrongClicks * 2);
        int timeBonus;
        if (foundCount < 6) {
            timeBonus = 0;
        } else if (timeSeconds <= 30) {
            timeBonus = 14;
        } else if (timeSeconds >= 120) {
            timeBonus = 0;
        } else {
            timeBonus = (int) Math.round(14.0 * (120 - timeSeconds) / 90.0);
        }

        int totalScore = Math.min(100, objectScore + accuracyBonus + timeBonus);
        boolean success = (foundCount == 6) || (totalScore >= PASS_THRESHOLD);

        GameResult r = new GameResult(totalScore, success, 0);
        r.setMessage(String.format("%d/6 artefacts trouvés · %d erreur(s) · %ds",
                foundCount, wrongClicks, timeSeconds));
        return r;
    }

    // Compare les réponses
    public static boolean isAnswerMatching(String userAnswer, String expected) {
        if (userAnswer == null || expected == null) return false;

        String u = normalize(userAnswer);
        String e = normalize(expected);

        if (u.isEmpty() || e.isEmpty()) return false;

        // Compare en nombre si possible
        Double uNum = tryParseDouble(u);
        Double eNum = tryParseDouble(e);
        if (uNum != null && eNum != null) {
            return uNum.equals(eNum);
        }

        // Sinon: comparaison de chaînes normalisées
        return u.equals(e);
    }

    // Normalise le texte
    public static String normalize(String s) {
        if (s == null) return "";
        return s.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    // Parse nombre ou null
    private static Double tryParseDouble(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

