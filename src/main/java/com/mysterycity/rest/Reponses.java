package com.mysterycity.rest;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

public final class Reponses {

    private Reponses() {
    }

    // 401 non autorisé
    public static Response nonAutorise() {
        return Response.status(Response.Status.UNAUTHORIZED)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("erreur", "non_authentifie")).build();
    }

    // 400 requête invalide
    public static Response erreurBadRequest(String message) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(Map.of("erreur", message)).build();
    }

    // Message d'erreur sûr
    public static String msgErreur(Exception e, String defaut) {
        return e.getMessage() != null ? e.getMessage() : defaut;
    }

    // Champ texte
    public static String texte(Map<String, Object> corps, String cle) {
        Object v = corps != null ? corps.get(cle) : null;
        return v instanceof String s && !s.isBlank() ? s.trim() : null;
    }

    // Champ entier
    public static Integer entier(Map<String, Object> corps, String cle) {
        Object v = corps != null ? corps.get(cle) : null;
        return v instanceof Number n ? n.intValue() : null;
    }

    // Entier obligatoire
    public static int entierObligatoire(Map<String, Object> corps, String cle) {
        Object v = corps != null ? corps.get(cle) : null;
        if (!(v instanceof Number)) {
            throw new BadRequestException(cle + " requis");
        }
        return ((Number) v).intValue();
    }

    // Entier long
    public static Long entierLong(Map<String, Object> corps, String cle) {
        Object v = corps != null ? corps.get(cle) : null;
        return v instanceof Number n ? n.longValue() : null;
    }

    // Champ booléen
    public static Boolean booleen(Map<String, Object> corps, String cle) {
        Object v = corps != null ? corps.get(cle) : null;
        return v instanceof Boolean b ? b : null;
    }
}
