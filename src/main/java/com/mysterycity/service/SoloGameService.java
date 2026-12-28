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

@ApplicationScoped
public class SoloGameService {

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

    // Jeux solo

    public List<Challenge> getChallengesByLocationAndLevel(Progression.Location location, Integer level) {
        return challengeDAO.findByLocationAndLevel(location, level)
                .stream()
                .filter(Challenge::getActive)
                .toList();
    }

    // Démarre une tentative
    @Transactional
    public Attempt startAttempt(Long userId, Long challengeId) {
        Optional<User> user = userService.getUserById(userId);
        Optional<Challenge> challenge = challengeDAO.findById(challengeId);

        if (user.isEmpty() || challenge.isEmpty()) {
            throw new IllegalArgumentException("Utilisateur ou défi introuvable");
        }
        // Défi actif et débloqué
        if (!Boolean.TRUE.equals(challenge.get().getActive())) {
            throw new IllegalStateException("Ce défi n'est pas actif");
        }
        if (!progressionService.canStart(challengeId, user.get())) {
            throw new IllegalStateException("Ce défi n'est pas débloqué");
        }

        Attempt attempt = new Attempt(user.get(), challenge.get());
        // Taille du tirage
        attempt.setTotalQuestions(
                challenge.get().getType() == Challenge.ChallengeType.ENIGME
                        ? tailleTirageEnigmes(userId, challengeId)
                        : questionDAO.findByChallenge(challengeId).size());
        return attemptDAO.create(attempt);
    }

    // Tire les énigmes
    public List<Question> tirerEnigmes(Long userId, Long challengeId) {
        String cle = CacheQuestionsIA.cleEnigme(userId, challengeId);
        if (generateurIA.disponible()) {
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

    // Calcule taille du tirage
    private int tailleTirageEnigmes(Long userId, Long challengeId) {
        List<Question> cache = cacheQuestionsIA.get(
                CacheQuestionsIA.cleEnigme(userId, challengeId));
        return cache != null ? cache.size() : tirerEnigmes(userId, challengeId).size();
    }

    // Soumet une réponse
    @Transactional
    public AttemptAnswer submitAnswer(Long attemptId, Long questionId, String userAnswer) {
        Optional<Attempt> attempt = attemptDAO.findById(attemptId);
        Optional<Question> question = questionDAO.findById(questionId);

        if (attempt.isEmpty() || question.isEmpty()) {
            // Question IA en cache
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

    // Enregistre la réponse
    private AttemptAnswer enregistrerReponse(Attempt attempt, Question question, String userAnswer) {
        // Question du challenge
        if (question.getChallenge() == null
                || !question.getChallenge().getId().equals(attempt.getChallenge().getId())) {
            throw new IllegalStateException("Cette question n'appartient pas à ce défi");
        }
        // Pas de double réponse à la même question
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

    // Démarre quiz par catégorie
    @Transactional
    public Attempt startCategoryQuiz(Long userId, Long challengeId, int totalQuestions) {
        Attempt attempt = startAttempt(userId, challengeId);
        attempt.setTotalQuestions(totalQuestions);
        return attemptDAO.update(attempt);
    }

    // Tire les questions
    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre) {
        return tirerQuestionsQuiz(userId, cat, nombre, false);
    }

    // Tire les questions
    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre,
                                             boolean avecIA) {
        return tirerQuestionsQuiz(userId, cat, nombre, avecIA, null, null);
    }

    // Tire les questions
    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre,
                                             boolean avecIA, Long challengeId, String topic) {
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
            Integer niveau = userService.getUserById(userId)
                    .map(User::getLevel).orElse(null);
            List<Question> ia = generateurIA.generer(cat, nombre * 2,
                    questionDAO.findQuestionTextsAlreadySeen(userId, cat), niveau, topic);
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

    // Soumet les réponses quiz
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

    // Soumet résultat mémoire
    @Transactional
    public Attempt submitMemoryResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        return submitScoreResult(userId, challengeId, score, timeTakenSeconds);
    }

    // Soumet résultat arène
    @Transactional
    public Attempt submitArenaResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        return submitScoreResult(userId, challengeId, score, timeTakenSeconds);
    }

    // Soumet résultat score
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

    // Soumet réponse énigme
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

        // Question IA en cache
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

    // Question IA de l'énigme
    private Question questionIAEnigme(Long userId, Attempt attempt, Long questionId) {
        List<Question> cache = cacheQuestionsIA.get(
                CacheQuestionsIA.cleEnigme(userId, attempt.getChallenge().getId()));
        Question ia = cache == null ? null : cache.stream()
                .filter(q -> q.getId() != null && q.getId().equals(questionId))
                .findFirst().orElse(null);
        if (ia == null) {
            throw new IllegalStateException("Session de questions expirée, relancez la partie");
        }
        return questionDAO.create(copieQuestionIA(ia, attempt.getChallenge()));
    }

    // Copie la question IA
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
        copie.setActive(false); // Questions IA non curées → actives=false
        return copie;
    }

