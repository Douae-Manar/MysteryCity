package com.mysterycity.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import java.util.HashSet;
import java.util.Set;

/**
 * Classe d'application JAX-RS qui configure les endpoints REST.
 * @ApplicationPath définit le chemin de base pour toutes les API REST.
 * Toutes les API seront accessibles sous /api/*
 */
@ApplicationPath("/api")
public class JaxRsApplication extends Application {

    @Override
    public Set<Class<?>> getClasses() {
        Set<Class<?>> classes = new HashSet<>();
        // Enregistre tous les endpoints REST
        classes.add(UserResource.class);
        classes.add(AuthResource.class);
        classes.add(GoogleAuthResource.class);
        classes.add(ProfilResource.class);
        classes.add(AttemptResource.class);
        classes.add(NotificationResource.class);
        classes.add(FeedbackResource.class);
        classes.add(AdminResource.class);
        classes.add(LeaderboardResource.class);
        classes.add(CityResource.class);
        classes.add(SoloResource.class);
        classes.add(SettingsResource.class);
        classes.add(AccountResource.class);
        classes.add(SalleResource.class);
        classes.add(HealthResource.class);
        classes.add(CorsFilter.class);
        classes.add(ApiExceptionMapper.class);
        return classes;
    }
}
