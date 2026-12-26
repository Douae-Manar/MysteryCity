package com.mysterycity.rest;

import com.mysterycity.service.GenerateurQuestionsIA;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

@RequestScoped
@Path("/health")
@Produces(MediaType.APPLICATION_JSON)
public class HealthResource {

    @PersistenceContext(unitName = "mysterycityPU")
    private EntityManager em;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    // Santé de l'API
    @GET
    public Response health() {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", "UP");
        corps.put("database", baseDeDonneesOk() ? "UP" : "DOWN");
        corps.put("ia", generateurIA.disponible() ? "disponible" : "indisponible");
        if ("DOWN".equals(corps.get("database"))) {
            corps.put("status", "DOWN");
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(corps).build();
        }
        return Response.ok(corps).build();
    }

    // Base de données OK
    private boolean baseDeDonneesOk() {
        try {
            em.createQuery("SELECT COUNT(u) FROM User u", Long.class)
                    .getSingleResult();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
