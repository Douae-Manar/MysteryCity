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

@Provider
public class CorsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final Set<String> ORIGINES = originesAutorisees();

    // Origines autorisées
    private static Set<String> originesAutorisees() {
        String brut = System.getenv("CORS_ALLOWED_ORIGINS");
        if (brut == null || brut.isBlank()) {
            brut = "http://localhost:3000,http://localhost:5173,http://localhost:4200";
        }
        return Arrays.stream(brut.split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    // Filtre requête CORS
    @Override
    public void filter(ContainerRequestContext request) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            // Répond au preflight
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

    // Filtre réponse CORS
    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        String origine = origine(request);
        if (origine != null) {
            response.getHeaders().putSingle("Access-Control-Allow-Origin", origine);
            response.getHeaders().putSingle("Access-Control-Allow-Credentials", "true");
        }
    }

    // Origine de la requête
    private String origine(ContainerRequestContext request) {
        String origine = request.getHeaderString("Origin");
        if (origine == null || origine.isBlank()) return null;
        return ORIGINES.contains(origine) ? origine : null;
    }
}

