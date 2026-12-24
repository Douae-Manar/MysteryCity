package com.mysterycity.service;

import com.mysterycity.dao.*;
import com.mysterycity.dto.QuizSubmission;
import com.mysterycity.entity.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@ApplicationScoped
public class SoloGameService {

    private static final int NB_ENIGMES_PAR_TENTATIVE = 5;
    private static final int NB_QUESTIONS_ARENE = 8;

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
    private UserDAO userDAO;

    @Inject
    private UserService userService;

    @Inject
    private NotificationService notificationService;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    @Inject
    private CacheQuestionsIA cacheQuestionsIA;

    public List<Challenge> getChallengesByLocationAndLevel(Progression.Location location, Integer level) {
        return challengeDAO.findByLocationAndLevel(location, level)
                .stream()
                .filter(Challenge::getActive)
                .toList();
    }

    @Transactional
    public Attempt startAttempt(Long userId, Long challengeId) {
        Optional<User> user = userDAO.findById(userId).or(() -> userService.getUserById(userId));
        Optional<Challenge> challenge = challengeDAO.findById(challengeId);

        if (user.isEmpty() || challenge.isEmpty()) {
            throw new IllegalArgumentException("Utilisateur ou défi introuvable");
        }
        if (!Boolean.TRUE.equals(challenge.get().getActive())) {
            throw new IllegalStateException("Ce défi n'est pas actif");
        }
        if (!progressionService.canStart(challengeId, user.get())) {
            throw new IllegalStateException("Ce défi n'est pas débloqué");
        }

        Attempt attempt = new Attempt(user.get(), challenge.get());
        int totalQuestions = switch (challenge.get().getType()) {
            case ENIGME -> tailleTirageEnigmes(userId, challengeId);
            case ARENA -> NB_QUESTIONS_ARENE;
            default -> questionDAO.findByChallenge(challengeId).size();
        };
        attempt.setTotalQuestions(totalQuestions);
        return attemptDAO.create(attempt);
    }

    public List<Question> tirerQuestionsArena(Long userId, Long challengeId, int nombre) {
        return tirerQuestionsArena(userId, challengeId, nombre, true);
    }

    public List<Question> tirerQuestionsArena(Long userId, Long challengeId, int nombre, boolean avecIA) {
        int limite = Math.max(6, nombre);
        if (avecIA && generateurIA.disponible()) {
            var executor = Executors.newSingleThreadExecutor();
            try {
                Future<List<Question>> future = executor.submit(() -> {
                    Integer niveau = userDAO.findById(userId)
                            .or(() -> userService.getUserById(userId))
                            .map(User::getLevel)
                            .orElse(null);
                    List<String> vuesTexte = questionDAO.findQuestionTextsAlreadySeenInChallenge(userId, challengeId);
                    return generateurIA.genererArene(limite, vuesTexte, niveau);
                });
                List<Question> ia = future.get(8, TimeUnit.SECONDS);
                if (ia != null && ia.size() >= limite) {
                    return ia.stream().limit(limite).toList();
                }
            } catch (Exception ignored) {
            } finally {
                executor.shutdownNow();
            }
        }
        List<Long> vues = questionDAO.findQuestionIdsAlreadySeenInChallenge(userId, challengeId);
        List<Question> tirage = questionDAO.findShuffledByChallengeExcluding(challengeId, vues)
                .stream()
                .filter(q -> Boolean.TRUE.equals(q.getActive()))
                .limit(limite)
                .toList();
        if (tirage.isEmpty()) {
            tirage = questionDAO.findByChallenge(challengeId).stream()
                    .filter(q -> Boolean.TRUE.equals(q.getActive()))
                    .sorted(Comparator.comparingLong(Question::getId))
                    .limit(limite)
                    .toList();
        }
        return tirage;
    }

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
        cacheQuestionsIA.remove(cle);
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

    private int tailleTirageEnigmes(Long userId, Long challengeId) {
        List<Question> cache = cacheQuestionsIA.get(
                CacheQuestionsIA.cleEnigme(userId, challengeId));
        return cache != null ? cache.size() : tirerEnigmes(userId, challengeId).size();
    }

