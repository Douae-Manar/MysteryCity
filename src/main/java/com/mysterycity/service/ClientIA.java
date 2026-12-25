package com.mysterycity.service;

import com.mysterycity.config.EnvConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client HTTP mutualisé vers les API IA compatibles OpenAI (Gemini par défaut).
 * Point d'entrée unique pour tous les services IA (questions, bots, indices) :
 * config ia.properties, timeout, parsing JSON, extraction du contenu.
 *
 * Résilience multi-niveaux :
 * - plusieurs providers en chaîne (ia.api.url/key/model puis .2, .3...) :
 *   si le 1er échoue, le suivant prend le relais (ex. Gemini → Grok) ;
 * - circuit breaker par provider : 3 échecs consécutifs → pause 60 s ;
 * - sans aucun provider disponible → disponible() = false et tout retombe
 *   sur le contenu BDD/templates.
 */
@ApplicationScoped
public class ClientIA {

    private static final int DELAI_TIMEOUT_MS = 15_000;
    private static final int MAX_PROVIDERS = 4;
    // Circuit breaker : après 3 échecs consécutifs, le provider est ignoré
    // pendant 60 s — le jeu continue sans attendre les timeouts.
    private static final int ECHECS_MAX = 3;
    private static final long COOLDOWN_MS = 60_000;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(DELAI_TIMEOUT_MS)).build();

    private final List<Provider> providers = new ArrayList<>();

    public ClientIA() {
        Properties props = new Properties();
        try (InputStream is = getClass().getResourceAsStream("/ia.properties")) {
            if (is != null) props.load(is);
        } catch (Exception ignored) {
            // config absente → IA désactivée
        }
        // Provider 1 : clés historiques sans suffixe (rétrocompatible)
        ajouterProvider(props, "", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-3.5-flash-lite");
        // Providers de secours : ia.api.url.2 / ia.api.key.2 / ia.api.model.2
        // (ou variables d'env IA_API_URL_2 / IA_API_KEY_2 / IA_API_MODEL_2), etc.
        for (int i = 2; i <= MAX_PROVIDERS; i++) {
            String suffixe = "." + i;
            if (EnvConfig.get(props, "ia.api.url" + suffixe, null) != null
                    || EnvConfig.get(props, "ia.api.key" + suffixe, null) != null) {
                ajouterProvider(props, suffixe, null, null);
            }
        }
    }

    private void ajouterProvider(Properties props, String suffixe, String urlDefaut, String modeleDefaut) {
        String url = EnvConfig.get(props, "ia.api.url" + suffixe, urlDefaut);
        String cle = EnvConfig.get(props, "ia.api.key" + suffixe, "");
        String modele = EnvConfig.get(props, "ia.api.model" + suffixe, modeleDefaut);
        if (url != null && !url.isBlank() && !cle.isEmpty()) {
            providers.add(new Provider(url, cle, modele));
        }
    }

    /**
     * Vrai si au moins un provider IA est utilisable (clé configurée
     * et hors cooldown après des échecs consécutifs).
     */
    public boolean disponible() {
        long maintenant = System.currentTimeMillis();
        for (Provider p : providers) {
            if (maintenant >= p.cooldownJusqua) return true;
        }
        return false;
    }

    /**
     * Envoie un prompt à l'IA (chaîne de providers en secours) et renvoie
     * le contenu texte brut de la réponse.
     * @param prompt Le prompt complet
     * @param temperature Créativité (0.1 = strict, 0.8 = varié)
     */
    public String demander(String prompt, double temperature) throws Exception {
        Exception derniereErreur = null;
        for (Provider p : providers) {
            if (System.currentTimeMillis() < p.cooldownJusqua) continue; // en pause
            try {
                String contenu = appeler(p, prompt, temperature);
                p.echecsConsecutifs.set(0); // succès → reset du circuit breaker
                return contenu;
            } catch (Exception e) {
                derniereErreur = e;
                // Panne provider : après ECHECS_MAX échecs, cooldown pour ne
                // plus faire attendre les joueurs pendant les timeouts
                if (p.echecsConsecutifs.incrementAndGet() >= ECHECS_MAX) {
                    p.cooldownJusqua = System.currentTimeMillis() + COOLDOWN_MS;
                }
            }
        }
        throw derniereErreur != null ? derniereErreur
                : new IllegalStateException("Aucun provider IA configuré");
    }

    private String appeler(Provider p, String prompt, double temperature) throws Exception {
        String corps = Json.createObjectBuilder()
                .add("model", p.modele)
                .add("temperature", temperature)
                .add("messages", Json.createArrayBuilder()
                        .add(Json.createObjectBuilder()
                                .add("role", "user").add("content", prompt)))
                .build().toString();
        HttpRequest requete = HttpRequest.newBuilder()
                .uri(URI.create(p.url))
                .timeout(Duration.ofMillis(DELAI_TIMEOUT_MS))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + p.cle)
                .POST(HttpRequest.BodyPublishers.ofString(corps, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IllegalStateException("IA " + p.modele + " a répondu " + reponse.statusCode());
        }
        try (JsonReader reader = Json.createReader(new java.io.StringReader(reponse.body()))) {
            JsonObject json = reader.readObject();
            return json.getJsonArray("choices").getJsonObject(0)
                    .getJsonObject("message").getString("content");
        }
    }

    /** Extrait le premier tableau JSON d'une réponse texte (même avec ```json). */
    public JsonArray extraireJson(String contenu) {
        int debut = contenu.indexOf('[');
        int fin = contenu.lastIndexOf(']');
        if (debut < 0 || fin <= debut) return Json.createArrayBuilder().build();
        try (JsonReader reader = Json.createReader(
                new java.io.StringReader(contenu.substring(debut, fin + 1)))) {
            return reader.readArray();
        } catch (Exception e) {
            return Json.createArrayBuilder().build();
        }
    }

    /** Un provider IA : url + clé + modèle, avec son propre circuit breaker. */
    private static final class Provider {
        final String url;
        final String cle;
        final String modele;
        final AtomicInteger echecsConsecutifs = new AtomicInteger();
        volatile long cooldownJusqua = 0;

        Provider(String url, String cle, String modele) {
            this.url = url;
            this.cle = cle;
            this.modele = modele;
        }
    }
}
