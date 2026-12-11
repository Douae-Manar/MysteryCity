package com.mysterycity.rest;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import java.io.IOException;

/**
 * Filtre CORS — BK-01 : autorise le frontend React (autre origine) à appeler
 * l'API avec les cookies de session. Répond directement aux preflight OPTIONS.
 */
@Provider
public class CorsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    @Override
    public void filter(ContainerRequestContext request) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            // Preflight CORS : réponse immédiate sans passer par les resources
            request.abortWith(Response.ok()
                    .header("Access-Control-Allow-Origin", origine(request))
                    .header("Access-Control-Allow-Credentials", "true")
                    .header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
                    .header("Access-Control-Allow-Headers", "Content-Type, Authorization")
                    .header("Access-Control-Max-Age", "3600")
                    .build());
        }
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        response.getHeaders().putSingle("Access-Control-Allow-Origin", origine(request));
        response.getHeaders().putSingle("Access-Control-Allow-Credentials", "true");
    }

    /** Origine de l'appelant (reflétée pour permettre les cookies de session). */
    private String origine(ContainerRequestContext request) {
        String origine = request.getHeaderString("Origin");
        return origine != null ? origine : "*";
    }
}