    @Transactional
    public AttemptAnswer submitAnswer(Long attemptId, Long questionId, String userAnswer) {
        Optional<Attempt> attempt = attemptDAO.findById(attemptId);
        Optional<Question> question = questionDAO.findById(questionId);

        if (attempt.isEmpty() || question.isEmpty()) {
            if (CacheQuestionsIA.estQuestionIA(questionId)) {
                throw new IllegalStateException("Session de questions expirée, relancez la partie");
            }
            throw new IllegalArgumentException("Tentative ou question introuvable");
        }
        if (Boolean.TRUE.equals(attempt.get().getCompleted())) {
            return attempt.get().getAnswers().stream()
                    .filter(a -> a.getQuestion() != null && a.getQuestion().getId().equals(questionId))
                    .findFirst()
                    .orElse(null);
        }
        return enregistrerReponse(attempt.get(), question.get(), userAnswer);
    }

    private AttemptAnswer enregistrerReponse(Attempt attempt, Question question, String userAnswer) {
        if (question.getChallenge() == null
                || !question.getChallenge().getId().equals(attempt.getChallenge().getId())) {
            question.setChallenge(attempt.getChallenge());
        }
        Optional<AttemptAnswer> existante = attempt.getAnswers().stream()
                .filter(a -> a.getQuestion() != null && a.getQuestion().getId().equals(question.getId()))
                .findFirst();
        if (existante.isPresent()) {
            AttemptAnswer existing = existante.get();
            boolean wasCorrect = Boolean.TRUE.equals(existing.getIsCorrect());
            boolean nowCorrect = checkAnswerNormalized(userAnswer, question.getCorrectAnswer());
            existing.setUserAnswer(userAnswer);
            existing.setIsCorrect(nowCorrect);
            existing.setPointsEarned(nowCorrect ? question.getPoints() : 0);
            if (!wasCorrect && nowCorrect) {
                attempt.addCorrectAnswer();
                attempt.updateScore(question.getPoints());
            }
            attemptDAO.update(attempt);
            return existing;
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

    @Transactional
    public Attempt startCategoryQuiz(Long userId, Long challengeId, int totalQuestions) {
        Attempt attempt = startAttempt(userId, challengeId);
        attempt.setTotalQuestions(totalQuestions);
        return attemptDAO.update(attempt);
    }

    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre) {
        return tirerQuestionsQuiz(userId, cat, nombre, false);
    }

    public List<Question> tirerQuestionsQuiz(Long userId, Question.QuestionCategory cat, int nombre,
                                             boolean avecIA) {
        if (avecIA && generateurIA.disponible()) {
            Integer niveau = userDAO.findById(userId)
                    .or(() -> userService.getUserById(userId))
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

    @Transactional
    public Attempt submitQuizAnswers(Long userId, Long attemptId, List<QuizSubmission.Answer> answers) {
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new IllegalArgumentException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new IllegalStateException("Tentative d'un autre utilisateur");
        }
        if (Boolean.TRUE.equals(attempt.getCompleted())) {
            return attempt;
        }

        List<Question> ia = cacheQuestionsIA.get(String.valueOf(attemptId));
        if (ia != null) {
            for (QuizSubmission.Answer a : answers) {
                Question q = ia.stream()
                        .filter(x -> x.getId() != null && x.getId().equals(a.getQuestionId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Question inconnue"));
                q.setId(null);
                if (q.getChallenge() == null) q.setChallenge(attempt.getChallenge());
                q.setActive(false);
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

    @Transactional
    public Attempt submitArenaAnswers(Long userId, Long attemptId, Map<Long, String> answers) {
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new IllegalArgumentException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new IllegalStateException("Tentative d'un autre utilisateur");
        }
        if (Boolean.TRUE.equals(attempt.getCompleted())) {
            return attempt;
        }

        Map<Long, String> safeAnswers = answers != null ? answers : new HashMap<>();
        int totalQuestions = attempt.getTotalQuestions() != null && attempt.getTotalQuestions() > 0
                ? attempt.getTotalQuestions()
                : Math.max(1, safeAnswers.size());
        attempt.setTotalQuestions(totalQuestions);

        List<Question> ia = cacheQuestionsIA.get(String.valueOf(attemptId));
        Map<Long, Long> idMap = new HashMap<>();
        if (ia != null) {
            for (Question q : ia) {
                Long tempId = q.getId();
                q.setId(null);
                q.setChallenge(attempt.getChallenge());
                q.setActive(false);
                Question persistee = questionDAO.create(q);
                if (tempId != null) idMap.put(tempId, persistee.getId());
            }
            cacheQuestionsIA.remove(String.valueOf(attemptId));
        }

        for (Map.Entry<Long, String> entry : safeAnswers.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            Long targetQuestionId = idMap.getOrDefault(entry.getKey(), entry.getKey());
            Question question = questionDAO.findById(targetQuestionId).orElse(null);
            if (question != null) {
                enregistrerReponse(attempt, question, entry.getValue());
            }
        }

        int scoreSur100 = (int) Math.round((attempt.getCorrectAnswers() * 100.0) / totalQuestions);
        attempt.setScore(scoreSur100);
        attemptDAO.update(attempt);
        return completeAttempt(attemptId);
    }

    @Transactional
    public Attempt submitMemoryResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        return submitScoreResult(userId, challengeId, score, timeTakenSeconds);
    }

    @Transactional
    public Attempt submitArenaResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        return submitScoreResult(userId, challengeId, score, timeTakenSeconds);
    }

    private Attempt submitScoreResult(Long userId, Long challengeId, int score, int timeTakenSeconds) {
        Optional<User> user = userDAO.findById(userId).or(() -> userService.getUserById(userId));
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

    @Transactional
    public boolean submitEnigmeAnswer(Long userId, Long attemptId, Long questionId, String userAnswer) {
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new IllegalArgumentException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new IllegalStateException("Tentative d'un autre utilisateur");
        }
        if (Boolean.TRUE.equals(attempt.getCompleted())) {
            return attempt.getAnswers().stream()
                    .filter(a -> a.getQuestion() != null && a.getQuestion().getId().equals(questionId))
                    .map(a -> Boolean.TRUE.equals(a.getIsCorrect()))
                    .findFirst()
                    .orElse(false);
        }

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

    private Question questionIAEnigme(Long userId, Attempt attempt, Long questionId) {
        List<Question> cache = cacheQuestionsIA.get(
                CacheQuestionsIA.cleEnigme(userId, attempt.getChallenge().getId()));
        Question ia = cache == null ? null : cache.stream()
                .filter(q -> q.getId() != null && q.getId().equals(questionId))
                .findFirst().orElse(null);
        if (ia == null) {
            throw new IllegalStateException("Session de questions expirée, relancez la partie");
        }
        ia.setId(null);
        ia.setChallenge(attempt.getChallenge());
        ia.setActive(false);
        return questionDAO.create(ia);
    }

    @Transactional
    public Attempt completeAttempt(Long attemptId) {
        Optional<Attempt> attempt = attemptDAO.findById(attemptId);
        if (attempt.isEmpty()) {
            throw new IllegalArgumentException("Tentative introuvable");
        }

        Attempt att = attempt.get();
        if (Boolean.TRUE.equals(att.getCompleted())) {
            return att;
        }

        User managedUser = userDAO.findById(att.getUser().getId())
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable"));
        Challenge challenge = att.getChallenge();

        int passingScore = (challenge != null && challenge.getPassingScore() != null)
                ? challenge.getPassingScore()
                : 60;
        att.complete(passingScore);

        boolean isFirstSuccess = isFirstSuccess(managedUser.getId(), challenge.getId(), att.getId());
        int xpEarned = 0;
        if (Boolean.TRUE.equals(att.getPassed()) && isFirstSuccess) {
            xpEarned = challenge.getXpReward() > 0 ? challenge.getXpReward() : 50;
        }
        att.setXpEarned(xpEarned);

        int ancienNiveau = managedUser.getLevel() != null ? managedUser.getLevel() : 1;
        if (xpEarned > 0) {
            userDAO.addXp(managedUser.getId(), xpEarned);
            userService.addXp(managedUser.getId(), xpEarned);
            notificationService.notifyXpGained(managedUser.getId(), xpEarned);
        }

        managedUser.recordAttempt(Boolean.TRUE.equals(att.getPassed()));
        if (Boolean.TRUE.equals(att.getPassed())) {
            int completed = managedUser.getCompletedChallenges() != null
                    ? managedUser.getCompletedChallenges()
                    : 0;
            managedUser.setCompletedChallenges(completed + 1);
        }
        userDAO.update(managedUser);

        Attempt resultat = attemptDAO.update(att);

        if (Boolean.TRUE.equals(att.getPassed())) {
            mettreAJourProgression(resultat, managedUser);
            notificationService.notifyChallengeCompleted(managedUser.getId(), challenge.getTitle());
            int nouveauNiveau = userDAO.findById(managedUser.getId())
                    .map(User::getLevel)
                    .orElse(ancienNiveau);
            if (nouveauNiveau > ancienNiveau) {
                notificationService.notifyLevelUp(managedUser.getId(), nouveauNiveau);
            }
        }

        return resultat;
    }

    private void mettreAJourProgression(Attempt att, User managedUser) {
        Challenge challenge = att.getChallenge();
        if (challenge == null) return;

        Progression.Location lieu = challenge.getLocation();
        if (lieu != null) {
            Progression progression = progressionDAO
                    .findByUserAndLocation(managedUser.getId(), lieu)
                    .orElseGet(() -> new Progression(managedUser, lieu));

            int totalActifs = (int) challengeDAO.findByLocation(lieu).stream()
                    .filter(c -> Boolean.TRUE.equals(c.getActive())).count();
            progression.setTotalChallenges(Math.max(1, totalActifs));
            progression.completeChallenge();
            progression.addLocationXp(att.getXpEarned() > 0 ? att.getXpEarned() : att.getScore());
            progressionDAO.saveOrUpdate(progression);

            Progression.Location suivant = lieuSuivant(lieu);
            if (suivant != null) {
                Progression progSuivante = progressionDAO
                        .findByUserAndLocation(managedUser.getId(), suivant)
                        .orElseGet(() -> new Progression(managedUser, suivant));
                if (!Boolean.TRUE.equals(progSuivante.getUnlocked())) {
                    progSuivante.unlock();
                    progressionDAO.saveOrUpdate(progSuivante);
                    notificationService.notifyLocationUnlocked(managedUser.getId(), suivant.name());
                }
            }
        }

        progressionService.unlockAllNextChallenges(challenge, managedUser);
    }

    private Progression.Location lieuSuivant(Progression.Location lieu) {
        return switch (lieu) {
            case BIBLIOTHEQUE -> Progression.Location.FORET;
            case FORET -> Progression.Location.LABORATOIRE;
            case LABORATOIRE -> Progression.Location.ARENE;
            case ARENE -> null;
        };
    }

    private boolean isFirstSuccess(Long userId, Long challengeId, Long currentAttemptId) {
        List<Attempt> previousAttempts = attemptDAO.findByUserAndChallenge(userId, challengeId);
        int passingScore = 60;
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

    public String normalizeAnswer(String answer) {
        if (answer == null) return "";
        String normalized = answer.trim().toLowerCase();
        try {
            double num = Double.parseDouble(normalized);
            if (num == (int) num) {
                normalized = String.valueOf((int) num);
            }
        } catch (NumberFormatException ignored) {
        }
        return normalized;
    }

    public boolean checkAnswerNormalized(String userAnswer, String correctAnswer) {
        return normalizeAnswer(userAnswer).equals(normalizeAnswer(correctAnswer));
    }
}