package com.mysterycity.service;

import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.ProgressionDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Progression;
import com.mysterycity.entity.Question;
import com.mysterycity.entity.User;
import com.mysterycity.enums.ProgressionStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class ProgressionService {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private QuestionDAO questionDAO;
    @Inject private AttemptDAO attemptDAO;
    @Inject private ProgressionDAO progressionDAO;
    @Inject private UserDAO userDAO;

    public List<Progression> getProgressions(User user) {
        if (user == null) return List.of();
        return getProgressionViews(user);
    }

    public Progression getProgressionView(User user, Challenge challenge) {
        if (user == null || challenge == null) return null;
        return getProgressionViews(user).stream()
                .filter(p -> p.getChallenge() != null && p.getChallenge().getId().equals(challenge.getId()))
                .findFirst()
                .orElse(null);
    }

    private List<Progression> getProgressionViews(User user) {
        List<Challenge> activeChallenges = challengeDAO.findAllActive().stream()
                .sorted(Comparator.comparingInt(Challenge::getSortOrder))
                .toList();
        Map<Long, Progression> existing = loadProgressionMap(user.getId());
        List<Progression> views = new ArrayList<>(activeChallenges.size());

        for (Challenge c : activeChallenges) {
            Progression p = existing.get(c.getId());
            ProgressionStatus computed = statusForMissingChallenge(c, activeChallenges, existing);
            if (p == null) {
                p = new Progression(user, c);
                p.setStatus(computed);
                p.setBestScore(0);
                p.setRewardGiven(false);
            } else if (computed == ProgressionStatus.AVAILABLE && p.getStatus() == ProgressionStatus.LOCKED) {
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

    private boolean isOpenAccessChallenge(Challenge challenge) {
        if (challenge == null) return false;
        return challenge.getType() == Challenge.ChallengeType.ARENA
                || challenge.getLocation() == Progression.Location.ARENE
                || challenge.getSortOrder() <= 1;
    }

    private ProgressionStatus statusForMissingChallenge(Challenge target,
                                                        List<Challenge> activeChallenges,
                                                        Map<Long, Progression> existing) {
        if (isOpenAccessChallenge(target)) {
            return ProgressionStatus.AVAILABLE;
        }
        for (Challenge prev : activeChallenges) {
            if (prev.getSortOrder() >= target.getSortOrder()) break;
            Progression p = existing.get(prev.getId());
            if (p == null || p.getStatus() != ProgressionStatus.COMPLETED) {
                return ProgressionStatus.LOCKED;
            }
        }
        return ProgressionStatus.AVAILABLE;
    }

    public boolean canStart(Long challengeId, User user) {
        if (user == null || challengeId == null) return false;
        Optional<Challenge> ch = challengeDAO.findById(challengeId);
        if (ch.isEmpty() || !ch.get().isActive()) {
            return false;
        }
        if (isOpenAccessChallenge(ch.get())) {
            return true;
        }
        Optional<Progression> existing = progressionDAO.findByUserChallenge(user.getId(), challengeId);
        if (existing.isPresent()) {
            ProgressionStatus st = existing.get().getStatus();
            if (st == ProgressionStatus.AVAILABLE || st == ProgressionStatus.COMPLETED) {
                return true;
            }
        }
        return isUnlockedByCompletion(user, ch.get());
    }

    private boolean isUnlockedByCompletion(User user, Challenge challenge) {
        if (isOpenAccessChallenge(challenge)) {
            return true;
        }
        List<Challenge> active = challengeDAO.findAllActive();
        Map<Long, Progression> existing = loadProgressionMap(user.getId());
        return active.stream()
                .filter(prev -> prev.getSortOrder() < challenge.getSortOrder())
                .allMatch(prev -> {
                    Progression p = existing.get(prev.getId());
                    return p != null && p.getStatus() == ProgressionStatus.COMPLETED;
                });
    }

    private Map<Long, Progression> loadProgressionMap(Long userId) {
        return progressionDAO.findByUser(userId).stream()
                .filter(p -> p.getChallenge() != null)
                .collect(Collectors.toMap(
                        p -> p.getChallenge().getId(),
                        p -> p,
                        (a, b) -> a,
                        HashMap::new));
    }

    public int countCompletedStages(User user) {
        if (user == null) return 0;
        return progressionDAO.countCompleted(user.getId());
    }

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

        ProgressionStatus defaultStatus = isUnlockedByCompletion(managedUser, managedChallenge)
                ? ProgressionStatus.AVAILABLE
                : ProgressionStatus.LOCKED;
        Progression progression = progressionDAO.getOrCreate(managedChallenge, managedUser, defaultStatus);
        if (progression.getStatus() == ProgressionStatus.LOCKED && defaultStatus == ProgressionStatus.AVAILABLE) {
            progression.setStatus(ProgressionStatus.AVAILABLE);
        }

        boolean isFirstSuccess = success && !progression.isRewardGiven();
        int xpEarned = isFirstSuccess ? Math.max(managedChallenge.getXpReward(), 50) : 0;

        Attempt attempt = new Attempt(managedUser, managedChallenge, score, success, xpEarned);
        attemptDAO.create(attempt);

        if (answers != null && scoreFn != null) {
            List<AttemptAnswer> answerEntities = new ArrayList<>();
            for (Question q : managedChallenge.getQuestions()) {
                String selected = answers.get(q.getId());
                if (selected == null) continue;
                answerEntities.add(new AttemptAnswer(attempt, q, selected, q.getCorrectAnswer()));
            }
            attemptDAO.saveAnswers(attempt, answerEntities);
        }

        if (isFirstSuccess) {
            userDAO.addXp(managedUser.getId(), xpEarned);
            progressionDAO.markRewardGiven(progression);
        }

        if (success) {
            progressionDAO.markCompleted(progression, score);
            unlockAllNextChallenges(managedChallenge, managedUser);
        }

        return attempt;
    }

    @Transactional
    public void unlockAllNextChallenges(Challenge completedChallenge, User user) {
        progressionDAO.unlockNext(completedChallenge, user);
        List<Challenge> allActive = challengeDAO.findAllActive().stream()
                .sorted(Comparator.comparingInt(Challenge::getSortOrder))
                .toList();
        for (Challenge next : allActive) {
            if (next.getSortOrder() > completedChallenge.getSortOrder()) {
                Progression p = progressionDAO.getOrCreate(next, user, ProgressionStatus.AVAILABLE);
                if (p.getStatus() == ProgressionStatus.LOCKED) {
                    p.setStatus(ProgressionStatus.AVAILABLE);
                    progressionDAO.saveOrUpdate(p);
                }
                break;
            }
        }
    }

    @Transactional
    public Attempt recordAttemptSimple(User user, Challenge challenge, int score, boolean success) {
        return recordAttempt(user, challenge, score, success, null, null);
    }

    public Map<Long, String> loadCorrectAnswers(Long challengeId) {
        return questionDAO.findCorrectOptions(challengeId).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (String) row[1]));
    }

    public Map<Long, Integer> loadPoints(Long challengeId) {
        return questionDAO.findCorrectOptions(challengeId).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Integer) row[2]));
    }
}