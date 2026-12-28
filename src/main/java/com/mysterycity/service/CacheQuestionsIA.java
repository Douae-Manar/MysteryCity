package com.mysterycity.service;

import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class CacheQuestionsIA {

    private static final long TTL_MS = 45 * 60 * 1000;
    private static final int MAX_ENTRIES = 2000;

    // Entrée de cache
    private record Entree(List<Question> questions, long timestamp) {}

    private final Map<String, Entree> cache = new ConcurrentHashMap<>();

    // Clé de cache énigme
    public static String cleEnigme(Long userId, Long challengeId) {
        return "enigme:" + userId + ":" + challengeId;
    }

    // Question IA ?
    public static boolean estQuestionIA(Long questionId) {
        return questionId != null && questionId < 0;
    }

    // Met en cache
    public void put(String cle, List<Question> questions) {
        if (cache.size() >= MAX_ENTRIES) purger();
        cache.put(cle, new Entree(questions, System.currentTimeMillis()));
    }

    // Purge entrées expirées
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

    // Récupère du cache
    public List<Question> get(String cle) {
        Entree e = cache.get(cle);
        if (e == null) return null;
        if (System.currentTimeMillis() - e.timestamp() > TTL_MS) {
            cache.remove(cle);
            return null;
        }
        return e.questions();
    }

    // Retire du cache
    public void remove(String cle) {
        cache.remove(cle);
    }
}
