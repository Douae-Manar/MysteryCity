package com.mysterycity.service;

import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Génère les contenus « ambiance » multijoueur via l'IA :
 * messages de chat des bots (Traître, Escape), missions secrètes et
 * indices contextuels d'Escape Room. Chaque méthode renvoie null si
 * l'IA est indisponible → l'appelant retombe sur le contenu statique.
 * Le LLM ne sert qu'au TEXTE : votes, enquêtes et rôles restent
 * déterministes côté serveur (règles du jeu D.5).
 */
@ApplicationScoped
public class ServiceChatIA {

    @Inject
    private ClientIA clientIA;

    public boolean disponible() {
        return clientIA.disponible();
    }

    // ------------------------------------------------------------------
    // Bots — messages de chat contextuels
    // ------------------------------------------------------------------

    /**
     * Message de débat pour un bot du Traître. Le rôle du bot est donné
     * au prompt pour adapter le ton (traître = diversion, citoyen =
     * suspicion, détective = orientation) sans jamais le révéler.
     * @return texte du message, ou null si IA indisponible
     */
    public String messageDebat(GameSession session, SessionPlayer bot,
                               List<String> joueursVivants) {
        if (!disponible()) return null;
        try {
            String role = bot.getRole() != null ? bot.getRole().name() : "CITOYEN";
            String consigne = switch (role) {
                case "TRAITOR" -> "Tu es le traître : accuse subtilement un "
                        + "innocent pour te camoufler, sans te trahir.";
                case "DETECTIVE" -> "Tu es le détective : oriente les votes "
                        + "vers le suspect le plus probable, sans révéler ton rôle.";
                default -> "Tu es un citoyen : exprime une suspicion ou une "
                        + "analyse logique sur les joueurs.";
            };
            String prompt = """
                    Tu joues à "Le Traître", un jeu de société de déduction sociale.
                    Écris UN SEUL message de chat en français, max 15 mots,
                    ton joueur ordinaire (pas de spoil, pas de mention de ton rôle).
                    %s
                    Contexte : round %d, joueurs en vie : %s.
                    Ton pseudo : %s.
                    Réponds UNIQUEMENT avec le message, sans guillemets.
                    """.formatted(consigne,
                            session.getCurrentRound() != null ? session.getCurrentRound() : 1,
                            String.join(", ", joueursVivants), bot.getDisplayName());
            return nettoyer(clientIA.demander(prompt, 0.9));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Message « partage d'indice » d'un bot dans l'Escape Room :
     * reformule l'indice avec ses propres mots au lieu de le copier.
     */
    public String messagePartageIndice(String pseudoBot, String indiceTexte,
                                       String titreEnigme) {
        if (!disponible()) return null;
        try {
            String prompt = """
                    Tu joues à un Escape Room multijoueur. Tu es %s.
                    Tu écris UN message de chat en français, max 20 mots,
                    pour aider tes coéquipiers sur l'énigme "%s".
                    Indice à partager : %s
                    Reformule-le avec tes mots (ne le copie pas mot pour mot),
                    ton joueur pressé mais serviable.
                    Réponds UNIQUEMENT avec le message, sans guillemets.
                    """.formatted(pseudoBot, titreEnigme, indiceTexte);
            return nettoyer(clientIA.demander(prompt, 0.8));
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Missions secrètes — Traître
    // ------------------------------------------------------------------

    /**
     * Génère une mission secrète pour un joueur humain du Traître.
     * @return texte de la mission, ou null si IA indisponible
     */
    public String missionSecrete(String pseudoJoueur, int roundMax) {
        if (!disponible()) return null;
        try {
            String prompt = """
                    Tu es le game master du jeu "Le Traître" (déduction sociale,
                    %d rounds max). Crée UNE mission secrète courte pour le
                    joueur "%s", en français, max 15 mots, orientée action
                    (ex: "découvre qui a voté pour toi", "fais accuser un
                    joueur au prochain débat").
                    Réponds UNIQUEMENT avec la mission, sans guillemets.
                    """.formatted(roundMax, pseudoJoueur);
            return nettoyer(clientIA.demander(prompt, 0.9));
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Indices dynamiques — Escape Room
    // ------------------------------------------------------------------

    /**
     * Génère un indice contextuel pour une énigme Escape Room, en tenant
     * compte des indices déjà donnés (progressivité, pas de répétition).
     * @return texte de l'indice, ou null si IA indisponible
     */
    public String indiceEscape(String titreEnigme, String description,
                               String solutionAttendue, List<String> dejaDonnes) {
        if (!disponible()) return null;
        try {
            String historique = dejaDonnes.isEmpty() ? "aucun"
                    : String.join(" | ", dejaDonnes);
            String prompt = """
                    Tu es le game master d'un Escape Room. L'énigme "%s" : %s
                    Sa solution est : %s
                    Indices déjà donnés au joueur : %s
                    Génère UN nouvel indice en français, max 20 mots, qui
                    avance le joueur SANS donner la réponse, différent des
                    indices déjà donnés.
                    Réponds UNIQUEMENT avec l'indice, sans guillemets.
                    """.formatted(titreEnigme, description, solutionAttendue, historique);
            return nettoyer(clientIA.demander(prompt, 0.7));
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------

    /** Nettoie la réponse IA : une seule ligne, guillemets retirés, taille bornée. */
    private String nettoyer(String brut) {
        if (brut == null) return null;
        String t = brut.trim().replaceAll("^[\"'«»]+|[\"'«»]+$", "")
                .replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return null;
        return t.length() > 300 ? t.substring(0, 300) : t;
    }
}
