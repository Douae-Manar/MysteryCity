package com.mysterycity.service;

import com.mysterycity.dao.ObjetCacheItemDAO;
import com.mysterycity.entity.ObjetCacheItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class ObjetCacheService {

    public static final int DUREE_PARTIE = 60;

    public static final int NB_OBJETS = 10;

    private static final String[][] CATALOGUE_SECOURS = {
            {"🧪", "fiole"}, {"⚗️", "alambic"}, {"🔬", "microscope"},
            {"🧫", "boîte de Pétri"}, {"🦠", "microbe"}, {"💊", "pilule"},
            {"🩺", "stéthoscope"}, {"🔭", "télescope"}, {"🧬", "ADN"},
            {"🗝️", "vieille clé"}, {"📜", "parchemin"}, {"🕷️", "araignée"},
            {"🐀", "souris"}, {"🧀", "fromage"}, {"🧂", "sel"}, {"📓", "cahier"},
            {"✏️", "crayon"}, {"🖊️", "stylo"}, {"📎", "trombone"}, {"🖇️", "chaine"},
    };

    // Objet caché
    public record ObjetCache(String id, String emoji, String nom, double x, double y) { }

    public static class SessionObjets {
        public Long userId;
        public Instant expireLe;
        public List<ObjetCache> objets = new ArrayList<>();
        public Set<String> trouves = ConcurrentHashMap.newKeySet();
    }

    @Inject
    private ObjetCacheItemDAO objetCacheItemDAO;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    private final Map<String, SessionObjets> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    // Démarre une recherche
    public Map<String, Object> demarrer(Long userId) {
        purgerSessionsExpirees();

        // Génère contenu IA
        List<String[]> catalogue = new ArrayList<>();
        List<Map<String, Object>> puzzleCases = null;
        String puzzleTheme = null;
        Map<String, Object> ia = generateurIA.genererPartieLabo();
        if (ia != null) {
            @SuppressWarnings("unchecked")
            List<String[]> objs = (List<String[]>) ia.getOrDefault("objets", List.of());
            catalogue.addAll(objs);
            @SuppressWarnings("unchecked")
            List<String[]> cases = (List<String[]>) ia.get("puzzle");
            if (cases != null) {
                puzzleCases = new ArrayList<>();
                for (String[] c : cases) {
                    puzzleCases.add(Map.of("emoji", c[0], "nom", c[1]));
                }
            }
            puzzleTheme = (String) ia.get("theme");
        }

        // 2) Secours: catalogue BD géré par l'admin
        if (catalogue.size() < NB_OBJETS) {
            List<String[]> bd = new ArrayList<>();
            try {
                for (ObjetCacheItem item : objetCacheItemDAO.findAll()) {
                    bd.add(new String[]{item.getEmoji(), item.getNom()});
                }
            } catch (Exception e) {
                bd.clear();
            }
            if (catalogue.isEmpty() && bd.isEmpty()) {
                bd = new ArrayList<>(List.of(CATALOGUE_SECOURS));
            }
            java.util.Collections.shuffle(bd, random);
            catalogue.addAll(bd);
        }
        java.util.Collections.shuffle(catalogue, random);

        SessionObjets session = new SessionObjets();
        session.userId = userId;
        session.expireLe = Instant.now().plusSeconds(DUREE_PARTIE + 120);

        List<Map<String, Object>> objetsPublics = new ArrayList<>();
        for (int i = 0; i < NB_OBJETS && i < catalogue.size(); i++) {
            String[] paire = catalogue.get(i);
            ObjetCache obj = new ObjetCache(
                    UUID.randomUUID().toString().substring(0, 8),
                    paire[0], paire[1],
                    5 + random.nextDouble() * 90, // x: 5 % → 95 %
                    8 + random.nextDouble() * 80); // y: 8 % → 88 %
            session.objets.add(obj);
            objetsPublics.add(Map.of(
                    "id", obj.id(),
                    "emoji", obj.emoji(),
                    "nom", obj.nom(),
                    "x", obj.x(),
                    "y", obj.y()));
        }

        String sessionId = UUID.randomUUID().toString();
        sessions.put(sessionId, session);

        Map<String, Object> reponse = new LinkedHashMap<>();
        reponse.put("sessionId", sessionId);
        reponse.put("durationSeconds", DUREE_PARTIE);
        reponse.put("objects", objetsPublics);
        if (puzzleCases != null) {
            reponse.put("puzzle", Map.of(
                    "theme", puzzleTheme != null ? puzzleTheme : "Mystère",
                    "cases", puzzleCases));
        }
        return reponse;
    }

    // Enregistre trouvaille
    public boolean trouver(Long userId, String sessionId, String objetId) {
        SessionObjets session = sessions.get(sessionId);
        if (session == null || !session.userId.equals(userId)
                || Instant.now().isAfter(session.expireLe)) {
            return false;
        }
        boolean existe = session.objets.stream().anyMatch(o -> o.id().equals(objetId));
        if (!existe) return false;
        return session.trouves.add(objetId);
    }

    // État final recherche
    public int[] etatFinal(Long userId, String sessionId) {
        SessionObjets session = sessions.get(sessionId);
        if (session == null || !session.userId.equals(userId)
                || Instant.now().isAfter(session.expireLe.plusSeconds(60))) {
            return null;
        }
        int trouves = session.trouves.size();
        sessions.remove(sessionId);
        return new int[]{trouves, session.objets.size()};
    }

    // Purge sessions expirées
    private void purgerSessionsExpirees() {
        Instant maintenant = Instant.now();
        sessions.values().removeIf(s -> maintenant.isAfter(s.expireLe));
    }
}

