package com.mysterycity.bean;

import com.mysterycity.entity.User;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import jakarta.ws.rs.NotAuthorizedException;
import java.io.Serializable;

/**
 * Bean CDI de portée session pour l'utilisateur connecté.
 * Remplace l'usage manuel de session.setAttribute() et session.getAttribute().
 * Conforme au TP3 - Partie 3.
 * Ne stocke que des champs simples (Serializable) : l'entité User n'est pas
 * conservée en session pour éviter la sérialisation des collections lazy JPA.
 */
@SessionScoped
@Named
public class UtilisateurSession implements Serializable {

    private Long userId;
    private String username;
    private String email;
    private User.UserRole role;
    private boolean connecte;

    /**
     * Connecte un utilisateur.
     * @param user L'utilisateur connecté
     */
    public void connecter(User user) {
        this.userId = user.getId();
        this.username = user.getUsername();
        this.email = user.getEmail();
        this.role = user.getRole();
        this.connecte = true;
    }

    /**
     * Déconnecte l'utilisateur.
     */
    public void deconnecter() {
        this.userId = null;
        this.username = null;
        this.email = null;
        this.role = null;
        this.connecte = false;
    }

    /**
     * Vérifie si un utilisateur est connecté.
     * @return true si connecté
     */
    public boolean estConnecte() {
        return connecte && userId != null;
    }

    /**
     * Retourne un User détaché avec les champs de session (id, username, email, role).
     * Pour l'entité complète, utiliser UserService.getUserById(getIdUtilisateur()).
     * @return Un User sommaire ou null
     */
    public User getUtilisateur() {
        if (!estConnecte()) return null;
        User u = new User();
        u.setId(userId);
        u.setUsername(username);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    /**
     * Retourne l'ID de l'utilisateur connecté.
     * @return L'ID ou null
     */
    public Long getIdUtilisateur() {
        return estConnecte() ? userId : null;
    }

    /**
     * ID de l'utilisateur connecté, ou lève 401 si absent.
     * Helper unique pour les resources REST (remplace les copies
     * "utilisateurConnecte()" dupliquées dans chaque resource).
     */
    public Long exigerUtilisateur() {
        if (!estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    /**
     * Vérifie si l'utilisateur a le rôle ADMIN.
     * @return true si admin
     */
    public boolean estAdmin() {
        return estConnecte() && role == User.UserRole.ADMIN;
    }
}
