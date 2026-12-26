package com.mysterycity.dao;

import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * QuestionDAO — Accès aux questions des défis.
 * ============================================================================
 * RESPONSABILITÉ (document de répartition, section 3.3 — tâche 1) :
 *   - Le Membre 2 (moi) écrit les LECTURES :
 *       * findByChallengeId         : pour afficher les questions au joueur
 *                                     SANS la bonne réponse (RG02).
 *       * findCorrectOptions        : pour que le serveur corrige (jamais
 *                                     envoyé au navigateur).
 *   - Le Membre 1 ajoutera les ÉCRITURES (create, update, delete) pour l'admin.
 *
 * SÉCURITÉ — RG02 (cahier des charges) :
 *   On expose DEUX méthodes distinctes :
 *     1) findByChallengeId     → ne sélectionne QUE les colonnes publiques
 *        (id, text, options). On utilise un SELECT NEW DTO ou un constructeur
 *        partiel pour ne jamais charger correctOption dans la vue.
 *     2) findCorrectOptions    → charge correctOption, mais utilisée
 *        UNIQUEMENT dans le service côté serveur pour la correction.
 *
 *   En JPQL, faire "SELECT q FROM Question q WHERE q.challenge.id = :cid"
 *   chargerait aussi correctOption. On utilise donc un SELECT NEW
 *   com.mysterycity.entity.Question(...) partiel via un constructeur qui ne
 *   fixe PAS correctOption.
 * ============================================================================
 */
@ApplicationScoped
public class QuestionDAO extends GenericDAO<Question> {

    public QuestionDAO() {
        super(Question.class);
    }

    /**
     * Constructeur partiel : on utilise un SELECT NEW pour ne charger que
     * les colonnes publiques. La classe Question a un constructeur 4-args
     * (text, optionA..D) qu'on va invoquer ici.
     *
     * Remarque : JPQL "SELECT NEW" exige un constructeur correspondant. On
     * l'a ajouté à la classe Question.
     */
    /**
     * Renvoie les questions d'un défi, SANS la bonne réponse.
     * Utilisé par QuizServlet/LogicServlet pour afficher les questions.
     *
     * Approche : on charge les entités complètes puis on construit des copies
     * détachées (new Question) SANS copier correctOption. Ainsi :
     *   - RG02 respectée (la JSP ne voit jamais la bonne réponse),
     *   - aucune entité managée n'est modifiée (pas de risque d'UPDATE parasite).
     */
    public List<Question> findByChallengeId(Long challengeId) {
        List<Question> managed = em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true ORDER BY q.id ASC",
                Question.class)
                .setParameter("cid", challengeId)
                .getResultList();

