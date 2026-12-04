package com.smartreader.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;

import com.smartreader.app.speech.SpeechController;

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

        findViewById(R.id.settings_voice).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openVoiceSettings(settings);
            }
        });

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

    private SpeechController voiceTts;
    private boolean voiceOpening;

    private void openVoiceSettings(final AppSettings settings) {
        if (voiceOpening) {
            return;
        }
        voiceOpening = true;
        if (voiceTts != null) {
            voiceTts.shutdown();
        }
        voiceTts = new SpeechController(this, new SpeechController.Listener() {
            @Override
            public void onReady(boolean ok) {
                voiceOpening = false;
                if (isFinishing()) {
                    return;
                }
                if (!ok) {
                    android.widget.Toast.makeText(SettingsActivity.this, R.string.speech_no_engine,
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                String l = settings.getSpeechLanguage();
                voiceTts.setLanguage(l.length() == 0 ? java.util.Locale.getDefault().getLanguage() : l);
                VoiceSettingsDialog.show(SettingsActivity.this, voiceTts, settings,
                        java.util.Locale.getDefault().getLanguage(), null);
            }

            @Override
            public void onSentence(int start, int end) {
            }

            @Override
            public void onWord(int start, int end) {
            }

            @Override
            public void onFinished() {
            }

            @Override
            public void onStateChanged(boolean speaking) {
            }
        });
        voiceTts.init(settings.getSpeechEngine());
    }

    @Override
    protected void onDestroy() {
        if (voiceTts != null) {
            voiceTts.shutdown();
        }
        super.onDestroy();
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
