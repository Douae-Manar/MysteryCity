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

@ApplicationScoped
public class ClientIA {

    private static final int DELAI_TIMEOUT_MS = 15_000;
    private static final int MAX_PROVIDERS = 4;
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
        // Clés historiques (rétrocompatible)
        ajouterProvider(props, "", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-3.5-flash-lite");
        for (int i = 2; i <= MAX_PROVIDERS; i++) {
            String suffixe = "." + i;
            if (EnvConfig.get(props, "ia.api.url" + suffixe, null) != null
                    || EnvConfig.get(props, "ia.api.key" + suffixe, null) != null) {
                ajouterProvider(props, suffixe, null, null);
            }
        }
    }

    // Ajoute fournisseur API
    private void ajouterProvider(Properties props, String suffixe, String urlDefaut, String modeleDefaut) {
        String url = EnvConfig.get(props, "ia.api.url" + suffixe, urlDefaut);
        String cle = EnvConfig.get(props, "ia.api.key" + suffixe, "");
        String modele = EnvConfig.get(props, "ia.api.model" + suffixe, modeleDefaut);
        if (url != null && !url.isBlank() && !cle.isEmpty()) {
            providers.add(new Provider(url, cle, modele));
        }
    }

    // IA disponible
    public boolean disponible() {
        long maintenant = System.currentTimeMillis();
        for (Provider p : providers) {
            if (maintenant >= p.cooldownJusqua) return true;
        }
        return false;
    }

    // Interroge le modèle IA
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
                if (p.echecsConsecutifs.incrementAndGet() >= ECHECS_MAX) {
                    p.cooldownJusqua = System.currentTimeMillis() + COOLDOWN_MS;
                }
            }
        }
        throw derniereErreur != null ? derniereErreur
                : new IllegalStateException("Aucun provider IA configuré");
    }

    // Appelle le fournisseur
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

    // Extrait le JSON réponse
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

