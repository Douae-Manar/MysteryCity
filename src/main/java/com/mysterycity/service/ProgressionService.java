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

/**
 * ============================================================================
 * ProgressionService — Cœur du travail du Membre 2.
 * ============================================================================
 * RESPONSABILITÉ (document de répartition, section 3.3 — tâche 2 et 3) :
 *   - canStart(challengeId, user)   : vérifie qu'une étape est débloquée
 *                                     (RG05, SC08).
 *   - getProgressions(user)         : renvoie l'état de toutes les étapes
 *                                     (utilisé par home.jsp du Membre 1).
 *   - recordAttempt(...)            : enregistre une tentative dans une
 *                                     transaction (@Transactional) :
 *                                       1) calcule le score (délégué au
 *                                          service spécifique du jeu),
 *                                       2) persiste la tentative + réponses,
 *                                       3) attribue les XP UNE SEULE FOIS
 *                                          (RG06),
 *                                       4) met à jour le niveau (RG07),
 *                                       5) débloque l'étape suivante.
 *
 * @Transactional (cours Partie 5 — section "JPA / @Transactional") :
 *   Le conteneur CDI (Weld + WildFly) commence la transaction JTA au début de
 *   la méthode, valide en commit si tout se passe bien, fait rollback sinon.
 *   Cela garantit l'intégrité (Cahier §8) : tentative + XP sont dans la MÊME
 *   transaction.
 *
 * CDI : @ApplicationScoped — un seul service partagé, sans état.
 * ============================================================================
 */
@ApplicationScoped
public class ProgressionService {

    // ==================================================================
    // Injection des DAO via CDI (cours Partie 5 : @Inject remplace "new").
    // Pas de "new" : le conteneur choisit l'implémentation et l'injecte.
    // ==================================================================
    @Inject private ChallengeDAO challengeDAO;
    @Inject private QuestionDAO  questionDAO;
    @Inject private AttemptDAO   attemptDAO;
    @Inject private ProgressionDAO progressionDAO;
    @Inject private UserDAO      userDAO;
    @Inject private DeblocageDAO deblocageDAO;
    @Inject private com.mysterycity.dao.BlocageDAO blocageDAO;
    @Inject private UserService  userService;

    // ------------------------------------------------------------------
    // LECTURE
    // ------------------------------------------------------------------

    /**
     * Renvoie l'état de progression de TOUTES les étapes actives pour un joueur.
     *
     * IMPORTANT — lecture sans effet de bord :
     *   Cette méthode ne crée JAMAIS de ligne en base. Si une étape n'a pas
     *   encore de progression persistée, on renvoie une Progression "vue"
     *   (transiente) dont le statut est calculé à partir des étapes précédentes.
     *   Cela évite qu'un simple GET /challenges ou /home insère des lignes.
     */
    public List<Progression> getProgressions(User user) {
        if (user == null) return List.of();
        return getProgressionViews(user);
    }

