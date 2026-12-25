package com.mysterycity.service;

import com.mysterycity.entity.Question;
import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

/**
 * ============================================================================
 * LogicService — Logique métier du Défi logique (Laboratoire) — BF08.
 * ============================================================================
 * Référence cahier des charges §6.4 :
 *   - 5 énigmes (suite de nombres, nombre manquant, déduction logique)
 *   - Bonne réponse = 20 points (max 100)
 *   - Réussite si score >= 60/100
 *   - Récompense : 100 XP à la première réussite
 *
 * SPÉCIFICITÉ (SC10 du cahier des charges) :
 *   Le joueur saisit sa réponse dans un champ texte (pas un QCM). Il faut
 *   donc NORMALISER la réponse avant de comparer :
 *     - supprimer les espaces superflus (avant, après, multiples)
 *     - ignorer la casse ("Oui" == "oui" == "OUI")
 *     - si la réponse est numérique, comparer en tant que nombre
 *       ("32" == "32.0" == " 32 ")
 * ============================================================================
 */
@ApplicationScoped
public class LogicService {

    /** Seuil de réussite du défi logique (cahier des charges §6.4) */
    public static final int PASS_THRESHOLD = 60;

    @Inject private ProgressionService progressionService;

    /**
     * Corrige les énigmes et renvoie le résultat.
     *
     * @param challengeId  ID du défi (Laboratoire)
     * @param userAnswers  Map {id_question -> "32", "oui", "5", ...}
     * @param questions    Liste des énigmes du défi
     */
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

            // Normalisation (SC10) : espaces + casse + numérique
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

    /**
     * ============================================================================
     * evaluateHiddenObjects — Évalue la partie d'objets cachés du Laboratoire.
     * ============================================================================
     * Contrôle de cohérence côté serveur (SC09/SC10 anti-triche) :
     *   - 6 artefacts alchimiques maximum dans la scène
     *   - temps plausible (entre 3 s et 600 s)
     *   - clics erronés bornés (>= 0)
     *
     * Barème (sur 100) :
     *   - Artefacts trouvés : jusqu'à 72 pts (12 pts × 6 objets)
     *   - Bonus précision   : jusqu'à 14 pts (-2 pts par erreur)
     *   - Bonus rapidité    : jusqu'à 14 pts (<= 30 s => 14 pts, >= 120 s => 0 pt)
     *   - Réussite          : 6/6 artefacts trouvés OU score >= 60
     * ============================================================================
     */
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

    /**
     * ============================================================================
     * Normalisation et comparaison des réponses (SC10).
     * ============================================================================
     * Étapes :
     *   1) trim : supprime les espaces au début et à la fin.
     *   2) lowerCase : "Oui" -> "oui" (insensible à la casse).
     *   3) collapseMultipleSpaces : "a  b" -> "a b".
     *   4) Si les deux réponses sont numériques : comparer comme Double.
     *      Cela permet à "32", "32.0", " 32 " de tous matcher.
     * ============================================================================
     */
    public static boolean isAnswerMatching(String userAnswer, String expected) {
        if (userAnswer == null || expected == null) return false;

        String u = normalize(userAnswer);
        String e = normalize(expected);

        if (u.isEmpty() || e.isEmpty()) return false;

        // Tentative de comparaison numérique (si les deux sont des nombres)
        Double uNum = tryParseDouble(u);
        Double eNum = tryParseDouble(e);
        if (uNum != null && eNum != null) {
            return uNum.equals(eNum);
        }

        // Sinon : comparaison de chaînes normalisées
        return u.equals(e);
    }

    /**
     * Normalise une réponse :
     *   - trim (espaces avant/après)
     *   - toLowerCase (insensible à la casse)
     *   - espaces multiples réduits à un seul
     */
    public static String normalize(String s) {
        if (s == null) return "";
        return s.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    /**
     * Tente de parser une chaîne en Double. Renvoie null si la chaîne
     * n'est pas un nombre (ex : "oui", "non", "abc").
     */
    private static Double tryParseDouble(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
