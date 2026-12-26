package com.mysterycity.config;

import java.util.Properties;

public final class EnvConfig {

    private EnvConfig() {
    }

    // Lit propriété ou défaut
    public static String get(Properties props, String cle, String defaut) {
        String env = System.getenv(cle.toUpperCase(java.util.Locale.ROOT)
                .replace('.', '_'));
        if (env != null && !env.isBlank()) return env.trim();

        String prop = System.getProperty(cle);
        if (prop != null && !prop.isBlank()) return prop.trim();
        if (props != null) {
            String v = props.getProperty(cle);
            if (v != null && !v.isBlank()) return v.trim();
        }
        return defaut;
    }
}
