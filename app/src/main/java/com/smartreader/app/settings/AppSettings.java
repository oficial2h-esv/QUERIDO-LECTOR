package com.smartreader.app.settings;

import android.content.Context;
import android.content.SharedPreferences;

/** Preferencias locales de la app. Nunca requiere red ni cuenta. */
public final class AppSettings {
    private static final String FILE = "smartreader_settings";
    private static final String KEY_THEME = "theme";
    private static final String KEY_LANGUAGE = "language";

    private static final String KEY_READER_FONT = "reader_font_sp";
    private static final String KEY_READER_SPACING = "reader_line_spacing";
    private static final String KEY_READER_CONTRAST = "reader_contrast";
    private static final String KEY_READER_THEME = "reader_theme";

    public static final int READER_FONT_MIN = 12;
    public static final int READER_FONT_MAX = 40;
    public static final int READER_SPACING_MIN = 100;
    public static final int READER_SPACING_MAX = 220;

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

    // ---- ajustes del lector ----

    public int getReaderFontSp() {
        return clamp(prefs.getInt(KEY_READER_FONT, 20), READER_FONT_MIN, READER_FONT_MAX);
    }

    public void setReaderFontSp(int sp) {
        prefs.edit().putInt(KEY_READER_FONT, clamp(sp, READER_FONT_MIN, READER_FONT_MAX)).apply();
    }

    /** Interlineado en porcentaje (100 = normal). */
    public int getReaderLineSpacing() {
        return clamp(prefs.getInt(KEY_READER_SPACING, 140), READER_SPACING_MIN, READER_SPACING_MAX);
    }

    public void setReaderLineSpacing(int percent) {
        prefs.edit().putInt(KEY_READER_SPACING, clamp(percent, READER_SPACING_MIN, READER_SPACING_MAX)).apply();
    }

    /** Contraste del texto, 0-100. */
    public int getReaderContrast() {
        return clamp(prefs.getInt(KEY_READER_CONTRAST, 50), 0, 100);
    }

    public void setReaderContrast(int value) {
        prefs.edit().putInt(KEY_READER_CONTRAST, clamp(value, 0, 100)).apply();
    }

    /** Tema del lector; por defecto el mismo que la app. */
    public ThemeMode getReaderTheme() {
        return ThemeMode.fromKey(prefs.getString(KEY_READER_THEME, getTheme().key));
    }

    public void setReaderTheme(ThemeMode mode) {
        prefs.edit().putString(KEY_READER_THEME, mode.key).apply();
    }

    // ---- modo Focus ----

    public static final int FOCUS_WPM_MIN = 60;
    public static final int FOCUS_WPM_MAX = 600;

    /** Cuanto se atenua el texto fuera de la linea actual, 0-100. */
    public int getFocusDim() {
        return clamp(prefs.getInt("focus_dim", 75), 0, 95);
    }

    public void setFocusDim(int v) {
        prefs.edit().putInt("focus_dim", clamp(v, 0, 95)).apply();
    }

    public boolean getReaderItalic() {
        return prefs.getBoolean("reader_italic", false);
    }

    public void setReaderItalic(boolean v) {
        prefs.edit().putBoolean("reader_italic", v).apply();
    }

    public boolean getFocusBold() {
        return prefs.getBoolean("focus_bold", true);
    }

    public void setFocusBold(boolean v) {
        prefs.edit().putBoolean("focus_bold", v).apply();
    }

    /** Espacio extra entre palabras en porcentaje del ancho de un espacio (0-150). */
    public int getFocusWordSpacing() {
        return clamp(prefs.getInt("focus_word_spacing", 40), 0, 150);
    }

    public void setFocusWordSpacing(int v) {
        prefs.edit().putInt("focus_word_spacing", clamp(v, 0, 150)).apply();
    }

    public int getFocusLineSpacing() {
        return clamp(prefs.getInt("focus_line_spacing", 180), READER_SPACING_MIN, READER_SPACING_MAX + 40);
    }

    public void setFocusLineSpacing(int v) {
        prefs.edit().putInt("focus_line_spacing", clamp(v, READER_SPACING_MIN, READER_SPACING_MAX + 40)).apply();
    }

    /** Velocidad del avance automatico en palabras por minuto. */
    public int getFocusWpm() {
        return clamp(prefs.getInt("focus_wpm", 180), FOCUS_WPM_MIN, FOCUS_WPM_MAX);
    }

    public void setFocusWpm(int v) {
        prefs.edit().putInt("focus_wpm", clamp(v, FOCUS_WPM_MIN, FOCUS_WPM_MAX)).apply();
    }

    public boolean getFocusHideUi() {
        return prefs.getBoolean("focus_hide_ui", true);
    }

    public void setFocusHideUi(boolean v) {
        prefs.edit().putBoolean("focus_hide_ui", v).apply();
    }

    // ---- Read Me (voz) ----

    /** Velocidad de la voz en porcentaje (100 = normal). */
    public int getSpeechRate() {
        return clamp(prefs.getInt("speech_rate", 100), 40, 250);
    }

    public void setSpeechRate(int v) {
        prefs.edit().putInt("speech_rate", clamp(v, 40, 250)).apply();
    }

    /** Idioma de la voz (es, en, pt) o cadena vacia para usar el del libro. */
    public int getSpeechPitch() {
        return clamp(prefs.getInt("speech_pitch", 100), 50, 200);
    }

    public void setSpeechPitch(int v) {
        prefs.edit().putInt("speech_pitch", clamp(v, 50, 200)).apply();
    }

    /** Intensidad de las pausas literarias (0-200, 100 = normal). */
    public int getSpeechPause() {
        return clamp(prefs.getInt("speech_pause", 100), 0, 200);
    }

    public void setSpeechPause(int v) {
        prefs.edit().putInt("speech_pause", clamp(v, 0, 200)).apply();
    }

    /** Filtro de genero de voz: "" (todas), "female" o "male". */
    public String getSpeechGender() {
        return prefs.getString("speech_gender", "");
    }

    public void setSpeechGender(String v) {
        prefs.edit().putString("speech_gender", v).apply();
    }

    public String getSpeechLanguage() {
        return prefs.getString("speech_language", "");
    }

    public void setSpeechLanguage(String v) {
        prefs.edit().putString("speech_language", v).apply();
    }

    public String getSpeechVoice() {
        return prefs.getString("speech_voice", "");
    }

    public void setSpeechVoice(String v) {
        prefs.edit().putString("speech_voice", v).apply();
    }

    public String getSpeechEngine() {
        return prefs.getString("speech_engine", "");
    }

    public void setSpeechEngine(String v) {
        prefs.edit().putString("speech_engine", v).apply();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
