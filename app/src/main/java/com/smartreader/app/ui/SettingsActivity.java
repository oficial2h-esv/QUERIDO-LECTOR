package com.smartreader.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.RadioGroup;

import com.smartreader.app.R;
import com.smartreader.app.settings.AppLanguage;
import com.smartreader.app.settings.AppSettings;
import com.smartreader.app.settings.ThemeMode;

/** Ajustes funcionales de la Fase 1: tema e idioma, guardados localmente. */
public class SettingsActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        setupHeader(R.string.screen_settings, true);

        final AppSettings settings = AppSettings.get(this);
        RadioGroup themes = (RadioGroup) findViewById(R.id.group_theme);
        RadioGroup langs = (RadioGroup) findViewById(R.id.group_language);

        switch (settings.getTheme()) {
            case LIGHT: themes.check(R.id.theme_light); break;
            case SEPIA: themes.check(R.id.theme_sepia); break;
            default: themes.check(R.id.theme_dark); break;
        }
        switch (settings.getLanguage()) {
            case SPANISH: langs.check(R.id.lang_es); break;
            case ENGLISH: langs.check(R.id.lang_en); break;
            case PORTUGUESE: langs.check(R.id.lang_pt); break;
            default: langs.check(R.id.lang_system); break;
        }

        themes.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int id) {
                ThemeMode mode = id == R.id.theme_light ? ThemeMode.LIGHT
                        : id == R.id.theme_sepia ? ThemeMode.SEPIA : ThemeMode.DARK;
                if (mode != settings.getTheme()) {
                    settings.setTheme(mode);
                    restartApp();
                }
            }
        });
        langs.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int id) {
                AppLanguage lang = id == R.id.lang_es ? AppLanguage.SPANISH
                        : id == R.id.lang_en ? AppLanguage.ENGLISH
                        : id == R.id.lang_pt ? AppLanguage.PORTUGUESE : AppLanguage.SYSTEM;
                if (lang != settings.getLanguage()) {
                    settings.setLanguage(lang);
                    restartApp();
                }
            }
        });
    }

    /** Reabre Inicio y Ajustes para aplicar tema/idioma. */
    private void restartApp() {
        Intent home = new Intent(this, HomeActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent self = new Intent(this, SettingsActivity.class);
        startActivities(new Intent[]{home, self});
        finish();
    }
}
