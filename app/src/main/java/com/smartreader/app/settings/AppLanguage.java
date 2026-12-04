package com.smartreader.app.settings;

/** Idiomas de la interfaz. SYSTEM usa el idioma del dispositivo. */
public enum AppLanguage {
    SYSTEM("system", null),
    SPANISH("es", "es"),
    ENGLISH("en", "en"),
    PORTUGUESE("pt", "pt");

    public final String key;
    /** Codigo ISO 639-1, o null para seguir al sistema. */
    public final String languageCode;

    AppLanguage(String key, String languageCode) {
        this.key = key;
        this.languageCode = languageCode;
    }

    public static AppLanguage fromKey(String key) {
        for (AppLanguage l : values()) {
            if (l.key.equals(key)) {
                return l;
            }
        }
        return SYSTEM;
    }
}