        // IMPORTANT — on ne modifie JAMAIS les entités managées renvoyées par JPA.
        // Faire q.setCorrectOption(null) sur un objet attaché risquerait de
        // déclencher un UPDATE en base au prochain flush (Hibernate Dirty
        // Checking). À la place, on construit des copies "vue" détachées dont
        // correctOption reste null par construction : RG02 est respectée sans
        // aucun risque d'effet de bord sur la persistance.
        List<Question> views = new ArrayList<>(managed.size());
        for (Question q : managed) {
            Question v = new Question();
            v.setId(q.getId());
            // On ne copie PAS correctOption (volontairement).
            v.setQuestionText(q.getQuestionText());
            v.setOptionA(q.getOptionA());
            v.setOptionB(q.getOptionB());
            v.setOptionC(q.getOptionC());
            v.setOptionD(q.getOptionD());
            v.setPoints(q.getPoints());
            views.add(v);
        }
        return views;
    }

    /**
     * Renvoie une MAP {id_question -> correct_option} pour un défi.
     * Utilisé UNIQUEMENT par les services de correction (QuizService,
     * LogicService), côté serveur. Jamais envoyé au navigateur.
     *
     * On renvoie une List au lieu d'un Map car JPQL renvoie des tuples.
     */
    public List<Object[]> findCorrectOptions(Long challengeId) {
        return em.createQuery(
                "SELECT q.id, q.correctOption, q.points FROM Question q " +
                "WHERE q.challenge.id = :cid ORDER BY q.id ASC", Object[].class)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    /**
     * Compte le nombre de questions d'un défi (utile pour vérifier qu'un
     * défi a bien 5 questions avant de le lancer).
     */
    public long countByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid", Long.class)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    /** Questions actives d'un défi — garde-fou admin (minimum 5 pour jouer). */
    public long countActiveByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid AND q.active = true", Long.class)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    // ==================================================================
    // ÉCRITURES (CRUD admin) — create/update/findById hérités de GenericDAO.
    // ==================================================================
    public void delete(Long id) { findById(id).ifPresent(em::remove); }

    /** Soft delete admin : désactive sans effacer l'historique des attempts. */
    public void setActive(Long id, boolean active) {
        findById(id).ifPresent(q -> { q.setActive(active); update(q); });
    }

    /** Questions actives (celles servies en secours quand l'IA est KO). */
    public long countActives() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.active = true", Long.class)
                .getSingleResult();
    }

    /** Questions inactives (en attente de modération ou mises de côté). */
    public long countInactives() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.active = false", Long.class)
                .getSingleResult();
    }

    /** Vraie file de modération : inactives IA jamais jouées. */
    public long countEnAttenteModeration() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.active = false "
                + "AND q.origine = :o AND q.id NOT IN "
                + "(SELECT aa.question.id FROM AttemptAnswer aa)", Long.class)
                .setParameter("o", Question.Origine.GENEREE_IA)
                .getSingleResult();
    }

    /** Questions persistées via la génération IA admin (origine GENEREE_IA). */
    public long countGenereesIA() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.origine = :o",
                Long.class)
                .setParameter("o", Question.Origine.GENEREE_IA)
                .getSingleResult();
    }

    /**
     * Stock de secours d'un défi (et optionnellement d'une catégorie) :
     * questions ACTIVES + questions inactives jamais jouées (en attente
     * de modération). Les inactives déjà répondues sont de l'historique,
     * pas de la réserve — sinon le stock gonflerait sans fin.
     */
    public long compterReserve(Long challengeId, Question.QuestionCategory cat) {
        StringBuilder jpql = new StringBuilder(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid "
                + "AND (q.active = true OR q.id NOT IN "
                + "(SELECT aa.question.id FROM AttemptAnswer aa))");
        if (cat != null) jpql.append(" AND q.category = :cat");
        var query = em.createQuery(jpql.toString(), Long.class)
                .setParameter("cid", challengeId);
        if (cat != null) query.setParameter("cat", cat);
        return query.getSingleResult();
    }

    /** Vrai si la question a déjà été répondue dans une tentative. */
    public boolean estReferencee(Long questionId) {
        Long n = em.createQuery(
                "SELECT COUNT(aa) FROM AttemptAnswer aa WHERE aa.question.id = :qid", Long.class)
                .setParameter("qid", questionId)
                .getSingleResult();
        return n != null && n > 0;
    }

    /**
     * Suppression PHYSIQUE des questions inactives jamais utilisées en
     * partie (questions IA générées puis écartées). Les questions
     * référencées par des AttemptAnswer sont conservées (intégrité FK).
     * @return nombre de questions réellement supprimées
     */
    public int purgerInactivesNonReferencees() {
        return em.createQuery(
                "DELETE FROM Question q WHERE q.active = false " +
                "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa)")
                .executeUpdate();
    }

    /**
     * Auto-nettoyage après génération IA : conserve au plus {@code max}
     * questions inactives non référencées par défi (les plus récentes,
     * en attente de modération) et supprime les anciennes. Les questions
     * déjà jouées (référencées par AttemptAnswer) sont toujours conservées.
     * @return nombre de questions supprimées
     */
    public int purgerAnciennesInactives(Long challengeId, int max) {
        return purgerAnciennesInactives(challengeId, null, max);
    }

    /**
     * Variante par catégorie : la réserve de chaque catégorie est
     * indépendante — générer SCIENCES ne doit pas purger les CULTURE
     * en attente de modération.
     */
    public int purgerAnciennesInactives(Long challengeId,
                                        Question.QuestionCategory cat, int max) {
        String filtreCat = cat != null ? " AND q.category = :cat" : "";
        var select = em.createQuery(
                "SELECT q.id FROM Question q WHERE q.challenge.id = :cid " +
                "AND q.active = false " + filtreCat + " " +
                "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa) " +
                "ORDER BY q.id DESC", Long.class)
                .setParameter("cid", challengeId);
        if (cat != null) select.setParameter("cat", cat);
        List<Long> aConserver = select.setMaxResults(max).getResultList();
        String jpql = "DELETE FROM Question q WHERE q.challenge.id = :cid " +
                "AND q.active = false " + filtreCat + " " +
                "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa)" +
                (aConserver.isEmpty() ? "" : " AND q.id NOT IN :ids");
        var delete = em.createQuery(jpql).setParameter("cid", challengeId);
        if (cat != null) delete.setParameter("cat", cat);
        if (!aConserver.isEmpty()) delete.setParameter("ids", aConserver);
        return delete.executeUpdate();
    }

    /**
     * Liste filtrée pour l'admin. {@code enAttente=true} = VRAIE file de
     * modération : inactives, générées par IA et jamais jouées — les
     * questions jouées (active=false par design M6) n'y apparaissent pas.
     */
    public List<Question> findByFilters(Question.QuestionCategory category, Boolean active,
                                        Boolean enAttente) {
        StringBuilder jpql = new StringBuilder("SELECT q FROM Question q WHERE 1=1");
        if (category != null) jpql.append(" AND q.category = :cat");
        if (Boolean.TRUE.equals(enAttente)) {
            jpql.append(" AND q.active = false AND q.origine = :orig "
                    + "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa)");
        } else if (active != null) {
            jpql.append(" AND q.active = :act");
        }
        jpql.append(" ORDER BY q.id DESC");
        var query = em.createQuery(jpql.toString(), Question.class);
        if (category != null) query.setParameter("cat", category);
        if (Boolean.TRUE.equals(enAttente)) {
            query.setParameter("orig", Question.Origine.GENEREE_IA);
        } else if (active != null) {
            query.setParameter("act", active);
        }
        return query.getResultList();
    }

    /** Toutes les questions d'un défi, triées par ordre. */
    public List<Question> findByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true ORDER BY q.sortOrder ASC",
                Question.class)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    public List<String> findQuestionTextsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT q.questionText FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.challenge.id = :challengeId",
                String.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    public List<Long> findQuestionIdsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT q.id FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.challenge.id = :challengeId",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    public List<Question> findShuffledByChallengeExcluding(Long challengeId, List<Long> excludeIds) {
        // Mélange en Java : ORDER BY RANDOM() est refusé par la conformité
        // JPA stricte de onHibernate (StrictJpaComplianceViolation).
        List<Question> questions = em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true AND q.id NOT IN :excludeIds",
                Question.class)
                .setParameter("cid", challengeId)
                .setParameter("excludeIds", excludeIds)
                .getResultList();
        java.util.Collections.shuffle(questions);
        return questions;
    }

    public List<String> findQuestionTextsAlreadySeen(Long userId, com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT q.questionText FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.category = :category",
                String.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    public List<Long> findQuestionIdsAlreadySeen(Long userId, com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT q.id FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.category = :category",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    public List<Question> findRandomByCategoryExcluding(com.mysterycity.entity.Question.QuestionCategory category, Long userId, List<Long> excludeIds) {
        return findRandomByCategoryExcluding(category, userId, excludeIds, null);
    }

    /**
     * Tirage QCM d'une catégorie, restreint au défi passé quand
     * {@code challengeId} est fourni : sans ce filtre, des questions
     * d'un autre défi (ex. énigmes QCM du défi ENIGME) seraient piochées
     * puis rejetées au submit (« question n'appartient pas à ce défi »).
     */
    public List<Question> findRandomByCategoryExcluding(com.mysterycity.entity.Question.QuestionCategory category, Long userId, List<Long> excludeIds, Long challengeId) {
        // Mélange en Java : ORDER BY RANDOM() est refusé par la conformité
        // JPA stricte de onHibernate (StrictJpaComplianceViolation).
        // QCM uniquement : les énigmes (options toutes "-") partagent parfois
        // la même catégorie et feraient échouer la tentative au submit.
        String requete = "SELECT q FROM Question q WHERE q.category = :category AND q.active = true " +
                "AND q.id NOT IN :excludeIds " +
                "AND (q.optionA <> '-' OR q.optionB <> '-' OR q.optionC <> '-' OR q.optionD <> '-')" +
                (challengeId != null ? " AND q.challenge.id = :challengeId" : "");
        var query = em.createQuery(requete, Question.class)
                .setParameter("category", category)
                .setParameter("excludeIds", excludeIds);
        if (challengeId != null) query.setParameter("challengeId", challengeId);
        List<Question> questions = query.getResultList();
        java.util.Collections.shuffle(questions);
        return questions.size() > 10 ? questions.subList(0, 10) : questions;
    }

    public List<Question> findByCategoryAndActive(com.mysterycity.entity.Question.QuestionCategory category) {
        return findByCategoryAndActive(category, null);
    }

    public List<Question> findByCategoryAndActive(com.mysterycity.entity.Question.QuestionCategory category, Long challengeId) {
        String requete = "SELECT q FROM Question q WHERE q.category = :category AND q.active = true " +
                "AND (q.optionA <> '-' OR q.optionB <> '-' OR q.optionC <> '-' OR q.optionD <> '-')" +
                (challengeId != null ? " AND q.challenge.id = :challengeId" : "") +
                " ORDER BY q.sortOrder ASC";
        var query = em.createQuery(requete, Question.class)
                .setParameter("category", category);
        if (challengeId != null) query.setParameter("challengeId", challengeId);
        return query.getResultList();
    }
}
