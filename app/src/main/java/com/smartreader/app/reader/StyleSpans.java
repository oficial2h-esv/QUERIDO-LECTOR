package com.smartreader.app.reader;

import java.util.ArrayList;
import java.util.List;

/** Estilos de un texto (negrita, cursiva, titulo) guardados como "inicio,fin,banderas;" sin tocar el texto. */
public final class StyleSpans {
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int TITLE = 4;

    private StyleSpans() {
    }

    /** @return lista de {inicio, fin, banderas}; ignora entradas invalidas. */
    public static List<int[]> parse(String encoded, int textLength) {
        List<int[]> out = new ArrayList<int[]>();
        if (encoded == null || encoded.length() == 0) {
            return out;
        }
        for (String item : encoded.split(";")) {
            String[] p = item.split(",");
            if (p.length != 3) {
                continue;
            }
            try {
                int s = Integer.parseInt(p[0]);
                int e = Integer.parseInt(p[1]);
                int f = Integer.parseInt(p[2]);
                if (s >= 0 && e > s && e <= textLength && f > 0) {
                    out.add(new int[]{s, e, f});
                }
            } catch (NumberFormatException ignored) {
                // entrada danada: se omite
            }
        }
        return out;
    }

    public static String encode(List<int[]> spans) {
        StringBuilder sb = new StringBuilder();
        for (int[] s : spans) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(s[0]).append(',').append(s[1]).append(',').append(s[2]);
        }
        return sb.toString();
    }
}
