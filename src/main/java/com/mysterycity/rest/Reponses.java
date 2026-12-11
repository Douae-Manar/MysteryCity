package com.mysterycity.rest;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

/**
 * Fabriques de réponses HTTP partagées par les resources REST.
 * Centralise les réponses d'erreur identiques pour éviter les
 * copies dupliquées dans chaque resource.
 */
public final class Reponses {

    private Reponses() {
    }

    /** 401 JSON {"erreur":"non_authentifie"} — session absente. */
    public static Response nonAutorise() {
        return Response.status(Response.Status.UNAUTHORIZED)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("erreur", "non_authentifie")).build();
    }
}
