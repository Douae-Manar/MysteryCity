package com.mysterycity.config;

import java.util.Properties;

/**
 * Configuration externalisable : une variable d'environnement dont le nom
 * est la clé de propriété en majuscules (points → underscores) a priorité
 * sur la valeur du fichier .properties. Permet de déployer sans les fichiers
 * de config locaux (gitignorés) : ex. IA_API_KEY, GOOGLE_CLIENT_SECRET.
 */
public final class EnvConfig {

    private EnvConfig() {
    }

    /**
     * Valeur effective d'une clé : variable d'environnement d'abord,
     * sinon la propriété du fichier, sinon le défaut fourni.
     * @param props Propriétés chargées (peut être null)
     * @param cle Clé en notation properties, ex. "ia.api.key.2"
     * @param defaut Valeur si rien n'est configuré
     */
    public static String get(Properties props, String cle, String defaut) {
        String env = System.getenv(cle.toUpperCase(java.util.Locale.ROOT)
                .replace('.', '_'));
        if (env != null && !env.isBlank()) return env.trim();
        // Propriété système JVM en second (ex. <system-property name="app.env"/>
        // dans standalone.xml) — utile quand la variable d'env n'est pas
        // disponible sur l'hôte.
        String prop = System.getProperty(cle);
        if (prop != null && !prop.isBlank()) return prop.trim();
        if (props != null) {
            String v = props.getProperty(cle);
            if (v != null && !v.isBlank()) return v.trim();
        }
        return defaut;
    }
}
