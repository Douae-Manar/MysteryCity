package com.mysterycity.service;

import com.mysterycity.entity.Enigme;
import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Génère du contenu de jeu à la volée via l'IA (ClientIA — Gemini par défaut) :
 * questions QCM de quiz, devinettes d'énigmes et plateaux Memory à thème.
 * Le contenu généré n'est JAMAIS stocké en BDD : il vit en mémoire le temps
 * de la partie, puis seules les réponses réellement données sont historisées.
 *
 * Double vérification pour les QCM : un second appel indépendant doit
 * retrouver la même bonne réponse, sinon la question est rejetée.
 * Sans clé API ou en cas d'erreur → liste/vide, le service retombe sur la BDD.
 */
@ApplicationScoped
public class GenerateurQuestionsIA {

    // IDs synthétiques négatifs : identifient le contenu IA côté client
    // sans collision avec les IDs BDD (positifs).
    private static final AtomicLong ID_SYNTETIQUE = new AtomicLong(-1);

    @Inject
    private ClientIA clientIA;

    /** Vrai si une clé API est configurée — sinon tout le monde reste sur la BDD. */
    public boolean disponible() {
        return clientIA.disponible();
    }

    // ------------------------------------------------------------------
    // Quiz — questions QCM par catégorie
    // ------------------------------------------------------------------

    /**
     * Génère jusqu'à {@code nombre} questions QCM vérifiées pour une catégorie.
     * @param textesDejaVus Textes déjà répondus par le joueur (anti-répétition)
     */
    public List<Question> generer(Question.QuestionCategory categorie, int nombre,
                                  List<String> textesDejaVus) {
        return generer(categorie, nombre, textesDejaVus, null);
    }

    /**
     * Variante avec niveau joueur : le prompt ajuste la difficulté
     * (questions adaptatives — un débutant ne reçoit pas de questions de niveau 10).
     */
    public List<Question> generer(Question.QuestionCategory categorie, int nombre,
                                  List<String> textesDejaVus, Integer niveauJoueur) {
        if (!disponible()) return List.of();
        try {
            JsonArray brutes = clientIA.extraireJson(clientIA.demander(
                    promptQuiz(categorie, nombre, textesDejaVus, niveauJoueur), 0.8));
            List<Question> candidates = new ArrayList<>();
            for (int i = 0; i < brutes.size(); i++) {
                Question q = versQuestion(brutes.getJsonObject(i), categorie, Question.Difficulty.MEDIUM);
                if (q != null) candidates.add(q);
            }
            if (candidates.isEmpty()) return List.of();
            List<Question> verifiees = verifierQCM(candidates);
            verifiees.stream().limit(nombre).forEach(q -> q.setId(ID_SYNTETIQUE.getAndDecrement()));
            return verifiees.stream().limit(nombre).toList();
        } catch (Exception e) {
            return List.of(); // IA indisponible → fallback BDD silencieux
        }
    }

    // ------------------------------------------------------------------
    // Énigmes — devinettes avec 4 propositions (clic, pas de saisie)
    // ------------------------------------------------------------------

