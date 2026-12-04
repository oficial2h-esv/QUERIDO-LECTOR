package com.smartreader.app.settings;

import android.content.Context;
import android.content.SharedPreferences;

/** Preferencias locales de la app. Nunca requiere red ni cuenta. */
public final class AppSettings {
    private static final String FILE = "smartreader_settings";
    private static final String KEY_THEME = "theme";
    private static final String KEY_LANGUAGE = "language";

    private final SharedPreferences prefs;

    private AppSettings(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static AppSettings get(Context context) {
        return new AppSettings(context);
    }

    public ThemeMode getTheme() {
        return ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.DARK.key));
    }

    public void setTheme(ThemeMode mode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply();
    }

    public AppLanguage getLanguage() {
        return AppLanguage.fromKey(prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.key));
    }

    public void setLanguage(AppLanguage language) {
        prefs.edit().putString(KEY_LANGUAGE, language.key).apply();
    }
}
