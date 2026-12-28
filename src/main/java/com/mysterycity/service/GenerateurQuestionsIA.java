package com.mysterycity.service;

import com.mysterycity.entity.Enigme;
import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

@ApplicationScoped
public class GenerateurQuestionsIA {

    private static final AtomicLong ID_SYNTETIQUE = new AtomicLong(-1);

    @Inject
    private ClientIA clientIA;

    // Vérifie la disponibilité
    public boolean disponible() {
        return clientIA.disponible();
    }

    // Quiz — questions QCM par catégorie

    public List<Question> generer(Question.QuestionCategory categorie, int nombre,
                                  List<String> textesDejaVus) {
        return generer(categorie, nombre, textesDejaVus, null);
    }

    // Génère des questions
    public List<Question> generer(Question.QuestionCategory categorie, int nombre,
                                  List<String> textesDejaVus, Integer niveauJoueur) {
        return generer(categorie, nombre, textesDejaVus, niveauJoueur, null);
    }

    // Génère des questions
    public List<Question> generer(Question.QuestionCategory categorie, int nombre,
                                  List<String> textesDejaVus, Integer niveauJoueur, String topic) {
        if (!disponible()) return List.of();
        try {
            JsonArray brutes = clientIA.extraireJson(clientIA.demander(
                    promptQuiz(categorie, nombre, textesDejaVus, niveauJoueur, topic), 0.8));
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

    // Énigmes à choix multiple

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

    // Énigmes visuelles

    public List<Question> genererDrapeauxVisuels(int nombre, List<String> textesDejaVus) {
        if (!disponible()) return List.of();
        try {
            JsonArray brutes = clientIA.extraireJson(clientIA.demander(
                    promptDrapeauxVisuels(nombre, textesDejaVus), 0.8));
            List<Question> candidates = new ArrayList<>();
            for (int i = 0; i < brutes.size(); i++) {
                Question q = versEnigmeDrapeau(brutes.getJsonObject(i));
                if (q != null) candidates.add(q);
            }
            candidates.stream().limit(nombre)
                    .forEach(q -> q.setId(ID_SYNTETIQUE.getAndDecrement()));
            return candidates.stream().limit(nombre).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    // Prompt drapeaux visuels
    private String promptDrapeauxVisuels(int nombre, List<String> vues) {
        String interdit = vues.isEmpty() ? "" :
                "\nNE REPROPOSE PAS ces pays déjà vus : " + String.join(" | ", vues);
        return """
                Tu es le générateur de contenu du jeu vidéo éducatif Mystery City.
                Génère %d énigmes « devine le drapeau » en français.%s
                Le joueur VOIT l'image d'un drapeau et doit écrire le nom du pays.
                Pour chaque énigme fournis :
                - "question" : une courte consigne variée pour identifier le pays
                  (ex. "À quel pays appartient ce drapeau ?",
                  "Identifiez ce drapeau", "Ce drapeau représente quel pays ?").
                  Varie les formulations, ne répète pas toujours le même modèle.
                - "pays" : le nom exact du pays (ex. "Japon", "Égypte")
                - "iso" : code ISO à 2 lettres MINUSCULES du pays
                  (ex. "jp","eg","br") — sert à afficher le drapeau
                RÈGLES STRICTES :
                - pays variés (Europe, Amérique, Asie, Afrique, Océanie)
                - isos corrects et dans le même pays que "pays"
                - énoncé max 15 mots
                Réponds UNIQUEMENT avec un tableau JSON, sans texte autour :
                [{"question":"...","pays":"Japon","iso":"jp"}]
                """.formatted(nombre, interdit);
    }

    // Parse énigme drapeau
    private Question versEnigmeDrapeau(JsonObject brut) {
        try {
            String texte = brut.getString("question").trim();
            String pays = brut.getString("pays").trim();
            String iso = brut.getString("iso", "").trim().toLowerCase();
            if (texte.isEmpty() || texte.length() > 300 || pays.isEmpty()
                    || pays.length() > 120 || !iso.matches("[a-z]{2}")) {
                return null;
            }
            Question q = new Question();
            q.setQuestionText(texte);
            q.setCategory(Question.QuestionCategory.PAYS_DRAPEAUX);
            q.setDifficulty(Question.Difficulty.MEDIUM);
            q.setPoints(10);
            q.setImageUrl("https://flagcdn.com/w320/" + iso + ".png");
            q.setCorrectAnswer(pays);
            q.setOptionA("-");
            q.setOptionB("-");
            q.setOptionC("-");
            q.setOptionD("-");
            q.setActive(true);
            return q;
        } catch (Exception e) {
            return null;
        }
    }

    // Énigmes Escape Room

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
            return List.of(); // Repli catalogue si IA off
        }
    }

    // Prompt énigmes évasion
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

    // Objets cachés

    // Anti-répétition objets
    private final java.util.Set<String> objetsCachesServis =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    // Génère la partie labo
    public Map<String, Object> genererPartieLabo() {
        if (!disponible()) return null;
        try {
            String interdits = objetsCachesServis.isEmpty() ? "" :
                    "\nObjets déjà utilisés dans des parties précédentes (varie le thème et les objets) : "
                            + String.join(" | ",
                                    List.copyOf(objetsCachesServis).stream().limit(80).toList());
            String prompt = """
                    Tu es le générateur de contenu du jeu vidéo Mystery City (jeu « Objets Cachés & Puzzle »).
                    La ville est un lieu mysterious plein de secrets. Invente UN thème original et cohérent
                    pour la scène (exemples de style : "fête foraine", "laboratoire de l'étrange",
                    "carnaval vénitien", "atelier du détective", "musée des merveilles").
                    Puis produis :
                    1) "objets" : 14 objets à cacher sur la scène — chacun = UN émoji + UN nom court
                       en français (max 4 mots), en rapport avec le thème
                    2) "puzzle" : "cases" = exactement 9 cases pour une carte 3×3 — chaque case =
                       UN émoji + UN nom, en rapport avec le thème, avec une disposition cohérente
                       (ex: une scène, un rangement, un trésor, une carte au trésor)
                    RÈGLES STRICTES : émojis variés et reconnaissables ; jamais deux fois le même
                    émoji, ni dans les objets, ni dans les cases, ni entre les deux ; noms courts.
                    %s
                    Réponds UNIQUEMENT avec un objet JSON, sans texte autour :
                    {"theme":"...","objets":[{"emoji":"...","nom":"..."},...],"puzzle":{"cases":[{"emoji":"...","nom":"..."},...]}}
                    """.formatted(interdits);
            String contenu = clientIA.demander(prompt, 0.9);
            int debut = contenu.indexOf('{');
            int fin = contenu.lastIndexOf('}');
            if (debut < 0 || fin <= debut) return null;
            try (jakarta.json.JsonReader reader = jakarta.json.Json.createReader(
                    new java.io.StringReader(contenu.substring(debut, fin + 1)))) {
                JsonObject obj = reader.readObject();
                String theme = obj.getString("theme", "").trim();
                List<String[]> objets = extrairePairesEmojiNom(obj.getJsonArray("objets"), 14);
                if (objets.size() < 10) return null;
                JsonArray cases = null;
                if (obj.containsKey("puzzle") && !obj.isNull("puzzle")) {
                    JsonObject p = obj.getJsonObject("puzzle");
                    if (p.containsKey("cases")) cases = p.getJsonArray("cases");
                }
                List<String[]> puzzle = cases != null ? extrairePairesEmojiNom(cases, 9) : List.of();
                // Valide la carte puzzle
                List<String[]> puzzleFinal = puzzle.size() == 9 ? puzzle : null;
                for (String[] o : objets) {
                    if (objetsCachesServis.size() >= 300) objetsCachesServis.clear();
                    objetsCachesServis.add(o[1].toLowerCase());
                }
                Map<String, Object> res = new HashMap<>();
                res.put("objets", objets);
                res.put("theme", theme.isEmpty() ? "Mystère" : theme);
                if (puzzleFinal != null) res.put("puzzle", puzzleFinal);
                return res;
            }
        } catch (Exception e) {
            return null; // IA indisponible → le service retombe sur la BD
        }
    }

    // Carte commune du Traître

    // Anti-répétition objets
    private final java.util.Set<String> cartesServies =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    // Génère la carte commune
    public jakarta.json.JsonObject genererObjetCarte() {
        if (!disponible()) return null;
        try {
            String interdits = cartesServies.isEmpty() ? "" :
                    "\nObjets déjà utilisés dans des parties précédentes (varie !) : "
                            + String.join(" | ",
                                    List.copyOf(cartesServies).stream().limit(60).toList());
            String prompt = """
                    Tu es le générateur de contenu du jeu vidéo Mystery City (jeu « Place du Traître »).
                    Invente UN objet de « carte secrète commune » : un élément concret, évocateur
                    et facile à faire deviner en un mot (exemples de style : "une boussole",
                    "un éventail", "un grelot", "un sextant"). Tous les innocents partagent CET
                    objet ; le traître ne le connaît pas et doit le deviner aux indices.
                    Fournis :
                    - "emoji" : UN seul émoji illustrant l'objet
                    - "nom" : le nom court en français avec article (ex. "une boussole")
                    %s
                    Réponds UNIQUEMENT avec un objet JSON, sans texte autour :
                    {"emoji":"🧭","nom":"une boussole"}
                    """.formatted(interdits);
            String contenu = clientIA.demander(prompt, 0.9);
            int debut = contenu.indexOf('{');
            int fin = contenu.lastIndexOf('}');
            if (debut < 0 || fin <= debut) return null;
            try (jakarta.json.JsonReader reader = jakarta.json.Json.createReader(
                    new java.io.StringReader(contenu.substring(debut, fin + 1)))) {
                JsonObject obj = reader.readObject();
                String emoji = obj.getString("emoji", "").trim();
                String nom = obj.getString("nom", "").trim();
                if (emoji.isEmpty() || emoji.length() > 16
                        || nom.isEmpty() || nom.length() > 60) {
                    return null;
                }
                if (cartesServies.size() >= 200) cartesServies.clear();
                cartesServies.add(nom.toLowerCase());
                return jakarta.json.Json.createObjectBuilder()
                        .add("emoji", emoji).add("nom", nom).build();
            }
        } catch (Exception e) {
            return null; // Repli liste fixe
        }
    }

    // Extrait paires emoji/nom
    private List<String[]> extrairePairesEmojiNom(JsonArray arr, int max) {
        List<String[]> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.size() && out.size() < max; i++) {
            JsonObject o = arr.getJsonObject(i);
            String emoji = o.getString("emoji", "").trim();
            String nom = o.getString("nom", "").trim();
            if (!emoji.isEmpty() && !nom.isEmpty() && nom.length() <= 60) {
                out.add(new String[]{emoji, nom});
            }
        }
        return out;
    }

    // Memory — plateau à thème (paires inédits)

    // Anti-répétition thèmes
    private final java.util.Set<String> themesMemoryServis =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    // Génère plateau mémoire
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
                // Anti-répétition
                if (themesMemoryServis.size() >= 200) themesMemoryServis.clear();
                themesMemoryServis.add(theme.toLowerCase());
                return Map.of("theme", theme, "paires", cartes);
            }
        } catch (Exception e) {
            return null;
        }
    }

    // Vérifie les réponses QCM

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

    // Prompts et parsing

    private String promptQuiz(Question.QuestionCategory cat, int nombre,
                              List<String> vues) {
        return promptQuiz(cat, nombre, vues, null);
    }

    // Prompt quiz
    private String promptQuiz(Question.QuestionCategory cat, int nombre,
                              List<String> vues, Integer niveauJoueur) {
        return promptQuiz(cat, nombre, vues, niveauJoueur, null);
    }

    // Prompt quiz
    private String promptQuiz(Question.QuestionCategory cat, int nombre,
                              List<String> vues, Integer niveauJoueur, String topic) {
        String theme = (topic != null && !topic.isBlank()) ? topic.trim()
                : switch (cat) {
            case PROGRAMMATION -> "programmation (Java, algorithmique, structures de données)";
            case CULTURE -> "culture générale et histoire";
            case PAYS_DRAPEAUX -> "géographie, pays et drapeaux";
            case SCIENCES -> "sciences (physique, biologie, espace, santé)";
        };
        // Difficulté adaptée
        String niveau = niveauJoueur == null ? "" : switch (niveauJoueur) {
            case 1, 2 -> "- niveau débutant : questions simples et grand public\n";
            case 3, 4 -> "- niveau intermédiaire : difficulté moyenne\n";
            default -> "- niveau avancé : questions difficiles mais équitables\n";
        };
        if (cat == Question.QuestionCategory.PAYS_DRAPEAUX) {
            return promptDrapeaux(nombre, vues, niveau, theme);
        }
        return promptQCM(nombre, theme, vues, "questions QCM de quiz", niveau);
    }

    // Prompt drapeaux
    private String promptDrapeaux(int nombre, List<String> vues, String niveau, String theme) {
        String interdit = vues.isEmpty() ? "" :
                "\nNE REPROPOSE PAS ces éléments déjà vus : " + String.join(" | ", vues);
        return """
                Tu es le générateur de contenu du jeu vidéo éducatif Mystery City.
                Génère %d questions QCM de quiz en français sur le thème : %s.%s
                RÈGLES STRICTES :
                - TOUTES les questions : "À quel pays appartient ce drapeau ?"
                  (ou formulation proche) avec le champ "image" = URL du drapeau
                  au format https://flagcdn.com/w320/{code_iso2}.png
                  (ex. fr.png, jp.png, br.png)
                - 4 options = noms de pays plausibles, une seule correcte
                - "correct" = index de la bonne option (0 à 3), réparti aléatoirement
                - options courtes (noms de pays), énoncé max 25 mots
                - pour chaque question, mets OBLIGATOIREMENT "image"
                %sRéponds UNIQUEMENT avec un tableau JSON, sans texte autour :
                [{"question":"...","options":["...","...","...","..."],"correct":0,"image":"https://flagcdn.com/w320/fr.png"}]
                """.formatted(nombre, theme, interdit, niveau);
    }

    // Prompt énigmes
    private String promptEnigmes(int nombre, List<String> vues) {
        return promptQCM(nombre,
                "devinettes et énigmes logiques (suite logique, mathématiques "
                        + "simples, observation, culture générale)",
                vues, "devinettes énigmes",
                "- Les énigmes doivent être des devinettes malines ou des\n"
                        + "  suites/logiques, jamais des questions sèches de cours\n");
    }

    // Prompt QCM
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

    // Prompt de vérification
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

    private static final String[][] PAYS = {
        {"France", "fr", "Paris", "Europe"}, {"Allemagne", "de", "Berlin", "Europe"},
        {"Espagne", "es", "Madrid", "Europe"}, {"Italie", "it", "Rome", "Europe"},
        {"Portugal", "pt", "Lisbonne", "Europe"}, {"Royaume-Uni", "gb", "Londres", "Europe"},
        {"Irlande", "ie", "Dublin", "Europe"}, {"Pays-Bas", "nl", "Amsterdam", "Europe"},
        {"Belgique", "be", "Bruxelles", "Europe"}, {"Suisse", "ch", "Berne", "Europe"},
        {"Autriche", "at", "Vienne", "Europe"}, {"Suède", "se", "Stockholm", "Europe"},
        {"Norvège", "no", "Oslo", "Europe"}, {"Danemark", "dk", "Copenhague", "Europe"},
        {"Finlande", "fi", "Helsinki", "Europe"}, {"Pologne", "pl", "Varsovie", "Europe"},
        {"Tchéquie", "cz", "Prague", "Europe"}, {"Hongrie", "hu", "Budapest", "Europe"},
        {"Grèce", "gr", "Athènes", "Europe"}, {"Turquie", "tr", "Ankara", "Asie"},
        {"Maroc", "ma", "Rabat", "Afrique"}, {"Algérie", "dz", "Alger", "Afrique"},
        {"Tunisie", "tn", "Tunis", "Afrique"}, {"Égypte", "eg", "Le Caire", "Afrique"},
        {"Nigeria", "ng", "Abuja", "Afrique"}, {"Afrique du Sud", "za", "Pretoria", "Afrique"},
        {"Kenya", "ke", "Nairobi", "Afrique"}, {"Éthiopie", "et", "Addis-Abeba", "Afrique"},
        {"Sénégal", "sn", "Dakar", "Afrique"}, {"Côte d'Ivoire", "ci", "Yamoussoukro", "Afrique"},
        {"Ghana", "gh", "Accra", "Afrique"}, {"Brésil", "br", "Brasilia", "Amérique"},
        {"Argentine", "ar", "Buenos Aires", "Amérique"}, {"Mexique", "mx", "Mexico", "Amérique"},
        {"Canada", "ca", "Ottawa", "Amérique"}, {"États-Unis", "us", "Washington", "Amérique"},
        {"Japon", "jp", "Tokyo", "Asie"}, {"Chine", "cn", "Pékin", "Asie"},
        {"Inde", "in", "New Delhi", "Asie"}, {"Corée du Sud", "kr", "Séoul", "Asie"},
        {"Thaïlande", "th", "Bangkok", "Asie"}, {"Indonésie", "id", "Djakarta", "Asie"},
        {"Australie", "au", "Canberra", "Océanie"}, {"Nouvelle-Zélande", "nz", "Wellington", "Océanie"},
    };

    private static final String[] CONTINENTS = {
        "Europe", "Afrique", "Asie", "Amérique", "Océanie",
    };

    private static final String[] CONSIGNES_DRAPEAU = {
        "À quel pays appartient ce drapeau ?",
        "Identifiez ce drapeau",
        "Ce drapeau représente quel pays ?",
        "Quel est ce pays, d'après son drapeau ?",
    };

    private static final String[] CONSIGNES_CAPITALE = {
        "Quelle est la capitale de ce pays ?",
        "Donnez la capitale du pays suivant",
        "La capitale de ce pays est…",
        "Où se trouve la capitale de ce pays ?",
    };

    private static final String[] CONSIGNES_PAYS = {
        "Sur quel continent se situe ce pays ?",
        "Ce pays se trouve sur quel continent ?",
        "Dans quelle partie du monde est ce pays ?",
        "Ce pays appartient à quel continent ?",
    };

    // Génère quiz drapeaux
    public List<Question> genererQuizDrapeaux(int nombre) {
        List<String[]> tirage = new ArrayList<>(List.of());
        Collections.shuffle(tirage);
        List<Question> result = new ArrayList<>();
        for (int i = 0; i < Math.min(nombre, tirage.size()); i++) {
            String[] p = tirage.get(i);
            List<String> options = optionsQCM(p[0], 0);
            Question q = nouvelleQuestionGeo(
                    CONSIGNES_DRAPEAU[i % CONSIGNES_DRAPEAU.length],
                    options, p[0]);
            q.setImageUrl("https://flagcdn.com/w320/" + p[1] + ".png");
            result.add(q);
        }
        return result;
    }

    // Génère quiz capitales
    public List<Question> genererQuizCapitales(int nombre) {
        List<String[]> tirage = new ArrayList<>(List.of());
        Collections.shuffle(tirage);
        List<Question> result = new ArrayList<>();
        for (int i = 0; i < Math.min(nombre, tirage.size()); i++) {
            String[] p = tirage.get(i);
            List<String> options = optionsQCM(p[2], 2);
            Question q = nouvelleQuestionGeo(
                    CONSIGNES_CAPITALE[i % CONSIGNES_CAPITALE.length],
                    options, p[2]);
            q.setImageUrl("https://flagcdn.com/w320/" + p[1] + ".png");
            result.add(q);
        }
        return result;
    }

    // Génère quiz pays
    public List<Question> genererQuizPays(int nombre) {
        List<String[]> tirage = new ArrayList<>(List.of());
        Collections.shuffle(tirage);
        List<Question> result = new ArrayList<>();
        for (int i = 0; i < Math.min(nombre, tirage.size()); i++) {
            String[] p = tirage.get(i);
            // Options continents
            List<String> options = new ArrayList<>();
            options.add(p[3]);
            List<String> autres = new ArrayList<>(List.of(CONTINENTS));
            autres.remove(p[3]);
            Collections.shuffle(autres);
            options.addAll(autres.subList(0, 3));
            Collections.shuffle(options);

            Question q = new Question();
            q.setQuestionText(
                    CONSIGNES_PAYS[i % CONSIGNES_PAYS.length]
                            + " (" + p[0] + ")");
            q.setCategory(Question.QuestionCategory.PAYS_DRAPEAUX);
            q.setDifficulty(Question.Difficulty.MEDIUM);
            q.setPoints(10);
            q.setImageUrl("https://flagcdn.com/w320/" + p[1] + ".png");
            q.setOptionA(options.get(0));
            q.setOptionB(options.get(1));
            q.setOptionC(options.get(2));
            q.setOptionD(options.get(3));
            int pos = options.indexOf(p[3]);
            q.setCorrectAnswer("ABCD".substring(pos, pos + 1));
            q.setActive(true);
            q.setId(ID_SYNTETIQUE.getAndDecrement());
            result.add(q);
        }
        return result;
    }

    // Génère options QCM
    private List<String> optionsQCM(String bonne, int colonne) {
        Set<String> pris = new HashSet<>();
        pris.add(bonne);
        List<String> options = new ArrayList<>();
        options.add(bonne);
        while (options.size() < 4) {
            String candidat = PAYS[
                    ThreadLocalRandom.current().nextInt(PAYS.length)][colonne];
            if (pris.add(candidat)) options.add(candidat);
        }
        Collections.shuffle(options);
        return options;
    }

    // Crée question géo
    private Question nouvelleQuestionGeo(String texte, List<String> options, String bonne) {
        Question q = new Question();
        q.setQuestionText(texte);
        q.setCategory(Question.QuestionCategory.PAYS_DRAPEAUX);
        q.setDifficulty(Question.Difficulty.MEDIUM);
        q.setPoints(10);
        q.setOptionA(options.get(0));
        q.setOptionB(options.get(1));
        q.setOptionC(options.get(2));
        q.setOptionD(options.get(3));
        int pos = options.indexOf(bonne);
        q.setCorrectAnswer("ABCD".substring(pos, pos + 1));
        q.setActive(true);
        q.setId(ID_SYNTETIQUE.getAndDecrement());
        return q;
    }

    // Parse la question JSON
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
            // Mélange les options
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
            // Suit l'index correct
            int nouvellePosition = ordre.indexOf(correct);
            q.setCorrectAnswer("ABCD".substring(nouvellePosition, nouvellePosition + 1));
            // Image optionnelle
            if (brut.containsKey("image")) {
                String img = brut.getString("image", "").trim();
                if (img.startsWith("https://") && img.length() <= 480) {
                    q.setImageUrl(img);
                }
            }
            q.setActive(true);
            return q;
        } catch (Exception e) {
            return null;
        }
    }
}