    /**
     * Génère des devinettes logiques vérifiées — même mécanique QCM que le
     * quiz mais contenu « énigme » (devinette + propositions plausibles).
     * Catégorie portée : SCIENCES par convention (l'ENUM BDD n'a pas LOGIQUE).
     * @param textesDejaVus Devinettes déjà vues par le joueur
     */
    public List<Question> genererEnigmes(int nombre, List<String> textesDejaVus) {
        if (!disponible()) return List.of();
        try {
            JsonArray brutes = clientIA.extraireJson(clientIA.demander(
                    promptEnigmes(nombre, textesDejaVus), 0.8));
            List<Question> candidates = new ArrayList<>();
            for (int i = 0; i < brutes.size(); i++) {
                Question q = versQuestion(brutes.getJsonObject(i),
                        Question.QuestionCategory.SCIENCES, Question.Difficulty.EASY);
                if (q != null) candidates.add(q);
            }
            if (candidates.isEmpty()) return List.of();
            List<Question> verifiees = verifierQCM(candidates);
            verifiees.stream().limit(nombre).forEach(q -> q.setId(ID_SYNTETIQUE.getAndDecrement()));
            return verifiees.stream().limit(nombre).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    // ------------------------------------------------------------------
    // Escape Room — énigmes coopératives (énoncé public + solution + indice)
    // ------------------------------------------------------------------

    /**
     * Génère des énigmes Escape Room pour compléter le catalogue BDD quand
     * il contient moins de 3 énigmes actives. Les Enigme retournées sont
     * transientes (jamais persistées dans le catalogue) : titre, description
     * (énoncé visible par tous), solution courte et indice d'aide.
     * @param titresDejaVus Titres déjà présents dans la partie (anti-répétition)
     */
    public List<Enigme> genererEnigmesEscape(int nombre, List<String> titresDejaVus) {
        if (!disponible()) return List.of();
        try {
            JsonArray brutes = clientIA.extraireJson(clientIA.demander(
                    promptEnigmesEscape(nombre, titresDejaVus), 0.8));
            List<Enigme> result = new ArrayList<>();
            for (int i = 0; i < brutes.size() && result.size() < nombre; i++) {
                JsonObject o = brutes.getJsonObject(i);
                String titre = o.getString("titre", "").trim();
                String solution = o.getString("solution", "").trim();
                if (titre.isEmpty() || solution.isEmpty()) continue;
                Enigme e = new Enigme();
                e.setTitle(titre.length() > 200 ? titre.substring(0, 200) : titre);
                String desc = o.getString("description", "").trim();
                e.setDescription(desc.isEmpty() ? null : desc);
                e.setSolution(solution.length() > 4000 ? solution.substring(0, 4000) : solution);
                String indice = o.getString("indice", "").trim();
                e.setClueText(indice.isEmpty() ? null : indice);
                result.add(e);
            }
            return result;
        } catch (Exception e) {
            return List.of(); // IA indisponible → le service retombe sur le catalogue
        }
    }

    /** Prompt de génération d'énigmes Escape Room : énoncé public + solution + indice. */
    private String promptEnigmesEscape(int nombre, List<String> vues) {
        String interdit = vues.isEmpty() ? "" :
                "\nNE REPROPOSE PAS ces énigmes : " + String.join(" | ", vues);
        return """
                Tu es le game master d'un Escape Room coopératif (jeu vidéo Mystery City).
                Génère %d énigmes en français, par difficulté croissante.
                Pour chaque énigme fournis :
                - "titre" : nom court (max 8 mots)
                - "description" : l'énoncé complet, visible par tous les joueurs (max 40 mots)
                - "solution" : la réponse exacte attendue — un seul mot ou une courte
                  expression, sans ambiguïté (max 5 mots)
                - "indice" : UN indice qui aide à résoudre SANS révéler la réponse (max 20 mots)
                Varie les types : logique, mathématiques simples, observation, suites,
                codes, culture générale.
                %s
                Réponds UNIQUEMENT avec un tableau JSON, sans texte autour :
                [{"titre":"...","description":"...","solution":"...","indice":"..."}]
                """.formatted(nombre, interdit);
    }

    // ------------------------------------------------------------------
    // Memory — plateau à thème (paires inédits)
    // ------------------------------------------------------------------

    // Thèmes Memory déjà servis (anti-répétition, borné à 200 — mémoire vive)
    private final java.util.Set<String> themesMemoryServis =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Génère un thème Memory + 8 paires de cartes éducatives.
     * Les thèmes déjà servis sont exclus du prompt (anti-répétition).
     * @return Map {theme, paires:[{a,b}×8]} ou null si IA indisponible
     */
    public Map<String, Object> genererPlateauMemory() {
        if (!disponible()) return null;
        try {
            List<String> themesDejaVus = List.copyOf(themesMemoryServis);
            String interdits = themesDejaVus.isEmpty() ? "" :
                    "\nNE REPROPOSE PAS ces thèmes déjà utilisés : " + String.join(" | ", themesDejaVus);
            String prompt = """
                    Tu es le générateur de contenu du jeu vidéo éducatif Mystery City.
                    Invente UN thème de cartes mémoire original et éducatif%s
                    (exemples de style : "capitales et pays", "formules et sciences",
                    "histoire et événements", "code et concepts").
                    Puis crée exactement 8 paires de cartes : chaque paire associe
                    deux éléments liés du thème (ex: "Paris" ↔ "France").
                    RÈGLES : textes courts (max 4 mots), paires non ambiguës,
                    aucune paire en double.
                    Réponds UNIQUEMENT avec un objet JSON, sans texte autour :
                    {"theme":"...","paires":[{"a":"...","b":"..."},...]}
                    """.formatted(interdits);
            String contenu = clientIA.demander(prompt, 0.9);
            int debut = contenu.indexOf('{');
            int fin = contenu.lastIndexOf('}');
            if (debut < 0 || fin <= debut) return null;
            try (jakarta.json.JsonReader reader = jakarta.json.Json.createReader(
                    new java.io.StringReader(contenu.substring(debut, fin + 1)))) {
                JsonObject obj = reader.readObject();
                String theme = obj.getString("theme", "").trim();
                JsonArray paires = obj.getJsonArray("paires");
                if (theme.isEmpty() || paires.size() < 6) return null;
                List<Map<String, String>> cartes = new ArrayList<>();
                for (int i = 0; i < paires.size() && cartes.size() < 8; i++) {
                    JsonObject p = paires.getJsonObject(i);
                    String a = p.getString("a", "").trim();
                    String b = p.getString("b", "").trim();
                    if (!a.isEmpty() && !b.isEmpty() && !a.equalsIgnoreCase(b)) {
                        cartes.add(Map.of("a", a, "b", b));
                    }
                }
                if (cartes.size() < 6) return null;
                // Anti-répétition : mémorise le thème (borné à 200)
                if (themesMemoryServis.size() >= 200) themesMemoryServis.clear();
                themesMemoryServis.add(theme.toLowerCase());
                return Map.of("theme", theme, "paires", cartes);
            }
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Vérification QCM — second appel indépendant sur les bonnes réponses
    // ------------------------------------------------------------------

    private List<Question> verifierQCM(List<Question> candidates) throws Exception {
        String contenu = clientIA.demander(promptVerification(candidates), 0.1);
        JsonArray indices = clientIA.extraireJson(contenu);
        List<Question> ok = new ArrayList<>();
        for (int i = 0; i < candidates.size() && i < indices.size(); i++) {
            Question q = candidates.get(i);
            int attendu = "ABCD".indexOf(q.getCorrectAnswer());
            if (attendu == indices.getInt(i)) ok.add(q);
        }
        return ok;
    }

    // ------------------------------------------------------------------
    // Prompts et parsing
    // ------------------------------------------------------------------

    private String promptQuiz(Question.QuestionCategory cat, int nombre,
                              List<String> vues) {
        return promptQuiz(cat, nombre, vues, null);
    }

    private String promptQuiz(Question.QuestionCategory cat, int nombre,
                              List<String> vues, Integer niveauJoueur) {
        String theme = switch (cat) {
            case PROGRAMMATION -> "programmation (Java, algorithmique, structures de données)";
            case CULTURE -> "culture générale et histoire";
            case PAYS_DRAPEAUX -> "géographie, pays et drapeaux";
            case SCIENCES -> "sciences (physique, biologie, espace, santé)";
        };
        // Niveau joueur → consigne de difficulté adaptée (questions adaptatives)
        String niveau = niveauJoueur == null ? "" : switch (niveauJoueur) {
            case 1, 2 -> "- niveau débutant : questions simples et grand public\n";
            case 3, 4 -> "- niveau intermédiaire : difficulté moyenne\n";
            default -> "- niveau avancé : questions difficiles mais équitables\n";
        };
        return promptQCM(nombre, theme, vues, "questions QCM de quiz", niveau);
    }

    private String promptEnigmes(int nombre, List<String> vues) {
        return promptQCM(nombre,
                "devinettes et énigmes logiques (suite logique, mathématiques "
                        + "simples, observation, culture générale)",
                vues, "devinettes énigmes",
                "- Les énigmes doivent être des devinettes malines ou des\n"
                        + "  suites/logiques, jamais des questions sèches de cours\n");
    }

    private String promptQCM(int nombre, String theme, List<String> vues,
                             String typeContenu, String consignesExtra) {
        String interdit = vues.isEmpty() ? "" :
                "\nNE REPROPOSE PAS ces éléments déjà vus : " + String.join(" | ", vues);
        return """
                Tu es le générateur de contenu du jeu vidéo éducatif Mystery City.
                Génère %d %s en français sur le thème : %s.%s
                RÈGLES STRICTES :
                - 4 options plausibles par question, une seule correcte
                - "correct" = index de la bonne option (0 à 3), réparti aléatoirement
                - contenu varié, sans piège ambigu
                %s- options courtes (max 12 mots), énoncé max 25 mots
                Réponds UNIQUEMENT avec un tableau JSON, sans texte autour :
                [{"question":"...","options":["...","...","...","..."],"correct":0}]
                """.formatted(nombre, typeContenu, theme, interdit, consignesExtra);
    }

    private String promptVerification(List<Question> questions) {
        StringBuilder sb = new StringBuilder(
                "Pour chaque question QCM ci-dessous, donne UNIQUEMENT le numéro "
                        + "(0 à 3) de la bonne option. Réponds avec un tableau JSON "
                        + "d'entiers, même ordre : [0,2,1]\n");
        for (Question q : questions) {
            sb.append("Q: ").append(q.getQuestionText()).append('\n');
            sb.append("A: ").append(q.getOptionA()).append('\n');
            sb.append("B: ").append(q.getOptionB()).append('\n');
            sb.append("C: ").append(q.getOptionC()).append('\n');
            sb.append("D: ").append(q.getOptionD()).append("\n\n");
        }
        return sb.toString();
    }

    /** Convertit un objet JSON brut en Question transiente ; null si invalide. */
    private Question versQuestion(JsonObject brut, Question.QuestionCategory cat,
                                  Question.Difficulty difficulte) {
        try {
            String texte = brut.getString("question").trim();
            JsonArray options = brut.getJsonArray("options");
            int correct = brut.getInt("correct");
            if (texte.isEmpty() || texte.length() > 480 || options.size() != 4
                    || correct < 0 || correct > 3) {
                return null;
            }
            List<String> opts = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                String o = options.getString(i).trim();
                if (o.isEmpty() || o.length() > 480) return null;
                opts.add(o);
            }
            // Mélange les options : la bonne réponse ne doit pas toujours être en A
            List<Integer> ordre = new ArrayList<>(List.of(0, 1, 2, 3));
            Collections.shuffle(ordre);

            Question q = new Question();
            q.setQuestionText(texte);
            q.setCategory(cat);
            q.setDifficulty(difficulte);
            q.setPoints(10);
            q.setOptionA(opts.get(ordre.get(0)));
            q.setOptionB(opts.get(ordre.get(1)));
            q.setOptionC(opts.get(ordre.get(2)));
            q.setOptionD(opts.get(ordre.get(3)));
            // La bonne option était à l'index `correct` avant mélange
            int nouvellePosition = ordre.indexOf(correct);
            q.setCorrectAnswer("ABCD".substring(nouvellePosition, nouvellePosition + 1));
            q.setActive(true);
            return q;
        } catch (Exception e) {
            return null;
        }
    }
}
