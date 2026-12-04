package com.smartreader.app.speech;

import java.util.ArrayList;
import java.util.List;

/** Divide un texto en oraciones conservando sus desplazamientos en el texto original. */
public final class SentenceSplitter {

    public static final int MAX_CHUNK = 900;

    private SentenceSplitter() {
    }

    /** @return pares {inicio, fin} de cada fragmento con texto. */
    public static List<int[]> split(CharSequence text) {
        List<int[]> out = new ArrayList<int[]>();
        int n = text.length();
        int start = 0;
        int i = 0;
        while (i < n) {
            char c = text.charAt(i);
            boolean end = false;
            if (c == '.' || c == '!' || c == '?' || c == '\u2026') {
                int j = i + 1;
                while (j < n && isCloser(text.charAt(j))) {
                    j++;
                }
                if (j >= n || Character.isWhitespace(text.charAt(j))) {
                    i = j;
                    end = true;
                } else {
                    i = j;
                    continue;
                }
            } else if (c == '\n') {
                end = true;
                i++;
            } else {
                i++;
            }
            if (end || i - start >= MAX_CHUNK) {
                int cut = i;
                if (!end) {
                    int sp = i;
                    while (sp > start + MAX_CHUNK / 2 && !Character.isWhitespace(text.charAt(sp - 1))) {
                        sp--;
                    }
                    if (sp > start + MAX_CHUNK / 2) {
                        cut = sp;
                    }
                }
                add(text, start, cut, out);
                start = cut;
                i = cut;
            }
        }
        add(text, start, n, out);
        return out;
    }

    /** Indice del fragmento que contiene el desplazamiento (o el siguiente). */
    public static int indexAt(List<int[]> sentences, int offset) {
        for (int i = 0; i < sentences.size(); i++) {
            if (offset < sentences.get(i)[1]) {
                return i;
            }
        }
        return Math.max(0, sentences.size() - 1);
    }

    private static boolean isCloser(char c) {
        return c == '"' || c == '\'' || c == ')' || c == ']' || c == '\u201D' || c == '\u00BB'
                || c == '.' || c == '!' || c == '?';
    }

    private static void add(CharSequence t, int s, int e, List<int[]> out) {
        while (s < e && Character.isWhitespace(t.charAt(s))) {
            s++;
        }
        while (e > s && Character.isWhitespace(t.charAt(e - 1))) {
            e--;
        }
        if (e > s) {
            out.add(new int[]{s, e});
        }
    }
}
