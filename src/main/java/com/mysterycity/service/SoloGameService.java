package com.mysterycity.service;

import com.mysterycity.dao.*;
import com.mysterycity.dto.QuizSubmission;
import com.mysterycity.entity.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Service CDI pour la gestion des jeux (solo et collectifs).
 * Contient la logique métier pour les quiz, Le Traître et l'Escape Room.
 */
@ApplicationScoped
public class SoloGameService {

    /** Énigmes servies par tentative (réserve ≥15 en base, tirage aléatoire). */
    private static final int NB_ENIGMES_PAR_TENTATIVE = 5;

    @Inject
    private ChallengeDAO challengeDAO;

    @Inject
    private QuestionDAO questionDAO;

    @Inject
    private AttemptDAO attemptDAO;

    @Inject
    private ProgressionDAO progressionDAO;

    @Inject
    private ProgressionService progressionService;

    @Inject
    private UserService userService;

    @Inject
    private NotificationService notificationService;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    @Inject
    private CacheQuestionsIA cacheQuestionsIA;

    @Inject
    private LeaderboardDAO leaderboardDAO;

    @Inject
    private ParametreJeuDAO parametreJeuDAO;

    // ===== Gestion des jeux solo (Quiz, Memory, Enigmes) =====

    /**
     * Retourne tous les défis actifs pour un lieu et un niveau.
     * @param location Le lieu
     * @param level Le niveau
     * @return Liste des défis disponibles
     */
    public List<Challenge> getChallengesByLocationAndLevel(Progression.Location location, Integer level) {
        return challengeDAO.findByLocationAndLevel(location, level)
                .stream()
                .filter(Challenge::getActive)
                .toList();
    }

    /**
     * Démarre une nouvelle tentative de jeu pour un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @param challengeId L'ID du défi
     * @return La tentative créée
     */
    @Transactional
    public Attempt startAttempt(Long userId, Long challengeId) {
        Optional<User> user = userService.getUserById(userId);
        Optional<Challenge> challenge = challengeDAO.findById(challengeId);

        if (user.isEmpty() || challenge.isEmpty()) {
            throw new IllegalArgumentException("Utilisateur ou défi introuvable");
        }
        // M4 : le défi doit être actif et débloqué pour le joueur
        if (!Boolean.TRUE.equals(challenge.get().getActive())) {
            throw new IllegalStateException("Ce défi n'est pas actif");
        }
        if (!progressionService.canStart(challengeId, user.get())) {
            throw new IllegalStateException("Ce défi n'est pas débloqué");
        }

        Attempt attempt = new Attempt(user.get(), challenge.get());
        // Énigmes : le total = taille du tirage (IA en cache ou BDD), pas toute la réserve
        attempt.setTotalQuestions(
                challenge.get().getType() == Challenge.ChallengeType.ENIGME
                        ? tailleTirageEnigmes(userId, challengeId)
                        : questionDAO.findByChallenge(challengeId).size());
        return attemptDAO.create(attempt);
    }

