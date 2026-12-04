package com.smartreader.app.utils;

import android.content.Context;
import android.content.res.Configuration;

import com.smartreader.app.settings.AppLanguage;
import com.smartreader.app.settings.AppSettings;

import java.util.Locale;

/** Aplica el idioma elegido por el usuario (API 17+: createConfigurationContext). */
public final class LocaleHelper {
    private LocaleHelper() {
    }

    public static Context wrap(Context base) {
        AppLanguage language = AppSettings.get(base).getLanguage();
        if (language.languageCode == null) {
            return base;
        }
        Configuration config = new Configuration(base.getResources().getConfiguration());
        Locale locale = new Locale(language.languageCode);
        Locale.setDefault(locale);
        config.setLocale(locale);
        return base.createConfigurationContext(config);
    }
}
