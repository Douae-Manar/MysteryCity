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
     * Temps par question adapté à la vitesse réelle du joueur (Arène) :
     * moyenne des 10 dernières tentatives chronométrées → facteur 0.8 si le
     * joueur est rapide, 1.25 s'il est lent, 1.0 sinon. Borné [8, 30] s.
     * Sans historique → temps de base inchangé.
     */
    public int tempsParQuestionAdapte(Long userId, int tempsBase) {
        if (tempsBase <= 0) return tempsBase;
        List<Attempt> recentes = attemptDAO.findRecentByUser(userId, 10).stream()
                .filter(a -> Boolean.TRUE.equals(a.getCompleted())
                        && a.getTimeTaken() != null && a.getTimeTaken() > 0
                        && a.getTotalQuestions() != null && a.getTotalQuestions() > 0)
                .limit(10).toList();
        if (recentes.isEmpty()) return tempsBase;
        double totalSecondes = 0;
        int totalQuestions = 0;
        for (Attempt a : recentes) {
            totalSecondes += a.getTimeTaken();
            totalQuestions += a.getTotalQuestions();
        }
        if (totalQuestions == 0) return tempsBase;
        double moyenne = totalSecondes / totalQuestions;
        double facteur = moyenne < tempsBase * 0.6 ? 0.8
                : moyenne > tempsBase * 1.5 ? 1.25 : 1.0;
        return (int) Math.round(Math.max(8, Math.min(30, tempsBase * facteur)));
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
        if (avecIA && generateurIA.disponible()) {
            // Niveau du joueur → difficulté adaptée ; demande double pour
            // absorber les rejets de la vérification
            Integer niveau = userService.getUserById(userId)
                    .map(User::getLevel).orElse(null);
            List<Question> ia = generateurIA.generer(cat, nombre * 2,
                    questionDAO.findQuestionTextsAlreadySeen(userId, cat), niveau);
            if (ia.size() >= nombre) {
                return ia.stream().limit(nombre).toList();
            }
        }
        List<Long> vues = questionDAO.findQuestionIdsAlreadySeen(userId, cat);
        List<Question> questions = questionDAO.findRandomByCategoryExcluding(cat, userId, vues);
        if (questions.isEmpty()) {
            questions = questionDAO.findByCategoryAndActive(cat).stream()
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

        // Questions IA : notées via le cache mémoire, persistées seulement si répondues
        List<Question> ia = cacheQuestionsIA.get(String.valueOf(attemptId));
        if (ia != null) {
            for (QuizSubmission.Answer a : answers) {
                Question q = ia.stream()
                        .filter(x -> x.getId() != null && x.getId().equals(a.getQuestionId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Question inconnue"));
                q.setId(null); // la clé synthétique est remplacée par l'ID réel
                if (q.getChallenge() == null) q.setChallenge(attempt.getChallenge());
                q.setActive(false); // M6 : questions IA non curées → actives=false
                Question persistee = questionDAO.create(q);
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
        ia.setId(null);
        ia.setChallenge(attempt.getChallenge());
        ia.setActive(false); // M6 : questions IA non curées → actives=false
        return questionDAO.create(ia);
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

        int passingScore = 60; // défaut si non configuré
        if (att.getChallenge() != null && att.getChallenge().getPassingScore() != null) {
            passingScore = att.getChallenge().getPassingScore();
        }
        att.complete(passingScore);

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
        int ancienNiveau = att.getUser().getLevel() != null ? att.getUser().getLevel() : 1;
        if (xpEarned > 0) {
            userService.addXp(att.getUser().getId(), xpEarned);
            notificationService.notifyXpGained(att.getUser().getId(), xpEarned);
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
            notificationService.notifyChallengeCompleted(
                    att.getUser().getId(), att.getChallenge().getTitle());
            int nouveauNiveau = userService.getUserById(att.getUser().getId())
                    .map(User::getLevel).orElse(ancienNiveau);
            if (nouveauNiveau > ancienNiveau) {
                notificationService.notifyLevelUp(att.getUser().getId(), nouveauNiveau);
            }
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
                    notificationService.notifyLocationUnlocked(
                            att.getUser().getId(), suivant.name());
                }
            }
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
        int passingScore = 60; // défaut si non configuré
        Optional<Challenge> challenge = challengeDAO.findById(challengeId);
        if (challenge.isPresent() && challenge.get().getPassingScore() != null) {
            passingScore = challenge.get().getPassingScore();
        }
        final int seuil = passingScore;
        return previousAttempts.stream()
                .noneMatch(a -> !a.getId().equals(currentAttemptId)
                        && Boolean.TRUE.equals(a.getCompleted())
                        && a.getScore() >= seuil);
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
