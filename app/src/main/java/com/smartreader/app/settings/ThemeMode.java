package com.smartreader.app.settings;

import com.smartreader.app.R;

/** Temas visuales disponibles. La clave se guarda en SharedPreferences. */
public enum ThemeMode {
    DARK("dark", R.style.Theme_SmartReader_Dark),
    LIGHT("light", R.style.Theme_SmartReader_Light),
    SEPIA("sepia", R.style.Theme_SmartReader_Sepia);

    public final String key;
    public final int styleRes;

    ThemeMode(String key, int styleRes) {
        this.key = key;
        this.styleRes = styleRes;
    }

    public static ThemeMode fromKey(String key) {
        for (ThemeMode m : values()) {
            if (m.key.equals(key)) {
                return m;
            }
        }
        return DARK;
    }
}