    /**
     * Tire les énigmes du joueur : devinettes générées par IA si la clé est
     * configurée (jamais stockées en BDD, cachées sous cleEnigme), sinon
     * tirage BDD aléatoire de 5 jamais répondues (replay si tout a été vu).
     * @return les questions de la tentative, sans correctAnswer côté client
     */
    public List<Question> tirerEnigmes(Long userId, Long challengeId) {
        String cle = CacheQuestionsIA.cleEnigme(userId, challengeId);
        if (generateurIA.disponible()) {
            // Jeu Énigmes = jeu visuel « devine le drapeau » : les options sont
            // des IMAGES (flagcdn), pas du texte QCM. Fallback : devinettes
            // texte classiques si l'IA ne fournit pas assez de drapeaux.
            List<Question> drapeaux = generateurIA.genererDrapeauxVisuels(
                    NB_ENIGMES_PAR_TENTATIVE * 2,
                    questionDAO.findQuestionTextsAlreadySeenInChallenge(userId, challengeId));
            if (drapeaux.size() >= NB_ENIGMES_PAR_TENTATIVE) {
                List<Question> tirage = drapeaux.stream()
                        .limit(NB_ENIGMES_PAR_TENTATIVE).toList();
                cacheQuestionsIA.put(cle, tirage);
                return tirage;
            }
            List<Question> ia = generateurIA.genererEnigmes(NB_ENIGMES_PAR_TENTATIVE * 2,
                    questionDAO.findQuestionTextsAlreadySeenInChallenge(userId, challengeId));
            if (ia.size() >= NB_ENIGMES_PAR_TENTATIVE) {
                List<Question> tirage = ia.stream()
                        .limit(NB_ENIGMES_PAR_TENTATIVE).toList();
                cacheQuestionsIA.put(cle, tirage);
                return tirage;
            }
        }
        cacheQuestionsIA.remove(cle); // pas de tirage IA → purge du cache périmé
        List<Long> vues = questionDAO.findQuestionIdsAlreadySeenInChallenge(userId, challengeId);
        List<Question> tirage = questionDAO.findShuffledByChallengeExcluding(challengeId, vues)
                .stream().limit(NB_ENIGMES_PAR_TENTATIVE).toList();
        if (tirage.isEmpty()) {
            tirage = questionDAO.findByChallenge(challengeId).stream()
                    .filter(q -> Boolean.TRUE.equals(q.getActive()))
                    .sorted(Comparator.comparingLong(Question::getId))
                    .limit(NB_ENIGMES_PAR_TENTATIVE).toList();
        }
        return tirage;
    }

    /** Taille du tirage énigme : cache IA si présent, sinon tirage BDD. */
    private int tailleTirageEnigmes(Long userId, Long challengeId) {
        List<Question> cache = cacheQuestionsIA.get(
                CacheQuestionsIA.cleEnigme(userId, challengeId));
        return cache != null ? cache.size() : tirerEnigmes(userId, challengeId).size();
    }

    /**
     * Enregistre une réponse à une question.
     * La réponse correcte est lue en base — jamais fournie par le client.
     * @param attemptId L'ID de la tentative
     * @param questionId L'ID de la question
     * @param userAnswer La réponse de l'utilisateur
     * @return La réponse enregistrée
     */
    @Transactional
    public AttemptAnswer submitAnswer(Long attemptId, Long questionId, String userAnswer) {
        Optional<Attempt> attempt = attemptDAO.findById(attemptId);
        Optional<Question> question = questionDAO.findById(questionId);

        if (attempt.isEmpty() || question.isEmpty()) {
            // Id synthétique IA introuvable en BDD → cache perdu (restart/TTL)
            if (CacheQuestionsIA.estQuestionIA(questionId)) {
                throw new IllegalStateException("Session de questions expirée, relancez la partie");
            }
            throw new IllegalArgumentException("Tentative ou question introuvable");
        }
        if (Boolean.TRUE.equals(attempt.get().getCompleted())) {
            throw new IllegalStateException("Tentative déjà terminée");
        }
        return enregistrerReponse(attempt.get(), question.get(), userAnswer);
    }

    /** Enregistre la réponse notée (normalisée) et met à jour les compteurs. */
    private AttemptAnswer enregistrerReponse(Attempt attempt, Question question, String userAnswer) {
        // M3 : la question doit appartenir au challenge de la tentative
        if (question.getChallenge() == null
                || !question.getChallenge().getId().equals(attempt.getChallenge().getId())) {
            throw new IllegalStateException("Cette question n'appartient pas à ce défi");
        }
        // M3 : pas de double réponse à la même question
        boolean dejaRepondu = attempt.getAnswers().stream()
                .anyMatch(a -> a.getQuestion() != null && a.getQuestion().getId().equals(question.getId()));
        if (dejaRepondu) {
            throw new IllegalStateException("Question déjà répondue");
        }

        AttemptAnswer answer = new AttemptAnswer(
                attempt, question, userAnswer, question.getCorrectAnswer());
        boolean correct = checkAnswerNormalized(userAnswer, question.getCorrectAnswer());
        answer.setIsCorrect(correct);
        answer.setPointsEarned(correct ? question.getPoints() : 0);
        attempt.getAnswers().add(answer);

        if (correct) {
            attempt.addCorrectAnswer();
            attempt.updateScore(question.getPoints());
        }

        attemptDAO.update(attempt);
        return answer;
    }

