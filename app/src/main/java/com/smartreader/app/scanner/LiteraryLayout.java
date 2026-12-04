package com.smartreader.app.scanner;

import com.smartreader.app.reader.StyleSpans;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Reconstruye la estructura de un libro (parrafos, sangrias, versos, dialogos, titulos) a partir de la
 * posicion de cada linea en la pagina. No cambia palabras ni inventa puntuacion: solo decide donde
 * van los saltos de linea y que espacios iniciales se conservan. Sin dependencias de Android.
 */
public final class LiteraryLayout {

    /** Una linea de texto con su caja en la pagina (coordenadas hacia abajo, cualquier unidad). */
    public static final class Line {
        final String text;
        final float x;
        final float right;
        final float y;
        final float size;
        final List<int[]> runs;

        /** @param runs tramos {inicio, fin, banderas StyleSpans} relativos a text; puede ser null. */
        public Line(String text, float x, float right, float y, float size, List<int[]> runs) {
            int lead = 0;
            while (lead < text.length() && Character.isWhitespace(text.charAt(lead))) {
                lead++;
            }
            int end = text.length();
            while (end > lead && Character.isWhitespace(text.charAt(end - 1))) {
                end--;
            }
            this.text = text.substring(lead, end);
            this.x = x;
            this.right = right;
            this.y = y;
            this.size = size;
            this.runs = new ArrayList<int[]>();
            if (runs != null) {
                for (int[] r : runs) {
                    int s = Math.max(0, r[0] - lead);
                    int e = Math.min(this.text.length(), r[1] - lead);
                    if (e > s && r[2] > 0) {
                        this.runs.add(new int[]{s, e, r[2]});
                    }
                }
            }
        }
    }

    public static final class Result {
        public final String text;
        /** Estilos codificados con {@link StyleSpans#encode}. */
        public final String spans;

        public Result(String text, String spans) {
            this.text = text;
            this.spans = spans;
        }
    }

    private static final Pattern HEADING = Pattern.compile(
            "(?iu)^(cap[i\u00ED]tulo|chapter|cap[i\u00ED]tulo|parte|part|libro|book|pr[o\u00F3]logo|prologue|"
                    + "ep[i\u00ED]logo|epilogue|ep[i\u00ED]logo|intro(duc{1,2}i[o\u00F3]n|duction)?)\\b.*");
    private static final int MAX_INDENT = 12;

    private LiteraryLayout() {
    }

