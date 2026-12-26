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

/**
 * ============================================================================
 * ObjetCacheService — Jeu « chasse aux objets cachés » du Laboratoire.
 * ============================================================================
 * Chaque partie = une scène (fond du laboratoire) sur laquelle sont disséminés
 * des objets camouflés (emoji). Le joueur clique pour les trouver.
 *
 * Les sessions vivent en MÉMOIRE uniquement (comme le contenu IA) : positions
 * et objets trouvés sont contrôlés par le serveur — le client ne peut pas
 * truquer le nombre d'objets trouvés.
 * ============================================================================
 */
@ApplicationScoped
public class ObjetCacheService {

    /** Durée officielle d'une partie (secondes) — courte pour la difficulté */
    public static final int DUREE_PARTIE = 60;

    /** Nombre d'objets à cacher par partie — élevé = recherche difficile */
    public static final int NB_OBJETS = 10;

    /**
     * Thème « laboratoire » de secours : utilisé UNIQUEMENT si la table
     * objets_cache est vide (catalogue géré par l'admin en BD).
     */
    private static final String[][] CATALOGUE_SECOURS = {
            {"🧪", "fiole"}, {"⚗️", "alambic"}, {"🔬", "microscope"},
            {"🧫", "boîte de Pétri"}, {"🦠", "microbe"}, {"💊", "pilule"},
            {"🩺", "stéthoscope"}, {"🔭", "télescope"}, {"🧬", "ADN"},
            {"🗝️", "vieille clé"}, {"📜", "parchemin"}, {"🕷️", "araignée"},
            {"🐀", "souris"}, {"🧀", "fromage"}, {"🧂", "sel"}, {"📓", "cahier"},
            {"✏️", "crayon"}, {"🖊️", "stylo"}, {"📎", "trombone"}, {"🖇️", "chaine"},
    };

    /** Objet caché : identifiant, émoji, nom et position en % de la scène. */
    public record ObjetCache(String id, String emoji, String nom, double x, double y) { }

    /** Session de jeu : utilisateur, objets, trouvés, expiration. */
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

    /**
     * Démarre une partie : l'IA génère les objets à cacher à la volée
     * (thème variable à chaque partie). La table objets_cache n'est
     * qu'un secours si l'IA est indisponible, puis le catalogue codé
     * en dur en dernier recours.
     * @return sessionId + payload public (objets avec positions pour le rendu)
     */
    public Map<String, Object> demarrer(Long userId) {
        purgerSessionsExpirees();

        // 1) IA d'abord : objets cachés + carte puzzle frais à chaque partie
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

        // 2) Secours : catalogue BD géré par l'admin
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
                    5 + random.nextDouble() * 90,    // x : 5 % → 95 %
                    8 + random.nextDouble() * 80);  // y : 8 % → 88 %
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
        // Carte puzzle générée par IA (9 cases emoji) — absente si l'IA est KO,
        // le frontend retombe alors sur les images statiques.
        if (puzzleCases != null) {
            reponse.put("puzzle", Map.of(
                    "theme", puzzleTheme != null ? puzzleTheme : "Mystère",
                    "cases", puzzleCases));
        }
        return reponse;
    }

    /**
     * Marque un objet comme trouvé. Contrôlé serveur : session valide,
     * non expirée, objet existant et pas déjà trouvé.
     * @return true si la trouvaille est enregistrée
     */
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

    /**
     * Résultat final d'une partie : lit l'état serveur (nb trouvés) —
     * le client ne fournit JAMAIS le score.
     * @return int[]{trouves, total} ou null si session invalide
     */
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

    /** Supprime les sessions expirées (appel léger à chaque démarrage). */
    private void purgerSessionsExpirees() {
        Instant maintenant = Instant.now();
        sessions.values().removeIf(s -> maintenant.isAfter(s.expireLe));
    }
}
