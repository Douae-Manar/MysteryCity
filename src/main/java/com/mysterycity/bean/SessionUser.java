package com.mysterycity.bean;

import com.mysterycity.entity.User;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ============================================================================
 * SessionUser — DTO Serializable de l'utilisateur connecté en session HTTP.
 * ============================================================================
 * L'entité JPA {@link User} ne peut PAS être stockée dans la session :
 *   - ses collections lazy (progressions, attempts, ...) ne sont pas
 *     sérialisables => NotSerializableException en cluster/passivation ;
 *   - elle exposerait le hash du mot de passe à tout le monde qui lit
 *     l'attribut de session.
 *
 * Ce DTO ne contient QUE des champs scalaires sûrs (pas de password,
 * providerId, googleId, facebookId). Il est Serializable => compatible
 * avec le clustering de sessions WildFly/Infinispan (web.xml <distributable/>)
 * et la réplication de session entre nœuds.
 *
 * Les getters portent les MÊMES noms que ceux de User pour que les JSP
 * (${sessionScope.loggedUser.username}, ${user.rankTitle}, ...) et le code
 * existant continuent de fonctionner sans modification.
 * ============================================================================
 */
public class SessionUser implements Serializable {

    /** Nom de l'attribut de session HTTP contenant l'utilisateur connecté. */
    public static final String SESSION_ATTRIBUTE = "loggedUser";

    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;
    private String email;
    private User.UserRole role;
    private Boolean active;
    private Integer totalXp;
    private Integer level;
    private String provider;
    private Boolean lightMode;
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;
    private Integer completedChallenges;
    private Integer totalAttempts;
    private Integer correctAnswers;
    private Integer currentStreak;
    private Integer maxStreak;

    public SessionUser() { }

    /** Copie les champs scalaires sûrs d'une entité User managée/détachée. */
    public static SessionUser from(User u) {
        if (u == null) return null;
        SessionUser s = new SessionUser();
        s.id = u.getId();
        s.username = u.getUsername();
        s.email = u.getEmail();
        s.role = u.getRole();
        s.active = u.getActive();
        s.totalXp = u.getTotalXp();
        s.level = u.getLevel();
        s.provider = u.getProvider();
        s.lightMode = u.getLightMode();
        s.createdAt = u.getCreatedAt();
        s.lastLogin = u.getLastLogin();
        s.completedChallenges = u.getCompletedChallenges();
        s.totalAttempts = u.getTotalAttempts();
        s.correctAnswers = u.getCorrectAnswers();
        s.currentStreak = u.getCurrentStreak();
        s.maxStreak = u.getMaxStreak();
        return s;
    }

    /**
     * Reconstruit une coquille User transitoire (non persistée) pour les
     * appelants historiques qui attendent une entité User. Tous les services
     * n'utilisent que getId() et rechargent l'entité managée en base — la
     * coquille ne doit JAMAIS être re-persistée ni remise en session.
     */
    public User toUser() {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(active);
        u.setTotalXp(totalXp);
        u.setLevel(level);
        u.setProvider(provider);
        u.setLightMode(lightMode);
        u.setCreatedAt(createdAt);
        u.setLastLogin(lastLogin);
        u.setCompletedChallenges(completedChallenges);
        u.setTotalAttempts(totalAttempts);
        u.setCorrectAnswers(correctAnswers);
        u.setCurrentStreak(currentStreak);
        u.setMaxStreak(maxStreak);
        return u;
    }

    // --- Getters (mêmes noms que User pour compatibilité JSP/EL) ---

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public User.UserRole getRole() { return role; }
    public Boolean getActive() { return active; }
    public Integer getTotalXp() { return totalXp; }
    public Integer getLevel() { return level; }
    public String getProvider() { return provider; }
    public Boolean getLightMode() { return lightMode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastLogin() { return lastLogin; }
    public Integer getCompletedChallenges() { return completedChallenges; }
    public Integer getTotalAttempts() { return totalAttempts; }
    public Integer getCorrectAnswers() { return correctAnswers; }
    public Integer getCurrentStreak() { return currentStreak; }
    public Integer getMaxStreak() { return maxStreak; }

    /** Même règle que User.isAdmin() — utilisé par les JSP (${user.admin}). */
    public boolean isAdmin() {
        return role == User.UserRole.ADMIN;
    }

    /** Même calcul que User.getRankTitle() — titre dérivé du niveau. */
    public String getRankTitle() {
        if (isAdmin()) return "Grand Archiviste";
        return switch (level != null ? level : 1) {
            case 5 -> "Légende Céleste";
            case 4 -> "Grand Alchimiste";
            case 3 -> "Traqueur des Bois";
            case 2 -> "Initié des Savoirs";
            default -> "Novice Explorateur";
        };
    }
}