    // Termine la tentative
    @Transactional
    public Attempt completeAttempt(Long attemptId) {
        Optional<Attempt> attempt = attemptDAO.findById(attemptId);
        if (attempt.isEmpty()) {
            throw new IllegalArgumentException("Tentative introuvable");
        }

        Attempt att = attempt.get();
        // Idempotent
        if (Boolean.TRUE.equals(att.getCompleted())) {
            return att;
        }

        att.complete(seuilPour(att));

        boolean isFirstSuccess = isFirstSuccess(
                att.getUser().getId(), att.getChallenge().getId(), att.getId());
        
        // XP si première réussite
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

        // Succès: progression + notif
        if (att.getPassed()) {
            mettreAJourProgression(att);
            verifierClassement(att.getUser());
            progressionService.markChallengePassed(
                    att.getUser().getId(), att.getChallenge().getId(), att.getScore());
            // Notifications désactivées
        }

        return resultat;
    }

    // Met à jour progression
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

        // Débloque le lieu suivant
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

    // Vérifie le classement
    private void verifierClassement(User user) {
        try {
            int rang = leaderboardDAO.findRank(user.getId());
            if (rang < 0) return;
            String cle = "notif_rang_" + user.getId();
            long precedent = parametreJeuDAO.getLong(cle, -1);
            parametreJeuDAO.definir(cle, rang);

            boolean premier = rang == 1 && precedent != 1;
            boolean progres = precedent > 0 && rang < precedent && rang <= 10;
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
            // Classement best-effort
        }
    }

    // Lieu suivant de la carte
    private Progression.Location lieuSuivant(Progression.Location lieu) {
        return switch (lieu) {
            case BIBLIOTHEQUE -> Progression.Location.FORET;
            case FORET -> Progression.Location.LABORATOIRE;
            case LABORATOIRE -> Progression.Location.ARENE;
            case ARENE -> null;
        };
    }

    // Première réussite
    private boolean isFirstSuccess(Long userId, Long challengeId, Long currentAttemptId) {
        List<Attempt> previousAttempts = attemptDAO.findByUserAndChallenge(userId, challengeId);
        return previousAttempts.stream()
                .noneMatch(a -> !a.getId().equals(currentAttemptId)
                        && Boolean.TRUE.equals(a.getCompleted())
                        && a.getScore() >= seuilPour(a));
    }

    // Seuil de réussite
    private int seuilPour(Attempt att) {
        Challenge ch = att.getChallenge();
        if (ch != null && ch.getPassingScore() != null && ch.getPassingScore() > 0) {
            return ch.getPassingScore();
        }
        if (ch != null && ch.getType() == Challenge.ChallengeType.QUIZ) {
            Integer total = att.getTotalQuestions();
            if (total != null && total > 0) {
                // 10 points par question
                return (int) Math.ceil(total * 10 * 0.60);
            }
        }
        return 60;
    }

    // Normalise la réponse
    public String normalizeAnswer(String answer) {
        if (answer == null) return "";
        
        // Supprimer les espaces au début et à la fin
        String normalized = answer.trim();
        
        // Normalise sans accents
        normalized = java.text.Normalizer.normalize(normalized, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        
        // Conversion en minuscules pour la comparaison
        normalized = normalized.toLowerCase();
        
        // Parse nombre si possible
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

    // Compare les réponses
    public boolean checkAnswerNormalized(String userAnswer, String correctAnswer) {
        return normalizeAnswer(userAnswer).equals(normalizeAnswer(correctAnswer));
    }
}

