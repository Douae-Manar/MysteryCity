package com.mysterycity.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import java.util.HashSet;
import java.util.Set;

/**
 * ============================================================================
 * RestApplication — Point d'entrée de l'API REST (JAX-RS).
 * ============================================================================
 * Référence cours Partie 6 (JAX-RS) — section "Premier service REST".
 *
 * @ApplicationPath("/api") : toutes les ressources JAX-RS seront servies sous
 *   le préfixe /api. Exemple : une ressource @Path("/leaderboard") sera
 *   accessible à l'URL http://localhost:8080/mysterycity/api/leaderboard.
 *
 * On étend jakarta.ws.rs.core.Application : c'est suffisant pour activer
 * JAX-RS. Pas besoin de web.xml.
 *
 * Bonus du projet : montre la maîtrise du cours Partie 6 (JAX-RS) en plus
 * du MVC Servlet/JSP. Permetrait à terme de réutiliser le classement depuis
 * une app mobile ou une autre page web (voir cahier §17 — perspectives).
 * ============================================================================
 */
@ApplicationPath("/api")
public class RestApplication extends Application {

    /**
     * Enregistrement explicite de toutes les ressources REST pour WildFly.
     * Le scan automatique ne fonctionne pas toujours, donc on liste toutes
     * les classes @Path ici.
     */
    @Override
    public Set<Class<?>> getClasses() {
        Set<Class<?>> classes = new HashSet<>();
        classes.add(LeaderboardResource.class);
        classes.add(AuthResource.class);
        return classes;
    }
}
