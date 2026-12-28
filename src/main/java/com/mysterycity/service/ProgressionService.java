package com.mysterycity.service;

import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.DeblocageDAO;
import com.mysterycity.dao.ProgressionDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.enums.ProgressionStatus;
import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Progression;
import com.mysterycity.entity.Question;
import com.mysterycity.entity.User;
import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class ProgressionService {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private QuestionDAO  questionDAO;
    @Inject private AttemptDAO   attemptDAO;
    @Inject private ProgressionDAO progressionDAO;
    @Inject private UserDAO      userDAO;
    @Inject private DeblocageDAO deblocageDAO;
    @Inject private com.mysterycity.dao.BlocageDAO blocageDAO;
    @Inject private UserService  userService;

    // LECTURE

    public List<Progression> getProgressions(User user) {
        if (user == null) return List.of();
        return getProgressionViews(user);
    }

    // Vue progression joueur
    public Progression getProgressionView(User user, Challenge challenge) {
        if (user == null || challenge == null) return null;
        return getProgressionViews(user).stream()
                .filter(p -> p.getChallenge().getId().equals(challenge.getId()))
                .findFirst()
                .orElse(null);
    }

    // Vues progression joueur
    private List<Progression> getProgressionViews(User user) {
        List<Challenge> activeChallenges = challengeDAO.findAllActive();
        Map<Long, Progression> existing = loadProgressionMap(user.getId());
        List<Progression> views = new ArrayList<>(activeChallenges.size());

        for (Challenge c : activeChallenges) {
            Progression p = existing.get(c.getId());
            ProgressionStatus computed = statusForMissingChallenge(c, activeChallenges, existing);
            if (p == null) {
                // Statut sans persister
                p = new Progression(user, c);
                p.setStatus(computed);
                p.setBestScore(0);
                p.setRewardGiven(false);
            } else if (p.getStatus() == ProgressionStatus.LOCKED
                    && computed == ProgressionStatus.AVAILABLE) {
                Progression view = new Progression(user, c);
                view.setStatus(ProgressionStatus.AVAILABLE);
                view.setBestScore(p.getBestScore());
                view.setRewardGiven(p.isRewardGiven());
                p = view;
            }
            views.add(p);
        }
        return views;
    }

    // Statut défi manquant
    private ProgressionStatus statusForMissingChallenge(Challenge target,
                                                        List<Challenge> activeChallenges,
                                                        Map<Long, Progression> existing) {
        for (Challenge prev : activeChallenges) {
            if (prev.getSortOrder() >= target.getSortOrder()) break;
            Progression p = existing.get(prev.getId());
            if (p == null || p.getStatus() != ProgressionStatus.COMPLETED) {
                return ProgressionStatus.LOCKED;
            }
        }
        return ProgressionStatus.AVAILABLE;
    }

    // Vérifie si peut démarrer
    public boolean canStart(Long challengeId, User user) {
        if (user == null || challengeId == null) return false;
        Optional<Challenge> ch = challengeDAO.findById(challengeId);
        if (ch.isEmpty() || !ch.get().isActive()) {
            return false;
        }

        if (ch.get().getLocation() != null
                && blocageDAO.estBloque(user.getId(), ch.get().getLocation().name())) {
            return false;
        }

        if (user.getRole() == User.UserRole.ADMIN) {
            return true;
        }

        if (ch.get().getLocation() != null
                && deblocageDAO.estDebloque(user.getId(), ch.get().getLocation().name())) {
            return true;
        }

        Optional<Progression> existing = progressionDAO.findByUserChallenge(user.getId(), challengeId);
        if (existing.isPresent()) {
            ProgressionStatus st = existing.get().getStatus();
            if (st == ProgressionStatus.AVAILABLE || st == ProgressionStatus.COMPLETED) {
                return true;
            }
        }

        // Lecture seule
        return isUnlockedByCompletion(user, ch.get());
    }

    // Débloqué par complétion
    private boolean isUnlockedByCompletion(User user, Challenge challenge) {
        List<Challenge> active = challengeDAO.findAllActive();
        Map<Long, Progression> existing = loadProgressionMap(user.getId());
        return active.stream()
                .filter(prev -> prev.getSortOrder() < challenge.getSortOrder())
                .allMatch(prev -> {
                    Progression p = existing.get(prev.getId());
                    return p != null && p.getStatus() == ProgressionStatus.COMPLETED;
                });
    }

    // Marque défi réussi
    @Transactional
    public void markChallengePassed(Long userId, Long challengeId, int score) {
        if (userId == null || challengeId == null) return;
        User user = userDAO.findById(userId).orElse(null);
        Challenge challenge = challengeDAO.findById(challengeId).orElse(null);
        if (user == null || challenge == null) return;

        ProgressionStatus defaultStatus = isUnlockedByCompletion(user, challenge)
                ? ProgressionStatus.AVAILABLE
                : ProgressionStatus.LOCKED;
        Progression progression = progressionDAO.getOrCreate(challenge, user, defaultStatus);
        if (progression.getStatus() == ProgressionStatus.LOCKED
                && defaultStatus == ProgressionStatus.AVAILABLE) {
            progression.setStatus(ProgressionStatus.AVAILABLE);
        }
        progressionDAO.markCompleted(progression, score);
        progressionDAO.markRewardGiven(progression);
        progressionDAO.unlockNext(challenge, user);
    }

    // Charge la progression
    private Map<Long, Progression> loadProgressionMap(Long userId) {
        return progressionDAO.findByUser(userId).stream()
                .collect(Collectors.toMap(
                        p -> p.getChallenge().getId(),
                        p -> p,
                        (a, b) -> a,
                        HashMap::new));
    }

    // Compte étapes réussies
    public int countCompletedStages(User user) {
        if (user == null) return 0;
        return progressionDAO.countCompleted(user.getId());
    }

    // ÉCRITURE — TRANSACTIONNELLE 

    @Transactional
    public Attempt recordAttempt(User user,
                                 Challenge challenge,
                                 int score,
                                 boolean success,
                                 Map<Long, String> answers,
                                 Function<Question, Boolean> scoreFn) {

        User managedUser = userDAO.findById(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable : " + user.getId()));
        Challenge managedChallenge = challengeDAO.findById(challenge.getId())
                .orElseThrow(() -> new IllegalArgumentException("Défi introuvable : " + challenge.getId()));

        // Progression du joueur
        ProgressionStatus defaultStatus = isUnlockedByCompletion(managedUser, managedChallenge)
                ? ProgressionStatus.AVAILABLE
                : ProgressionStatus.LOCKED;
        Progression progression = progressionDAO.getOrCreate(managedChallenge, managedUser, defaultStatus);
        if (progression.getStatus() == ProgressionStatus.LOCKED && defaultStatus == ProgressionStatus.AVAILABLE) {
            progression.setStatus(ProgressionStatus.AVAILABLE);
        }

        boolean isFirstSuccess = success && !progression.isRewardGiven();
        int xpEarned = isFirstSuccess ? managedChallenge.getXpReward() : 0;

        // (3) Crée et persiste la tentative
        Attempt attempt = new Attempt(managedUser, managedChallenge, score, success, xpEarned);
        attemptDAO.create(attempt);

        if (answers != null && scoreFn != null) {
            List<AttemptAnswer> answerEntities = new ArrayList<>();
            for (Question q : managedChallenge.getQuestions()) {
                String selected = answers.get(q.getId());
                if (selected == null) continue;
                String correctAnswer = q.getCorrectAnswer();
                answerEntities.add(new AttemptAnswer(attempt, q, selected, correctAnswer));
            }
            attemptDAO.saveAnswers(attempt, answerEntities);
        }

        // Première réussite: XP
        if (isFirstSuccess) {
            // Via UserService
            userService.addXp(managedUser.getId(), xpEarned);
            progressionDAO.markRewardGiven(progression);
        }

        // (6) Marquer l'étape COMPLETED et maj du best_score
        if (success) {
            progressionDAO.markCompleted(progression, score);

            // (7) Débloquer l'étape suivante
            progressionDAO.unlockNext(managedChallenge, managedUser);
        }

        return attempt;
    }

    // Enregistre tentative
    @Transactional
    public Attempt recordAttemptSimple(User user, Challenge challenge, int score, boolean success) {
        return recordAttempt(user, challenge, score, success, null, null);
    }

    // Charge les bonnes réponses

    public Map<Long, String> loadCorrectAnswers(Long challengeId) {
        return questionDAO.findCorrectOptions(challengeId).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (String) row[1]));
    }

    // Charge les points
    public Map<Long, Integer> loadPoints(Long challengeId) {
        return questionDAO.findCorrectOptions(challengeId).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Integer) row[2]));
    }
}

