package com.mysterycity.service;

import com.mysterycity.entity.Question;
import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

/**
 * ============================================================================
 * QuizService — Logique métier du Quiz (Bibliothèque) — BF06.
 * ============================================================================
 * Référence cahier des charges §6.2 :
 *   - 5 questions QCM à réponse unique (A/B/C/D)
 *   - Bonne réponse = 20 points, mauvaise = 0 (max 100)
 *   - Réussite si score >= 60/100 (soit 3 bonnes réponses sur 5)
 *
 * Règles communes §6.1 :
 *   - Les bonnes réponses ne sont JAMAIS envoyées au navigateur (RG02).
 *     Le service compare les réponses du joueur avec celles de la base,
 *     chargées côté serveur via ProgressionService.loadCorrectAnswers.
 *   - Les XP sont calculés et attribués par ProgressionService (BF10).
 *
 * @ApplicationScoped : un seul service partagé, sans état.
 * ============================================================================
 */
@ApplicationScoped
public class QuizService {

    /** Seuil de réussite du quiz (cahier des charges §6.2) */
    public static final int PASS_THRESHOLD = 60;

    /** Points par bonne réponse */
    public static final int POINTS_PER_CORRECT = 20;

    @Inject private ProgressionService progressionService;

    /**
     * Corrige les réponses du quiz et renvoie le résultat (score, success).
     *
     * @param challengeId      ID du défi (Bibliothèque)
     * @param userAnswers      Map {id_question -> "A"/"B"/"C"/"D"} envoyé
     *                         par le navigateur via le formulaire
     * @param questions        Liste des questions du défi (celles chargées
     *                         SANS la bonne réponse — voir QuestionDAO)
     * @return GameResult avec score sur 100, success, XP à attribuer (0 ici,
     *         les XP sont calculés dans ProgressionService.recordAttempt)
     */
    public GameResult evaluate(Long challengeId,
                               Map<Long, String> userAnswers,
                               List<Question> questions) {

        // 1) Charge les bonnes réponses CÔTÉ SERVEUR (jamais depuis le
        // navigateur — RG02).
        Map<Long, String> correct = progressionService.loadCorrectAnswers(challengeId);
        Map<Long, Integer> points = progressionService.loadPoints(challengeId);

        // 2) Compte le nombre de bonnes réponses
        int correctCount = 0;
        int totalScore = 0;

        for (Question q : questions) {
            String userAnswer = userAnswers.get(q.getId());
            String expected   = correct.get(q.getId());

            // Comparaison insensible à la casse : "a" == "A"
            if (userAnswer != null && expected != null
                && userAnswer.trim().equalsIgnoreCase(expected.trim())) {

                correctCount++;
                int pts = points.getOrDefault(q.getId(), POINTS_PER_CORRECT);
                totalScore += pts;
            }
        }

        // 3) Score borné à 100 (sécurité : impossible d'avoir > 100)
        totalScore = Math.min(totalScore, 100);

        // 4) Réussite si score >= 60 (cahier des charges §6.2)
        boolean success = totalScore >= PASS_THRESHOLD;

        // 5) Les XP sont calculés dans ProgressionService (BF10, RG06).
        //    Ici on renvoie 0 : la vraie valeur dépend de isFirstSuccess.
        GameResult result = new GameResult(totalScore, success, 0);
        result.setMessage(correctCount + " / " + questions.size() + " bonnes réponses");
        return result;
    }
}
