package com.mysterycity.bean;

import com.mysterycity.entity.User;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import jakarta.ws.rs.NotAuthorizedException;
import java.io.Serializable;

@SessionScoped
@Named
public class UtilisateurSession implements Serializable {

    private Long userId;
    private String username;
    private String email;
    private User.UserRole role;
    private boolean connecte;

    // Connecte l'utilisateur
    public void connecter(User user) {
        this.userId = user.getId();
        this.username = user.getUsername();
        this.email = user.getEmail();
        this.role = user.getRole();
        this.connecte = true;
    }

    // Déconnecte
    public void deconnecter() {
        this.userId = null;
        this.username = null;
        this.email = null;
        this.role = null;
        this.connecte = false;
    }


    // Connecte
    public boolean estConnecte() {
        return connecte && userId != null;
    }

    // Utilisateur courant
    public User getUtilisateur() {
        if (!estConnecte()) return null;
        User u = new User();
        u.setId(userId);
        u.setUsername(username);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    // ID utilisateur
    public Long getIdUtilisateur() {
        return estConnecte() ? userId : null;
    }

    // Exige utilisateur connecté
    public Long exigerUtilisateur() {
        if (!estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        return userId;
    }

    // Retourne pseudo
    public String getUsername() {
        return username;
    }

    // Retourne email
    public String getEmail() {
        return email;
    }


    // Admin
    public boolean estAdmin() {
        return estConnecte() && role == User.UserRole.ADMIN;
    }
}
