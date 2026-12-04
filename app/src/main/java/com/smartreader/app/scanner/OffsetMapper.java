package com.smartreader.app.scanner;

/**
 * Traslada una posicion de lectura de un texto viejo a su version reescaneada contando solo
 * caracteres visibles: asi sobreviven los cambios de saltos de linea y espacios.
 */
public final class OffsetMapper {
    private OffsetMapper() {
    }

    public static int map(CharSequence oldText, CharSequence newText, int offset) {
        int oldTotal = visible(oldText, oldText.length());
        int newTotal = visible(newText, newText.length());
        if (oldTotal == 0 || newTotal == 0) {
            return 0;
        }
        int k = visible(oldText, Math.max(0, Math.min(offset, oldText.length())));
        if (oldTotal != newTotal) {
            k = (int) Math.round((double) k * newTotal / oldTotal);
        }
        k = Math.min(k, newTotal - 1);
        int seen = 0;
        for (int i = 0; i < newText.length(); i++) {
            if (!Character.isWhitespace(newText.charAt(i))) {
                if (seen == k) {
                    return i;
                }
                seen++;
            }
        }
        return 0;
    }

    private static int visible(CharSequence t, int end) {
        int n = 0;
        for (int i = 0; i < end; i++) {
            if (!Character.isWhitespace(t.charAt(i))) {
                n++;
            }
        }
        return n;
    }
}