    /**
     * Vue de progression pour une étape précise (utilisée par ResultServlet).
     * Renvoie null si le défi est introuvable/inactif.
     */
    public Progression getProgressionView(User user, Challenge challenge) {
        if (user == null || challenge == null) return null;
        return getProgressionViews(user).stream()
                .filter(p -> p.getChallenge().getId().equals(challenge.getId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Construit la liste complète des vues de progression (actives seulement).
     */
    private List<Progression> getProgressionViews(User user) {
        List<Challenge> activeChallenges = challengeDAO.findAllActive();
        Map<Long, Progression> existing = loadProgressionMap(user.getId());
        List<Progression> views = new ArrayList<>(activeChallenges.size());

        for (Challenge c : activeChallenges) {
            Progression p = existing.get(c.getId());
            ProgressionStatus computed = statusForMissingChallenge(c, activeChallenges, existing);
            if (p == null) {
                // Aucune ligne en base : on calcule le statut sans persister.
                p = new Progression(user, c);
                p.setStatus(computed);
                p.setBestScore(0);
                p.setRewardGiven(false);
            } else if (p.getStatus() == ProgressionStatus.LOCKED
                    && computed == ProgressionStatus.AVAILABLE) {
                // Auto-cohérence en vue : si toutes les étapes précédentes sont
                // terminées, l'étape est affichée AVAILABLE sans bloquer le joueur.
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

    /**
     * Calcule le statut d'une étape qui n'a pas encore de ligne `progression`.
     * Règle : une étape est AVAILABLE seulement si toutes les étapes actives
     * qui la précèdent (order_index plus petit) sont COMPLETED.
     */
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

    /**
     * Vérifie qu'un joueur peut lancer une étape (RG05, SC08) — SANS écrire.
     * Renvoie true uniquement si :
     *   - le défi existe et est actif (RG04),
     *   - la progression est AVAILABLE ou COMPLETED
     *     (COMPLETED = rejouer pour s'entraîner, SC07).
     * Si la ligne n'existe pas encore (ou était restée LOCKED), on autorise
     * quand toutes les étapes précédentes sont terminées.
     */
    public boolean canStart(Long challengeId, User user) {
        if (user == null || challengeId == null) return false;
        Optional<Challenge> ch = challengeDAO.findById(challengeId);
        if (ch.isEmpty() || !ch.get().isActive()) {
            return false;
        }

        // Blocage manuel posé par l'admin : la zone est inaccessible
        // même si les étapes précédentes sont terminées ou débloquées.
        if (ch.get().getLocation() != null
                && blocageDAO.estBloque(user.getId(), ch.get().getLocation().name())) {
            return false;
        }

        // Le compte admin n'est pas soumis à la règle de séquence :
        // il peut lancer n'importe quel défi pour tester le jeu.
        if (user.getRole() == User.UserRole.ADMIN) {
            return true;
        }

        // Déblocage manuel accordé par l'admin : la zone du défi est
        // accessible même si les étapes précédentes ne sont pas terminées.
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

        // Ligne absente (ou prérequis désormais remplis) : lecture seule.
        return isUnlockedByCompletion(user, ch.get());
    }

    /**
     * Variante "toutes étapes précédentes terminées" pour une étape sans ligne.
     */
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

    /**
     * Marque un défi comme réussi dans la progression "par défi".
     * Utilisé par les flux qui ne passent pas par recordAttempt
     * (Memory, Arène, énigmes via /attempts) : sans cela, canStart
     * restait faux pour toutes les étapes suivantes et les jeux
     * étaient définitivement verrouillés après le premier défi.
     * Les XP sont déjà gérés par l'appelant (completeAttempt).
     */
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

    /**
     * Charge les progressions existantes sous forme de map {challengeId -> Progression}.
     * Une seule requête pour toute la liste (évite le N+1).
     */
    private Map<Long, Progression> loadProgressionMap(Long userId) {
        return progressionDAO.findByUser(userId).stream()
                .collect(Collectors.toMap(
                        p -> p.getChallenge().getId(),
                        p -> p,
                        (a, b) -> a,
                        HashMap::new));
    }

    /**
     * Compte les étapes terminées d'un joueur.
     */
    public int countCompletedStages(User user) {
        if (user == null) return 0;
        return progressionDAO.countCompleted(user.getId());
    }

    // ------------------------------------------------------------------
    // ÉCRITURE — TRANSACTIONNELLE (RG06 + Cahier §8)
    // ------------------------------------------------------------------

    /**
     * ============================================================================
     * recordAttempt — Enregistre une tentative et applique les règles métier.
     * ============================================================================
     * Cette méthode est appelée par les Servlets (QuizServlet, LogicServlet,
     * MemoryServlet) après calcul du score par le service dédié.
     *
     * Étapes (toutes dans la MÊME transaction @Transactional) :
     *   1) Charge le défi et la progression actuelle du joueur.
     *   2) Persiste la nouvelle Attempt (score, success, xpEarned).
     *   3) Persiste les AttemptAnswer (détail des réponses — pour l'historique).
     *   4) Si la réussite est nouvelle (reward_given == false), attribue les
     *      XP une seule fois (RG06) :
     *        - user.addXp(xpReward)
     *        - progression.reward_given = true
     *   5) Met à jour best_score et status = COMPLETED.
     *   6) Débloque l'étape suivante (unlockNext).
     *
     * Le @Transactional garantit que si l'étape 4 échoue, les étapes 2 et 3
     * sont annulées (rollback) : pas de tentative enregistrée sans XP.
     * ============================================================================
     *
     * @param user         joueur connecté
     * @param challenge     défi joué
     * @param score        score sur 100 (calculé par le service spécifique)
     * @param success      true si le seuil de réussite est atteint
     * @param answers      réponses détaillées (pour l'historique)
     * @param scoreFn      fonction de scoring appliquée question par question
     *                     (renvoie true si la réponse est correcte)
     * @return l'Attempt persistée (avec son id généré)
     */
    @Transactional
    public Attempt recordAttempt(User user,
                                 Challenge challenge,
                                 int score,
                                 boolean success,
                                 Map<Long, String> answers,
                                 Function<Question, Boolean> scoreFn) {

        // (0) IMPORTANT — on recharge les entités DANS la transaction.
        //     Le servlet reçoit user/challenge depuis la session/requête : ils
        //     peuvent être détachés du persistence context. On ne fait JAMAIS
        //     confiance à un objet détaché pour une écriture JPA (lazy loading,
        //     merge implicite, etc.). userDAO.findById / challengeDAO.findById
        //     renvoient les versions MANAGÉES dans le contexte transactionnel.
        User managedUser = userDAO.findById(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable : " + user.getId()));
        Challenge managedChallenge = challengeDAO.findById(challenge.getId())
                .orElseThrow(() -> new IllegalArgumentException("Défi introuvable : " + challenge.getId()));

        // (1) Récupère ou crée la progression du joueur pour ce défi
        ProgressionStatus defaultStatus = isUnlockedByCompletion(managedUser, managedChallenge)
                ? ProgressionStatus.AVAILABLE
                : ProgressionStatus.LOCKED;
        Progression progression = progressionDAO.getOrCreate(managedChallenge, managedUser, defaultStatus);
        if (progression.getStatus() == ProgressionStatus.LOCKED && defaultStatus == ProgressionStatus.AVAILABLE) {
            progression.setStatus(ProgressionStatus.AVAILABLE);
        }

        // (2) Calcule les XP attribués selon RG06 :
        //     - si success ET reward non encore donné => on attribue les XP
        //     - sinon (échec ou déjà réussi avant) => 0 XP
        boolean isFirstSuccess = success && !progression.isRewardGiven();
        int xpEarned = isFirstSuccess ? managedChallenge.getXpReward() : 0;

        // (3) Crée et persiste la tentative
        Attempt attempt = new Attempt(managedUser, managedChallenge, score, success, xpEarned);
        attemptDAO.create(attempt);

        // (4) Persiste le détail des réponses (attempt_answers) — pour
        //     l'historique BF13 du Membre 1. On ne calcule PAS ici la
        //     correction (déjà faite par le service dédié), on stocke le
        //     verdict is_correct fourni par scoreFn.
        if (answers != null && scoreFn != null) {
            List<AttemptAnswer> answerEntities = new ArrayList<>();
            // managedChallenge.getQuestions() est safe ici : l'entité est
            // managée dans la transaction courante, donc la collection lazy
            // peut être initialisée sans LazyInitializationException.
            for (Question q : managedChallenge.getQuestions()) {
                String selected = answers.get(q.getId());
                if (selected == null) continue;
                String correctAnswer = q.getCorrectAnswer();
                answerEntities.add(new AttemptAnswer(attempt, q, selected, correctAnswer));
            }
            attemptDAO.saveAnswers(attempt, answerEntities);
        }

        // (5) Si première réussite : attribuer les XP (RG06) et marquer
        if (isFirstSuccess) {
            // Via UserService : notifications XP/niveau + diffusion classement.
            userService.addXp(managedUser.getId(), xpEarned);
            progressionDAO.markRewardGiven(progression);
        }

        // (6) Marquer l'étape COMPLETED et maj du best_score
        if (success) {
            progressionDAO.markCompleted(progression, score);

            // (7) Débloquer l'étape suivante (RG05)
            progressionDAO.unlockNext(managedChallenge, managedUser);
        }

        return attempt;
    }

    /**
     * Variante simplifiée de recordAttempt pour les jeux qui ne stockent pas
     * le détail question par question (Memory : on n'a qu'un résultat global).
     */
    @Transactional
    public Attempt recordAttemptSimple(User user, Challenge challenge, int score, boolean success) {
        return recordAttempt(user, challenge, score, success, null, null);
    }

    // ------------------------------------------------------------------
    // MÉTHODE UTILITAIRE — charge les bonnes réponses (sans les exposer)
    // ------------------------------------------------------------------

    /**
     * Charge une MAP {id_question -> correct_option} depuis la base.
     * Utilisé par les services de correction (QuizService, LogicService) qui
     * ne doivent PAS recevoir les bonnes réponses via le navigateur (RG02).
     */
    public Map<Long, String> loadCorrectAnswers(Long challengeId) {
        return questionDAO.findCorrectOptions(challengeId).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (String) row[1]));
    }

    /**
     * Charge une MAP {id_question -> points} pour le calcul du score.
     */
    public Map<Long, Integer> loadPoints(Long challengeId) {
        return questionDAO.findCorrectOptions(challengeId).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Integer) row[2]));
    }
}
