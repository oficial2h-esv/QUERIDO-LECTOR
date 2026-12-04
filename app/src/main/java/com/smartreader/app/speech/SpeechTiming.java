package com.smartreader.app.speech;

import java.util.ArrayList;
import java.util.List;

/**
 * Sincronizacion aproximada palabra a palabra para motores sin seguimiento nativo (Android 4.2.2 y
 * motores que no informan el avance): reparte el tiempo estimado de un fragmento entre sus palabras.
 */
public final class SpeechTiming {
    private static final int MS_PER_CHAR_AT_100 = 66;

    private SpeechTiming() {
    }

    /** @return pares {inicio, fin} de cada palabra de [s, e) en el texto original. */
    public static List<int[]> words(CharSequence t, int s, int e) {
        List<int[]> out = new ArrayList<int[]>();
        int i = s;
        while (i < e) {
            while (i < e && Character.isWhitespace(t.charAt(i))) {
                i++;
            }
            int st = i;
            while (i < e && !Character.isWhitespace(t.charAt(i))) {
                i++;
            }
            if (i > st) {
                out.add(new int[]{st, i});
            }
        }
        return out;
    }

    /**
     * Instante (ms desde el inicio del fragmento) en que debe quedar iluminada cada palabra.
     * Las palabras largas y las que terminan en puntuacion duran mas.
     */
    public static long[] startTimes(CharSequence t, List<int[]> words, int ratePercent) {
        long[] at = new long[words.size()];
        double rate = Math.max(40, ratePercent) / 100.0;
        double now = 0;
        for (int i = 0; i < words.size(); i++) {
            at[i] = Math.round(now);
            int[] w = words.get(i);
            double ms = (w[1] - w[0] + 1.5) * MS_PER_CHAR_AT_100;
            char last = t.charAt(w[1] - 1);
            if (last == ',' || last == ';' || last == ':') {
                ms += 90;
            }
            now += ms / rate;
        }
        return at;
    }

    /** Indice de la palabra que contiene el desplazamiento (o la ultima anterior); -1 si no hay. */
    public static int wordAt(List<int[]> words, int offset) {
        int found = -1;
        for (int i = 0; i < words.size(); i++) {
            if (words.get(i)[0] <= offset) {
                found = i;
            } else {
                break;
            }
        }
        return found;
    }
}
