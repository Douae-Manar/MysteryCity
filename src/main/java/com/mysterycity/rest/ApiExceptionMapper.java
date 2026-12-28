package com.mysterycity.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<RuntimeException> {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class.getName());

    @Inject
    private com.mysterycity.service.AlerteSystemeService alerteSysteme;

    // Mappe exception en réponse
    @Override
    public Response toResponse(RuntimeException e) {
        if (e instanceof WebApplicationException wae) {
            return wae.getResponse();
        }
        int status;
        if (e instanceof IllegalArgumentException) {
            status = Response.Status.BAD_REQUEST.getStatusCode();
        } else if (e instanceof IllegalStateException) {
            status = Response.Status.CONFLICT.getStatusCode();
        } else {
            status = Response.Status.INTERNAL_SERVER_ERROR.getStatusCode();
        }
        String message = status == 500 ? "erreur_interne" : e.getMessage();
        if (status == 500) {
            LOG.log(Level.SEVERE, "Erreur REST interne", e);
            alerteSysteme.signalerErreur("api_500",
                    "Erreur interne API : " + e.getClass().getSimpleName());
        }
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("erreur", message != null ? message : "erreur"))
                .build();
    }
}
