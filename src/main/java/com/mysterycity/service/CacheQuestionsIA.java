package com.mysterycity.service;

import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache mémoire du contenu généré par IA, indexé par clé arbitraire :
 * - quiz/arène : clé = ID de la tentative (Long)
 * - énigmes    : clé = "enigme:{userId}:{challengeId}" (les questions sont
 *   servies AVANT la création de la tentative)
 * Le contenu IA n'est pas persisté à la génération : il vit ici jusqu'à la
 * soumission (TTL 45 min), puis seules les questions répondues sont
 * enregistrées en BDD comme historique. Perdu au redémarrage WildFly.
 */
@ApplicationScoped
public class CacheQuestionsIA {

    private static final long TTL_MS = 45 * 60 * 1000;
    // Plafond mémoire : un joueur qui abandonne sans soumettre laisse une
    // entrée orpheline — sans borne, le cache gonflerait indéfiniment.
    private static final int MAX_ENTRIES = 2000;

    private record Entree(List<Question> questions, long timestamp) {}

    private final Map<String, Entree> cache = new ConcurrentHashMap<>();

    /** Clé pour les énigmes : le tirage est lié au joueur + au défi. */
    public static String cleEnigme(Long userId, Long challengeId) {
        return "enigme:" + userId + ":" + challengeId;
    }

    /** Vrai si la clé correspond à une question IA (id synthétique négatif). */
    public static boolean estQuestionIA(Long questionId) {
        return questionId != null && questionId < 0;
    }

    /** Mémorise les questions IA sous une clé (attemptId ou cleEnigme). */
    public void put(String cle, List<Question> questions) {
        if (cache.size() >= MAX_ENTRIES) purger();
        cache.put(cle, new Entree(questions, System.currentTimeMillis()));
    }

    /** Libère la mémoire : d'abord les expirées, puis les plus anciennes. */
    private void purger() {
        long maintenant = System.currentTimeMillis();
        cache.entrySet().removeIf(e -> maintenant - e.getValue().timestamp() > TTL_MS);
        if (cache.size() < MAX_ENTRIES) return;
        cache.entrySet().stream()
                .sorted(java.util.Comparator.comparingLong(e -> e.getValue().timestamp()))
                .limit(cache.size() / 10 + 1)
                .map(Map.Entry::getKey)
                .forEach(cache::remove);
    }

    /** Retourne les questions IA d'une clé, ou null si absentes/expirées. */
    public List<Question> get(String cle) {
        Entree e = cache.get(cle);
        if (e == null) return null;
        if (System.currentTimeMillis() - e.timestamp() > TTL_MS) {
            cache.remove(cle);
            return null;
        }
        return e.questions();
    }

    /** Libère les questions après soumission (ou abandon). */
    public void remove(String cle) {
        cache.remove(cle);
    }
}