    /**
     * Démarre un quiz par catégorie pour un utilisateur (BK-06).
     * Crée la tentative et fixe le nombre total de questions.
     * @param userId L'ID de l'utilisateur
     * @param challengeId L'ID du défi quiz
     * @param totalQuestions Nombre de questions réellement posées
     * @return La tentative créée
     */
    @Transactional
    public Attempt startCategoryQuiz(Long userId, Long challengeId, int totalQuestions) {
        Attempt attempt = startAttempt(userId, challengeId);
        attempt.setTotalQuestions(totalQuestions);
        return attemptDAO.update(attempt);
    }

    /**
     * Tire les questions d'un quiz : réserve BDD en excluant les questions
     * déjà répondues (replay si la réserve est épuisée).
     */
    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre) {
        return tirerQuestionsQuiz(userId, cat, nombre, false);
    }

    /**
     * Même tirage, avec génération IA en option — quiz et Arène l'activent
     * (les énigmes et le Memory ont leurs propres générateurs IA).
     * @param avecIA true → questions générées par IA si la clé est configurée
     *               (jamais stockées en BDD, id synthétique négatif)
     */
    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre,
                                             boolean avecIA) {
        return tirerQuestionsQuiz(userId, cat, nombre, avecIA, null, null);
    }

    /**
     * Tirage complet : défi cible (fallback BDD) + thème libre optionnel
     * (injecté dans le prompt IA quand {@code topic} est fourni).
     */
    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre,
                                             boolean avecIA, Long challengeId, String topic) {
        // Spécialités géographie déterministes : Drapeaux (image→pays),
        // Capitales (image→capitale) et Pays (image+pays→continent) —
        // données factuelles, pas d'appel IA, et chaque spécialité a des
        // questions DISTINCTES au lieu de se chevaucher.
        if (topic != null) {
            String t = topic.toLowerCase();
            List<Question> geo;
            if (t.contains("drapeau")) {
                geo = generateurIA.genererQuizDrapeaux(nombre);
            } else if (t.contains("capitale")) {
                geo = generateurIA.genererQuizCapitales(nombre);
            } else if (t.contains("pays")) {
                geo = generateurIA.genererQuizPays(nombre);
            } else {
                geo = List.of();
            }
            if (!geo.isEmpty()) return geo;
        }
        if (avecIA && generateurIA.disponible()) {
            // Niveau du joueur → difficulté adaptée ; demande double pour
            // absorber les rejets de la vérification
            Integer niveau = userService.getUserById(userId)
                    .map(User::getLevel).orElse(null);
            List<Question> ia = generateurIA.generer(cat, nombre * 2,
                    questionDAO.findQuestionTextsAlreadySeen(userId, cat), niveau, topic);
            // On accepte un résultat partiel (≥3) : l'IA peut en générer
            // moins que demandé après dédoublonnage — mieux vaut un quiz
            // court qu'un 404 « aucune question ».
            if (ia.size() >= Math.min(nombre, 3)) {
                return ia.stream().limit(nombre).toList();
            }
        }
        List<Long> vues = questionDAO.findQuestionIdsAlreadySeen(userId, cat);
        List<Question> questions = questionDAO.findRandomByCategoryExcluding(cat, userId, vues, challengeId);
        if (questions.isEmpty()) {
            questions = questionDAO.findByCategoryAndActive(cat, challengeId).stream()
                    .sorted(Comparator.comparingLong(Question::getId))
                    .limit(nombre).toList();
        }
        return questions;
    }

    /**
     * Soumet toutes les réponses d'un quiz puis termine la tentative.
     * Vérifie que la tentative appartient à l'utilisateur.
     * @param userId L'ID de l'utilisateur connecté
     * @param attemptId L'ID de la tentative
     * @param answers Liste des réponses (questionId + answer)
     * @return La tentative terminée
     */
    @Transactional
    public Attempt submitQuizAnswers(Long userId, Long attemptId, List<QuizSubmission.Answer> answers) {
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new IllegalArgumentException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new IllegalStateException("Tentative d'un autre utilisateur");
        }
        if (Boolean.TRUE.equals(attempt.getCompleted())) {
            throw new IllegalStateException("Tentative déjà terminée");
        }

        // Questions IA : notées via le cache mémoire, persistées seulement si répondues.
        // IMPORTANT : on persiste une COPIE — muter l'entité cachée (setId(null))
        // corromprait le cache en cas d'échec SQL (rollback) et les soumissions
        // suivantes renverraient « Question inconnue ».
        List<Question> ia = cacheQuestionsIA.get(String.valueOf(attemptId));
        if (ia != null) {
            for (QuizSubmission.Answer a : answers) {
                Question q = ia.stream()
                        .filter(x -> x.getId() != null && x.getId().equals(a.getQuestionId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Question inconnue"));
                Question copie = copieQuestionIA(q, attempt.getChallenge());
                Question persistee = questionDAO.create(copie);
                enregistrerReponse(attempt, persistee, a.getAnswer());
            }
            cacheQuestionsIA.remove(String.valueOf(attemptId));
            return completeAttempt(attemptId);
        }

        for (QuizSubmission.Answer a : answers) {
            submitAnswer(attemptId, a.getQuestionId(), a.getAnswer());
        }
        return completeAttempt(attemptId);
    }

    /**
     * Enregistre le résultat d'une partie de Memory (BK-08/BK-10).
     * Le client joue localement ; le serveur valide et accorde l'XP une seule fois.
     */
    @Transactional
    public Attempt submitMemoryResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        return submitScoreResult(userId, challengeId, score, timeTakenSeconds);
    }

    /**
     * Enregistre le résultat d'une partie d'Arène (score boucliers/cristaux/
     * pièges validé par ArenaService côté resource). Même règle que Memory :
     * le client joue localement, le serveur valide et accorde l'XP une fois.
     */
    @Transactional
    public Attempt submitArenaResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        return submitScoreResult(userId, challengeId, score, timeTakenSeconds);
    }

    /** Enregistre une tentative notée par le serveur pour un jeu côté client. */
    @Transactional
    public Attempt submitScoreResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        Optional<User> user = userService.getUserById(userId);
        Optional<Challenge> challenge = challengeDAO.findById(challengeId);
        if (user.isEmpty() || challenge.isEmpty()) {
            throw new IllegalArgumentException("Utilisateur ou défi introuvable");
        }
        Attempt attempt = new Attempt(user.get(), challenge.get());
        attempt.setTotalQuestions(1);
        attempt.setCorrectAnswers(1);
        attempt.setScore(score);
        attempt.setTimeTaken(timeTakenSeconds);
        Attempt saved = attemptDAO.create(attempt);
        return completeAttempt(saved.getId());
    }

    /**
     * Soumet la réponse à une énigme avec normalisation (BK-07).
     * La correction est faite côté serveur ; jamais de correctAnswer fourni par le client.
     * @return true si la réponse est correcte
     */
    @Transactional
    public boolean submitEnigmeAnswer(Long userId, Long attemptId, Long questionId, String userAnswer) {
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new IllegalArgumentException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new IllegalStateException("Tentative d'un autre utilisateur");
        }
        if (Boolean.TRUE.equals(attempt.getCompleted())) {
            throw new IllegalStateException("Tentative déjà terminée");
        }

        // Question IA (id synthétique négatif) : résolue via le cache mémoire
        Question question;
        if (CacheQuestionsIA.estQuestionIA(questionId)) {
            question = questionIAEnigme(userId, attempt, questionId);
        } else {
            question = questionDAO.findById(questionId)
                    .orElseThrow(() -> new IllegalArgumentException("Question introuvable"));
        }

        boolean correct = checkAnswerNormalized(userAnswer, question.getCorrectAnswer());
        AttemptAnswer aa = new AttemptAnswer(attempt, question, userAnswer, question.getCorrectAnswer());
        aa.setIsCorrect(correct);
        aa.setPointsEarned(correct ? question.getPoints() : 0);
        attempt.getAnswers().add(aa);
        if (correct) {
            attempt.addCorrectAnswer();
            attempt.updateScore(question.getPoints());
        }
        attemptDAO.update(attempt);
        return correct;
    }

    /**
     * Retrouve une énigme IA dans le cache et la persiste (historique).
     * Seules les énigmes réellement répondues entrent en BDD.
     */
    private Question questionIAEnigme(Long userId, Attempt attempt, Long questionId) {
        List<Question> cache = cacheQuestionsIA.get(
                CacheQuestionsIA.cleEnigme(userId, attempt.getChallenge().getId()));
        Question ia = cache == null ? null : cache.stream()
                .filter(q -> q.getId() != null && q.getId().equals(questionId))
                .findFirst().orElse(null);
        if (ia == null) {
            // 409 : la session IA a expiré (redémarrage ou TTL) → le client
            // doit relancer une partie, pas corriger sa requête
            throw new IllegalStateException("Session de questions expirée, relancez la partie");
        }
        return questionDAO.create(copieQuestionIA(ia, attempt.getChallenge()));
    }

    /**
     * Copie une question IA en nouvelle entité persistable (id null,
     * active=false) SANS muter l'objet en cache — sinon un rollback
     * corromprait le cache et les soumissions suivantes planteraient.
     */
    private Question copieQuestionIA(Question src, Challenge challenge) {
        Question copie = new Question();
        copie.setChallenge(challenge);
        copie.setQuestionText(src.getQuestionText());
        copie.setCategory(src.getCategory());
        copie.setDifficulty(src.getDifficulty());
        copie.setPoints(src.getPoints() != null ? src.getPoints() : 10);
        copie.setSortOrder(src.getSortOrder() != null ? src.getSortOrder() : 0);
        copie.setOptionA(src.getOptionA());
        copie.setOptionB(src.getOptionB());
        copie.setOptionC(src.getOptionC());
        copie.setOptionD(src.getOptionD());
        copie.setCorrectAnswer(src.getCorrectAnswer());
        copie.setImageUrl(src.getImageUrl());
        copie.setOptionImages(src.getOptionImages());
        copie.setActive(false); // M6 : questions IA non curées → actives=false
        return copie;
    }

    /**
     * Termine une tentative et attribue l'XP.
     * BK-10: XP une seule fois par jeu réussi (première réussite seulement)
     * @param attemptId L'ID de la tentative
     * @return La tentative terminée
     */
    @Transactional
    public Attempt completeAttempt(Long attemptId) {
        Optional<Attempt> attempt = attemptDAO.findById(attemptId);
        if (attempt.isEmpty()) {
            throw new IllegalArgumentException("Tentative introuvable");
        }

        Attempt att = attempt.get();
        // M5 : idempotent — si déjà terminé, retourner l'état sans refaire le travail
        if (Boolean.TRUE.equals(att.getCompleted())) {
            return att;
        }

        att.complete(seuilPour(att));

        // BK-10: Vérifier si c'est la première réussite pour ce jeu
        // (on exclut la tentative en cours : elle est déjà persistée avec
        // son score et se compterait elle-même comme réussite antérieure)
        boolean isFirstSuccess = isFirstSuccess(
                att.getUser().getId(), att.getChallenge().getId(), att.getId());
        
        // Calculer l'XP gagné (seulement si première réussite)
        int xpEarned = 0;
        if (att.getPassed() && isFirstSuccess) {
            xpEarned = att.getChallenge().getXpReward(); // XP configuré dans le Challenge
            // Si pas d'XP configuré, utiliser 50 XP par défaut
            if (xpEarned == 0) xpEarned = 50;
        }
        att.setXpEarned(xpEarned);

        // Ajouter l'XP à l'utilisateur seulement si succès
        if (xpEarned > 0) {
            userService.addXp(att.getUser().getId(), xpEarned);
            // Notification XP désactivée (plus de spam).
        }

        att.getUser().recordAttempt(att.getPassed());

        // Mettre à jour le nombre de défis complétés
        if (att.getPassed()) {
            att.getUser().setCompletedChallenges(att.getUser().getCompletedChallenges() + 1);
        }

        Attempt resultat = attemptDAO.update(att);

        // Succès : mettre à jour la progression du lieu et notifier
        if (att.getPassed()) {
            mettreAJourProgression(att);
            verifierClassement(att.getUser());
            // Progression "par défi" (canStart/unlockNext) : sans cela les
            // étapes suivantes restaient verrouillées après le 1er défi.
            progressionService.markChallengePassed(
                    att.getUser().getId(), att.getChallenge().getId(), att.getScore());
            // Notifications défi/niveau/déblocage désactivées (plus de spam).
        }

        return resultat;
    }

    /**
     * Met à jour la progression du lieu après un défi réussi :
     * compteur de défis, XP du lieu, et déblocage du lieu suivant
     * (Bibliothèque → Forêt → Laboratoire → Arène).
     */
    private void mettreAJourProgression(Attempt att) {
        Progression.Location lieu = att.getChallenge().getLocation();
        if (lieu == null) return;

        Progression progression = progressionDAO
                .findByUserAndLocation(att.getUser().getId(), lieu)
                .orElseGet(() -> new Progression(att.getUser(), lieu));

        // Total des défis actifs du lieu (pour isComplete)
        if (progression.getTotalChallenges() == null || progression.getTotalChallenges() == 0) {
            progression.setTotalChallenges(
                    (int) challengeDAO.findByLocation(lieu).stream()
                            .filter(c -> Boolean.TRUE.equals(c.getActive())).count());
        }

        progression.completeChallenge();
        progression.addLocationXp(att.getXpEarned() > 0 ? att.getXpEarned() : att.getScore());
        progressionDAO.saveOrUpdate(progression);

        // Débloquer le lieu suivant si le lieu courant est terminé
        if (progression.isComplete()) {
            Progression.Location suivant = lieuSuivant(lieu);
            if (suivant != null) {
                Progression progSuivante = progressionDAO
                        .findByUserAndLocation(att.getUser().getId(), suivant)
                        .orElseGet(() -> new Progression(att.getUser(), suivant));
                if (!Boolean.TRUE.equals(progSuivante.getUnlocked())) {
                    progSuivante.unlock();
                    progressionDAO.saveOrUpdate(progSuivante);
                    // Notification déblocage désactivée (plus de spam).
                }
            }
        }
    }

    /**
     * Notification automatique de classement : si le rang du joueur
     * s'améliore après un défi réussi, on le prévient — et s'il atteint
     * la première place, on le félicite. Le dernier rang notifié est
     * mémorisé par joueur (paramètre de jeu "notif_rang_<id>") pour ne
     * pas spammer à chaque partie.
     */
    private void verifierClassement(User user) {
        try {
            int rang = leaderboardDAO.findRank(user.getId());
            if (rang < 0) return;
            String cle = "notif_rang_" + user.getId();
            long precedent = parametreJeuDAO.getLong(cle, -1);
            parametreJeuDAO.definir(cle, rang);

            boolean premier = rang == 1 && precedent != 1;
            boolean progres = precedent > 0 && rang < precedent && rang <= 10;
            // Baisse de rang : notifiée seulement si le joueur était dans
            // le top 20 — évite de spammer les joueurs de fin de tableau.
            boolean baisse = precedent > 0 && rang > precedent && precedent <= 20;
            if (premier) {
                notificationService.notifySystem(user,
                        "🏆 Félicitations !",
                        "Vous êtes premier au classement avec " + user.getTotalXp()
                                + " XP. Continue comme ça !",
                        "/leaderboard");
            } else if (progres) {
                notificationService.notifySystem(user,
                        "📈 Classement en hausse",
                        "Vous êtes passé de la position " + precedent
                                + " à la position " + rang + " au classement.",
                        "/leaderboard");
            } else if (baisse) {
                notificationService.notifySystem(user,
                        "Classement en baisse",
                        "Vous êtes passé de la position " + precedent
                                + " à la position " + rang + " au classement. "
                                + "Rejouez pour remonter !",
                        "/leaderboard");
            }
        } catch (Exception e) {
            // Le classement ne doit jamais faire échouer une partie.
        }
    }

    /** Ordre de parcours des lieux : Bibliothèque → Forêt → Laboratoire → Arène. */
    private Progression.Location lieuSuivant(Progression.Location lieu) {
        return switch (lieu) {
            case BIBLIOTHEQUE -> Progression.Location.FORET;
            case FORET -> Progression.Location.LABORATOIRE;
            case LABORATOIRE -> Progression.Location.ARENE;
            case ARENE -> null;
        };
    }

    /**
     * BK-10: Vérifie si c'est la première réussite d'un utilisateur pour un défi.
     * @param userId L'ID de l'utilisateur
     * @param challengeId L'ID du défi
     * @param currentAttemptId La tentative en cours (exclue du calcul)
     * @return true si aucune tentative réussie antérieure n'existe pour ce défi
     */
    private boolean isFirstSuccess(Long userId, Long challengeId, Long currentAttemptId) {
        List<Attempt> previousAttempts = attemptDAO.findByUserAndChallenge(userId, challengeId);
        return previousAttempts.stream()
                .noneMatch(a -> !a.getId().equals(currentAttemptId)
                        && Boolean.TRUE.equals(a.getCompleted())
                        && a.getScore() >= seuilPour(a));
    }

    /**
     * Seuil de réussite d'une tentative.
     * Quiz : 60 % du score maximal réel — le nombre de questions varie
     * selon la génération IA (5, 8, 10…), le seuil n'est donc pas statique.
     * Autres jeux : valeur configurée du défi (défaut 60).
     */
    private int seuilPour(Attempt att) {
        Challenge ch = att.getChallenge();
        // Score requis configuré par l'admin (challenge.passingScore)
        // prime sur le calcul automatique — pour TOUS les types de jeu.
        if (ch != null && ch.getPassingScore() != null && ch.getPassingScore() > 0) {
            return ch.getPassingScore();
        }
        if (ch != null && ch.getType() == Challenge.ChallengeType.QUIZ) {
            Integer total = att.getTotalQuestions();
            if (total != null && total > 0) {
                // 10 points par question (valeur standard des questions)
                return (int) Math.ceil(total * 10 * 0.60);
            }
        }
        return 60;
    }

    /**
     * Normalise une réponse (enlève les espaces, casse, conversion numérique).
     * Pour les énigmes logiques - normalise espaces, casse, et nombres décimaux.
     * @param answer La réponse à normaliser
     * @return La réponse normalisée
     */
    public String normalizeAnswer(String answer) {
        if (answer == null) return "";
        
        // Supprimer les espaces au début et à la fin
        String normalized = answer.trim();
        
        // Supprimer les accents : « Égypte » = « egypte » = « EGYPTE »
        normalized = java.text.Normalizer.normalize(normalized, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        
        // Conversion en minuscules pour la comparaison
        normalized = normalized.toLowerCase();
        
        // Tenter de convertir en nombre si possible (ex: "32.0" -> "32")
        try {
            double num = Double.parseDouble(normalized);
            if (num == (int) num) {
                normalized = String.valueOf((int) num);
            }
        } catch (NumberFormatException e) {
            // Ce n'est pas un nombre, garder la chaîne
        }
        
        return normalized;
    }

    /**
     * Vérifie si une réponse est correcte avec normalisation.
     * @param userAnswer Réponse de l'utilisateur
     * @param correctAnswer Réponse correcte
     * @return true si les réponses correspondent après normalisation
     */
    public boolean checkAnswerNormalized(String userAnswer, String correctAnswer) {
        return normalizeAnswer(userAnswer).equals(normalizeAnswer(correctAnswer));
    }
}