    public static Result build(List<Line> input) {
        List<Line> lines = new ArrayList<Line>();
        for (Line l : input) {
            if (l.text.length() > 0) {
                lines.add(l);
            }
        }
        dropPageNumbers(lines);
        if (lines.isEmpty()) {
            return new Result("", "");
        }
        int n = lines.size();
        float body = median(sizes(lines));
        float bodyLeft = percentile(xs(lines), 0.15f);
        float maxRight = percentile(rights(lines), 0.9f);
        float width = Math.max(1f, maxRight - bodyLeft);
        float charW = median(charWidths(lines));
        if (charW <= 0) {
            charW = Math.max(1f, body * 0.5f);
        }
        float lineH = median(gaps(lines));
        if (lineH <= 0) {
            lineH = Math.max(1f, body > 0 ? body * 1.2f : charW * 2.4f);
        }
        float pageCenter = (bodyLeft + maxRight) / 2f;

        StringBuilder sb = new StringBuilder();
        List<int[]> spans = new ArrayList<int[]>();
        Line prev = null;
        boolean prevTitle = false;
        for (int i = 0; i < n; i++) {
            Line line = lines.get(i);
            float indent = (line.x - bodyLeft) / charW;
            boolean centered = (line.right - line.x) < 0.85f * width
                    && Math.abs((line.x + line.right) / 2f - pageCenter) < 0.05f * width && indent >= 1.5f;
            boolean title = isTitle(line, body, centered);
            boolean dialog = startsWithDialogDash(line.text);
            String sep;
            if (prev == null) {
                sep = "";
            } else {
                boolean prevFull = prev.right >= maxRight - 0.08f * width;
                boolean bigGap = line.y - prev.y > 1.45f * lineH;
                if (title || prevTitle || bigGap) {
                    sep = "\n\n";
                } else if (dialog || indent >= 1.5f || !prevFull) {
                    sep = "\n";
                } else if (endsWithHyphen(prev.text)) {
                    sep = "";
                } else {
                    sep = " ";
                }
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\u00AD' && sep.length() <= 1
                        && !"\n".equals(sep)) {
                    sb.setLength(sb.length() - 1);
                    sep = "";
                    trimSpans(spans, sb.length());
                }
            }
            sb.append(sep);
            if (!title && sep.indexOf('\n') >= 0 || (prev == null && !title)) {
                int spaces = indent >= 1.5f ? Math.min(MAX_INDENT, Math.round(indent)) : 0;
                for (int k = 0; k < spaces; k++) {
                    sb.append(' ');
                }
            }
            int base = sb.length();
            sb.append(line.text);
            if (title) {
                spans.add(new int[]{base, base + line.text.length(), StyleSpans.TITLE});
            } else {
                for (int[] r : line.runs) {
                    spans.add(new int[]{base + r[0], base + r[1], r[2]});
                }
            }
            prev = line;
            prevTitle = title;
        }
        return new Result(sb.toString(), StyleSpans.encode(merge(spans)));
    }

    /** Banderas {@link StyleSpans} a partir del nombre y descriptor de la fuente. */
    public static int fontFlags(String name, boolean descItalic, boolean descBold, float weight) {
        String n = name == null ? "" : name.toLowerCase(java.util.Locale.ENGLISH);
        int f = 0;
        if (descBold || weight >= 700 || n.contains("bold") || n.contains("black") || n.contains("heavy")
                || n.contains("demi")) {
            f |= StyleSpans.BOLD;
        }
        if (descItalic || n.contains("italic") || n.contains("oblique") || n.contains("ital")) {
            f |= StyleSpans.ITALIC;
        }
        return f;
    }

    private static void trimSpans(List<int[]> spans, int length) {
        for (int i = spans.size() - 1; i >= 0; i--) {
            int[] s = spans.get(i);
            if (s[0] >= length) {
                spans.remove(i);
            } else if (s[1] > length) {
                s[1] = length;
            }
        }
    }

    /** Une tramos contiguos con las mismas banderas. */
    private static List<int[]> merge(List<int[]> in) {
        List<int[]> out = new ArrayList<int[]>();
        for (int[] s : in) {
            if (!out.isEmpty()) {
                int[] last = out.get(out.size() - 1);
                if (last[2] == s[2] && s[0] - last[1] <= 1 && s[0] >= last[1]) {
                    last[1] = s[1];
                    continue;
                }
            }
            out.add(new int[]{s[0], s[1], s[2]});
        }
        return out;
    }

    private static boolean isTitle(Line l, float body, boolean centered) {
        int len = l.text.length();
        boolean bold = coversWhole(l, StyleSpans.BOLD);
        if (len <= 80 && body > 0 && l.size >= body * 1.18f) {
            return true;
        }
        if (len <= 60 && bold && centered) {
            return true;
        }
        return len <= 50 && HEADING.matcher(l.text).matches()
                && (centered || bold || l.size >= body * 1.05f) && !endsSentence(l.text);
    }

    private static boolean coversWhole(Line l, int flag) {
        int covered = 0;
        for (int[] r : l.runs) {
            if ((r[2] & flag) != 0) {
                covered += r[1] - r[0];
            }
        }
        return covered >= l.text.length() * 0.9f;
    }

    private static boolean endsSentence(String t) {
        char c = t.charAt(t.length() - 1);
        return c == '.' || c == '!' || c == '?' || c == '\u2026' || c == ',';
    }

    private static boolean startsWithDialogDash(String t) {
        char c = t.charAt(0);
        if (c == '\u2014' || c == '\u2013' || c == '\u2015') {
            return true;
        }
        return c == '-' && t.length() > 1 && t.charAt(1) == ' ';
    }

    private static boolean endsWithHyphen(String t) {
        int n = t.length();
        return n >= 2 && t.charAt(n - 1) == '-' && Character.isLetter(t.charAt(n - 2));
    }

    /** Numero de pagina suelto en la primera o ultima linea (no es texto del autor). */
    private static void dropPageNumbers(List<Line> lines) {
        for (int pass = 0; pass < 2 && lines.size() > 1; pass++) {
            int idx = pass == 0 ? 0 : lines.size() - 1;
            String t = lines.get(idx).text;
            if (t.length() <= 4 && t.matches("\\d+")) {
                lines.remove(idx);
            }
        }
    }

    private static float[] sizes(List<Line> ls) {
        float[] a = new float[ls.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = ls.get(i).size;
        }
        return a;
    }

    private static float[] xs(List<Line> ls) {
        List<Float> v = new ArrayList<Float>();
        for (Line l : ls) {
            if (l.text.length() >= 20) {
                v.add(l.x);
            }
        }
        if (v.isEmpty()) {
            for (Line l : ls) {
                v.add(l.x);
            }
        }
        return toArray(v);
    }

    private static float[] rights(List<Line> ls) {
        List<Float> v = new ArrayList<Float>();
        for (Line l : ls) {
            if (l.text.length() >= 20) {
                v.add(l.right);
            }
        }
        if (v.isEmpty()) {
            for (Line l : ls) {
                v.add(l.right);
            }
        }
        return toArray(v);
    }

    private static float[] charWidths(List<Line> ls) {
        List<Float> v = new ArrayList<Float>();
        for (Line l : ls) {
            if (l.text.length() >= 8 && l.right > l.x) {
                v.add((l.right - l.x) / l.text.length());
            }
        }
        return toArray(v);
    }

    private static float[] gaps(List<Line> ls) {
        List<Float> v = new ArrayList<Float>();
        for (int i = 1; i < ls.size(); i++) {
            float g = ls.get(i).y - ls.get(i - 1).y;
            if (g > 0) {
                v.add(g);
            }
        }
        return toArray(v);
    }

    private static float[] toArray(List<Float> v) {
        float[] a = new float[v.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = v.get(i);
        }
        return a;
    }

    private static float median(float[] a) {
        return percentile(a, 0.5f);
    }

    private static float percentile(float[] a, float p) {
        if (a.length == 0) {
            return 0f;
        }
        float[] c = Arrays.copyOf(a, a.length);
        Arrays.sort(c);
        return c[Math.min(c.length - 1, (int) (p * c.length))];
    }
}
