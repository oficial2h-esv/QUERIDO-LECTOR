package com.smartreader.app.speech;

import java.util.ArrayList;
import java.util.List;

/**
 * Divide una oracion en fragmentos que se narran por separado, con la pausa que corresponde a su
 * puntuacion final y el tipo de entonacion. No modifica el texto: solo decide cortes y silencios.
 */
public final class Prosody {
    public static final int NORMAL = 0;
    public static final int QUESTION = 1;
    public static final int EXCLAMATION = 2;
    public static final int DIALOG = 3;

    public static final int PAUSE_COMMA = 180;
    public static final int PAUSE_COLON = 300;
    public static final int PAUSE_DASH = 250;
    public static final int PAUSE_PERIOD = 450;
    public static final int PAUSE_QUESTION = 500;
    public static final int PAUSE_ELLIPSIS = 750;
    public static final int PAUSE_LINE = 350;
    public static final int PAUSE_PARAGRAPH = 900;

    /** Fragmento [start, end) del texto original con la pausa base (ms, sin escalar) que le sigue. */
    public static final class Unit {
        public final int start;
        public final int end;
        public final int pauseMs;
        public final int kind;
        /** Ultimo fragmento de su oracion. */
        public final boolean last;

        Unit(int start, int end, int pauseMs, int kind, boolean last) {
            this.start = start;
            this.end = end;
            this.pauseMs = pauseMs;
            this.kind = kind;
            this.last = last;
        }
    }

    private Prosody() {
    }

    /**
     * @param s inicio de la oracion, e su fin (sin espacios sobrantes)
     * @param nextStart inicio de la oracion siguiente (o longitud del texto si no hay)
     */
    public static List<Unit> plan(CharSequence text, int s, int e, int nextStart) {
        List<Unit> out = new ArrayList<Unit>();
        int sentenceKind = sentenceKind(text, s, e);
        int begin = s;
        int i = s;
        while (i < e) {
            char c = text.charAt(i);
            boolean cut = (c == ',' || c == ';' || c == ':') && i + 1 < e && Character.isWhitespace(text.charAt(i + 1));
            if (cut && hasLetter(text, begin, i + 1)) {
                add(out, text, begin, i + 1, sentenceKind, false);
                begin = i + 1;
                while (begin < e && Character.isWhitespace(text.charAt(begin))) {
                    begin++;
                }
                i = begin;
                continue;
            }
            i++;
        }
        if (begin < e) {
            add(out, text, begin, e, sentenceKind, true);
        } else if (!out.isEmpty()) {
            Unit l = out.remove(out.size() - 1);
            out.add(new Unit(l.start, l.end, l.pauseMs, l.kind, true));
        }
        if (!out.isEmpty()) {
            Unit l = out.remove(out.size() - 1);
            out.add(new Unit(l.start, l.end, l.pauseMs + gapPause(text, e, nextStart), l.kind, true));
        }
        return out;
    }

    private static void add(List<Unit> out, CharSequence t, int s, int e, int sentenceKind, boolean last) {
        int pause = terminalPause(t, s, e);
        int kind = last || sentenceKind == DIALOG ? sentenceKind : (sentenceKind == QUESTION
                || sentenceKind == EXCLAMATION ? NORMAL : sentenceKind);
        out.add(new Unit(s, e, pause, kind, last));
    }

    /** Pausa segun el signo con que termina el fragmento (ignorando comillas y parentesis de cierre). */
    static int terminalPause(CharSequence t, int s, int e) {
        int j = e - 1;
        while (j > s && isCloser(t.charAt(j))) {
            j--;
        }
        char c = t.charAt(j);
        if (c == '\u2026' || (c == '.' && j - 2 >= s && t.charAt(j - 1) == '.' && t.charAt(j - 2) == '.')) {
            return PAUSE_ELLIPSIS;
        }
        switch (c) {
            case ',':
                return PAUSE_COMMA;
            case ';':
            case ':':
                return PAUSE_COLON;
            case '.':
                return PAUSE_PERIOD;
            case '?':
            case '!':
                return PAUSE_QUESTION;
            case '\u2014':
            case '\u2013':
                return PAUSE_DASH;
            default:
                return 0;
        }
    }

    static int sentenceKind(CharSequence t, int s, int e) {
        int j = e - 1;
        while (j > s && isCloser(t.charAt(j))) {
            j--;
        }
        char end = t.charAt(j);
        if (end == '?') {
            return QUESTION;
        }
        if (end == '!') {
            return EXCLAMATION;
        }
        return isDialogStart(t.charAt(s)) ? DIALOG : NORMAL;
    }

    private static boolean isDialogStart(char c) {
        return c == '\u2014' || c == '\u2013' || c == '\u2015' || c == '\u00AB' || c == '\u201C' || c == '"';
    }

    /** Silencio extra segun los saltos de linea entre dos oraciones: verso/linea (1) o parrafo (2 o mas). */
    static int gapPause(CharSequence t, int from, int to) {
        int breaks = 0;
        for (int i = from; i < to && i < t.length(); i++) {
            if (t.charAt(i) == '\n') {
                breaks++;
            }
        }
        return breaks == 0 ? 0 : breaks == 1 ? PAUSE_LINE : PAUSE_PARAGRAPH;
    }

    private static boolean isCloser(char c) {
        return c == '"' || c == '\'' || c == ')' || c == ']' || c == '\u201D' || c == '\u00BB' || c == '\u2019';
    }

    private static boolean hasLetter(CharSequence t, int s, int e) {
        for (int i = s; i < e; i++) {
            if (Character.isLetterOrDigit(t.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** Inicio real del texto a pronunciar: salta guion de dialogo y comillas de apertura. */
    public static int spokenStart(CharSequence t, int s, int e) {
        int i = s;
        while (i < e && (t.charAt(i) == '\u2014' || t.charAt(i) == '\u2013' || t.charAt(i) == '\u2015'
                || Character.isWhitespace(t.charAt(i)))) {
            i++;
        }
        return i < e ? i : s;
    }

    /** Cambio relativo de tono (porcentaje) segun el tipo de entonacion. */
    public static int pitchDelta(int kind) {
        switch (kind) {
            case QUESTION:
                return 12;
            case EXCLAMATION:
                return 8;
            case DIALOG:
                return 4;
            default:
                return 0;
        }
    }

    /** Cambio relativo de velocidad (porcentaje) segun el tipo de entonacion. */
    public static int rateDelta(int kind) {
        return kind == EXCLAMATION ? 6 : 0;
    }
}
