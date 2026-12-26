package com.mysterycity.service;

import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Collectors;

@ApplicationScoped
public class ServiceChatIA {

    @Inject
    private ClientIA clientIA;

    // Vérifie la disponibilité
    public boolean disponible() {
        return clientIA.disponible();
    }

    // Bots — messages de chat contextuels

    public String messageDebat(GameSession session, SessionPlayer bot,
                               List<String> joueursVivants, List<String> historiqueChat,
                               String carteObjet, String dernierEchange, boolean botNomme) {
        if (!disponible()) return null;
        try {
            String role = bot.getRole() != null ? bot.getRole().name() : "CITOYEN";
            String consigne = switch (role) {
                case "TRAITOR" -> "Tu es le traître : tu n'as pas de carte, les innocents "
                        + "partagent un objet secret que tu ne connais pas. Donne des "
                        + "indices plausibles sans te trahir et déguise tes soupçons.";
                case "DETECTIVE" -> "Tu es le détective : oriente les votes vers le "
                        + "suspect le plus probable, sans révéler ton rôle.";
                default -> "Tu es un citoyen : participe à la déduction avec logique.";
            };
            String indiceCarte = carteObjet != null
                    ? " Ta carte secrète : " + carteObjet + " — les innocents ont tous "
                      + "la même : donne des indices liés à cet objet SANS jamais le "
                      + "nommer ni le définir."
                    : "";
            String reaction;
            if (dernierEchange == null) {
                reaction = carteObjet != null
                        ? " Prends la parole : donne UN indice lié à ta carte ou "
                          + "exprime un soupçon justifié par les messages précédents."
                        : " Prends la parole : sème le doute sur un joueur sans te "
                          + "trahir, en t'appuyant sur les messages précédents.";
            } else if (botNomme) {
                reaction = " On vient de t'interpeller (« " + dernierEchange + " ») : "
                        + "réponds directement à ce message. Si on t'accuse, défends-toi "
                        + "avec un indice de ta carte sans la révéler.";
            } else {
                reaction = " Réagis au message « " + dernierEchange + " » en restant "
                        + "dans le débat : confirme, contredis ou creuse le soupçon.";
            }
            String chat = historiqueChat.isEmpty() ? "aucun message récent"
                    : String.join(" | ", historiqueChat);
            String prompt = """
                    Tu joues à "Le Traître", un jeu de déduction sociale.
                    Écris UN SEUL message de chat en français, max 20 mots,
                    ton joueur ordinaire (pas de spoil, pas de mention de ton rôle).
                    %s%s%s
                    Contexte : round %d, joueurs en vie : %s.
                    Ton pseudo : %s.
                    Derniers messages du chat : %s
                    Réponds UNIQUEMENT avec le message, sans guillemets.
                    """.formatted(consigne, indiceCarte, reaction,
                            session.getCurrentRound() != null ? session.getCurrentRound() : 1,
                            String.join(", ", joueursVivants), bot.getDisplayName(), chat);
            return nettoyer(clientIA.demander(prompt, 0.9));
        } catch (Exception e) {
            return null;
        }
    }

    // Abrège le texte
    public static String abbrege(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    // Bot interpellé
    public static SessionPlayer botInterpole(List<SessionPlayer> bots, String texte) {
        if (texte == null || texte.isBlank()) return null;
        String bas = texte.toLowerCase();
        for (SessionPlayer b : bots) {
            String nom = b.getDisplayName();
            if (nom != null && nom.trim().length() >= 3
                    && bas.contains(nom.trim().toLowerCase())) {
                return b;
            }
        }
        return null;
    }

    // Message partage d'indice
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

    // Réponse sur énigme
    public String reponseEnigme(String titreEnigme, String description,
                                List<String> indicesPartages) {
        if (!disponible()) return null;
        try {
            String indices = indicesPartages.isEmpty() ? "aucun"
                    : String.join(" | ", indicesPartages);
            String prompt = """
                    Tu es un joueur coopératif d'un Escape Room. Énigme : "%s" — %s
                    Indices partagés par l'équipe : %s
                    Propose TA meilleure réponse à l'énigme, en français,
                    courte (max 10 mots), sans explication.
                    Réponds UNIQUEMENT avec la réponse, sans guillemets.
                    """.formatted(titreEnigme, description, indices);
            return nettoyer(clientIA.demander(prompt, 0.4));
        } catch (Exception e) {
            return null;
        }
    }

    // Missions secrètes — Traître

    public String missionSecrete(String pseudoJoueur, int roundMax) {
        return missionSecrete(pseudoJoueur, roundMax, List.of());
    }

    // Génère mission secrète
    public String missionSecrete(String pseudoJoueur, int roundMax, List<String> aEviter) {
        if (!disponible()) return null;
        try {
            String interdit = aEviter.isEmpty() ? ""
                    : "Ne propose PAS une mission identique ou trop proche de celles-ci : "
                            + String.join(" | ", aEviter) + ". ";
            String prompt = """
                    Tu es le game master du jeu "Le Traître" (déduction sociale,
                    %d rounds max). Crée UNE mission secrète courte pour le
                    joueur "%s", en français, max 15 mots, orientée action
                    (ex: "découvre qui a voté pour toi", "fais accuser un
                    joueur au prochain débat").
                    %sVarie le type d'action à chaque mission.
                    Réponds UNIQUEMENT avec la mission, sans guillemets.
                    """.formatted(roundMax, pseudoJoueur, interdit);
            return nettoyer(clientIA.demander(prompt, 0.9));
        } catch (Exception e) {
            return null;
        }
    }

    // Indices dynamiques — Escape Room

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

    // Nettoie la réponse IA
    public String nettoyer(String brut) {
        if (brut == null) return null;
        String t = brut.trim().replaceAll("^[\"'«»]+|[\"'«»]+$", "")
                .replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return null;
        return t.length() > 300 ? t.substring(0, 300) : t;
    }
}

