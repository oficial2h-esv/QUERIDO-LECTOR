package com.smartreader.app.translation;

import java.util.ArrayList;
import java.util.List;

/** Divide un texto en trozos pequenos cortando solo en saltos de linea (o al final de frase si una linea es enorme). */
public final class TextChunker {

    private TextChunker() {
    }

    public static List<String> split(String text, int max) {
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            while (line.length() > max) {
                int cut = line.lastIndexOf(". ", max);
                cut = cut < max / 3 ? line.lastIndexOf(' ', max) : cut + 1;
                if (cut <= 0) {
                    cut = max;
                }
                flushIfNeeded(out, cur, cut, max);
                cur.append(line, 0, cut).append('\n');
                line = line.substring(cut).trim();
            }
            flushIfNeeded(out, cur, line.length(), max);
            cur.append(line).append('\n');
        }
        if (cur.length() > 0) {
            out.add(cur.substring(0, cur.length() - 1));
        }
        return out;
    }

    private static void flushIfNeeded(List<String> out, StringBuilder cur, int add, int max) {
        if (cur.length() > 0 && cur.length() + add > max) {
            out.add(cur.substring(0, cur.length() - 1));
            cur.setLength(0);
        }
    }

    /** Devuelve a cada linea traducida la sangria que tenia la original, si ambas tienen igual numero de lineas. */
    public static String restoreIndent(String source, String translated) {
        String[] a = source.split("\n", -1);
        String[] b = translated.split("\n", -1);
        if (a.length != b.length) {
            return translated;
        }
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < a.length; k++) {
            int n = 0;
            while (n < a[k].length() && (a[k].charAt(n) == ' ' || a[k].charAt(n) == '\t')) {
                n++;
            }
            if (k > 0) {
                sb.append('\n');
            }
            sb.append(a[k], 0, n).append(b[k].trim().length() == 0 ? "" : b[k].replaceAll("^[ \t]+", ""));
        }
        return sb.toString();
    }
}
