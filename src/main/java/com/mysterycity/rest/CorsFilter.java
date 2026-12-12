package com.mysterycity.rest;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Filtre CORS — BK-01 : autorise le frontend React (autre origine) à appeler
 * l'API avec les cookies de session. Répond directement aux preflight OPTIONS.
 * Les origines autorisées sont whitelistées via la variable d'environnement
 * CORS_ALLOWED_ORIGINES (séparées par des virgules) — défaut : localhost.
 * Une origine non listée ne reçoit pas de header ACAO → le navigateur bloque.
 */
@Provider
public class CorsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final Set<String> ORIGINES = originesAutorisees();

    private static Set<String> originesAutorisees() {
        String brut = System.getenv("CORS_ALLOWED_ORIGINS");
        if (brut == null || brut.isBlank()) {
            brut = "http://localhost:3000,http://localhost:5173,http://localhost:4200";
        }
        return Arrays.stream(brut.split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void filter(ContainerRequestContext request) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            // Preflight CORS : réponse immédiate sans passer par les resources
            Response.ResponseBuilder rb = Response.ok()
                    .header("Access-Control-Allow-Credentials", "true")
                    .header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
                    .header("Access-Control-Allow-Headers", "Content-Type, Authorization")
                    .header("Access-Control-Max-Age", "3600");
            String origine = origine(request);
            if (origine != null) rb.header("Access-Control-Allow-Origin", origine);
            request.abortWith(rb.build());
        }
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        String origine = origine(request);
        if (origine != null) {
            response.getHeaders().putSingle("Access-Control-Allow-Origin", origine);
            response.getHeaders().putSingle("Access-Control-Allow-Credentials", "true");
        }
    }

    /** Origine autorisée à refléter, ou null si absente/refusée (pas d'ACAO). */
    private String origine(ContainerRequestContext request) {
        String origine = request.getHeaderString("Origin");
        // Pas d'Origin = client non-navigateur : inutile d'émettre ACAO
        // ("*" combiné à Allow-Credentials serait de toute façon invalide).
        if (origine == null || origine.isBlank()) return null;
        return ORIGINES.contains(origine) ? origine : null;
    }
}
