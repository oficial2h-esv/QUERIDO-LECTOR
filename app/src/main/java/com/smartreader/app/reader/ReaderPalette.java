package com.smartreader.app.reader;

import com.smartreader.app.settings.ThemeMode;

/** Colores de la pagina de lectura para cada modo; el contraste mezcla el texto hacia su extremo. */
public final class ReaderPalette {
    public final int background;
    public final int text;
    public final int secondary;
    public final int highlight;

    private ReaderPalette(int background, int text, int secondary, int highlight) {
        this.background = background;
        this.text = text;
        this.secondary = secondary;
        this.highlight = highlight;
    }

    /** @param contrast 0-100 */
    public static ReaderPalette of(ThemeMode mode, int contrast) {
        float f = Math.max(0, Math.min(100, contrast)) / 100f;
        switch (mode) {
            case LIGHT:
                return new ReaderPalette(0xFFFAF7EE, blend(0xFF6A6A6A, 0xFF000000, f), 0xFF666666, 0xFFFFE082);
            case SEPIA:
                return new ReaderPalette(0xFFF4ECD8, blend(0xFF8A7360, 0xFF1E140A, f), 0xFF7A6652, 0xFFE6C77A);
            case DARK:
            default:
                return new ReaderPalette(0xFF0F1B2D, blend(0xFF8F9AAB, 0xFFFFFFFF, f), 0xFF9AA5B5, 0xFF6B5A1E);
        }
    }

    public static int blend(int from, int to, float f) {
        int r = (int) (((from >> 16) & 0xFF) * (1 - f) + ((to >> 16) & 0xFF) * f);
        int g = (int) (((from >> 8) & 0xFF) * (1 - f) + ((to >> 8) & 0xFF) * f);
        int b = (int) ((from & 0xFF) * (1 - f) + (to & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
