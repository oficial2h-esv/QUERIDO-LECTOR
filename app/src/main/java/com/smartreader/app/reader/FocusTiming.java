package com.smartreader.app.reader;

/** Tiempos del karaoke de Focus: cada letra cuesta una fraccion de palabra y la puntuacion añade su pausa. */
public final class FocusTiming {
    private static final int CHARS_PER_WORD = 6;

    private FocusTiming() {
    }

    /** Milisegundos acumulados hasta que cada caracter queda iluminado; el ultimo valor incluye la pausa final. */
    public static long[] build(CharSequence s, int wordMs, int pauseIntensity) {
        int n = s.length();
        long[] cum = new long[n];
        float perChar = (float) wordMs / CHARS_PER_WORD;
        float t = 0;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (!Character.isWhitespace(c)) {
                t += perChar;
            }
            int pause = 0;
            if (!isPunct(c) || (i + 1 < n && isPunct(s.charAt(i + 1)))) {
                pause = 0;
            } else {
                pause = pauseAfter(s, i);
            }
            cum[i] = (long) t;
            t += pause * Math.max(0, pauseIntensity) / 100f;
            if (pause > 0 && i == n - 1) {
                cum[i] = (long) t;
            }
        }
        return cum;
    }

    /** Cuantos caracteres estan iluminados tras {@code elapsed} ms. */
    public static int litCount(long[] cum, long elapsed) {
        int lo = 0;
        int hi = cum.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cum[mid] <= elapsed) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    public static long total(long[] cum) {
        return cum.length == 0 ? 0 : cum[cum.length - 1];
    }

    private static boolean isPunct(char c) {
        return ",;:.!?\u2026\u2014\u2013)\"\u201d\u00bb'\u2019".indexOf(c) >= 0;
    }

    /** Pausa de la ultima marca de una tanda de signos que termina en la posicion i. */
    private static int pauseAfter(CharSequence s, int i) {
        int a = i;
        while (a > 0 && isPunct(s.charAt(a - 1))) {
            a--;
        }
        int best = 0;
        for (int k = a; k <= i; k++) {
            char c = s.charAt(k);
            int p = 0;
            if (c == '\u2026' || (c == '.' && k + 1 <= i && s.charAt(k + 1) == '.')) {
                p = 750;
            } else if (c == '.' || c == '!') {
                p = 450;
            } else if (c == '?') {
                p = 500;
            } else if (c == ':') {
                p = 300;
            } else if (c == '\u2014' || c == '\u2013') {
                p = 250;
            } else if (c == ',' || c == ';') {
                p = 180;
            }
            best = Math.max(best, p);
        }
        return best;
    }
}
