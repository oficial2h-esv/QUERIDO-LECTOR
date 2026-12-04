package com.smartreader.app.translation;

import java.util.ArrayList;
import java.util.List;

/** Lee la respuesta [[["traduccion","original",...],...],...] concatenando los segmentos, sin org.json. */
public final class TranslationParser {

    private final String s;
    private int i;

    private TranslationParser(String s) {
        this.s = s;
    }

    /** @return el texto traducido (con sus saltos de linea) o null si el formato no es el esperado. */
    public static String parse(String json) {
        try {
            TranslationParser p = new TranslationParser(json);
            p.ws();
            Object root = p.value();
            if (!(root instanceof List) || ((List<?>) root).isEmpty() || !(((List<?>) root).get(0) instanceof List)) {
                return null;
            }
            StringBuilder out = new StringBuilder();
            for (Object seg : (List<?>) ((List<?>) root).get(0)) {
                if (seg instanceof List && !((List<?>) seg).isEmpty() && ((List<?>) seg).get(0) instanceof String) {
                    out.append((String) ((List<?>) seg).get(0));
                }
            }
            return out.toString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void ws() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
    }

    private Object value() {
        char c = s.charAt(i);
        if (c == '[') {
            i++;
            List<Object> list = new ArrayList<Object>();
            ws();
            if (s.charAt(i) == ']') {
                i++;
                return list;
            }
            while (true) {
                ws();
                list.add(value());
                ws();
                char d = s.charAt(i++);
                if (d == ']') {
                    return list;
                }
                if (d != ',') {
                    throw new IllegalStateException();
                }
            }
        }
        if (c == '"') {
            i++;
            StringBuilder b = new StringBuilder();
            while (s.charAt(i) != '"') {
                char ch = s.charAt(i++);
                if (ch == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n': b.append('\n'); break;
                        case 't': b.append('\t'); break;
                        case 'r': b.append('\r'); break;
                        case 'b': b.append('\b'); break;
                        case 'f': b.append('\f'); break;
                        case 'u':
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: b.append(e);
                    }
                } else {
                    b.append(ch);
                }
            }
            i++;
            return b.toString();
        }
        int st = i;
        while (i < s.length() && ",]".indexOf(s.charAt(i)) < 0) {
            i++;
        }
        return s.substring(st, i).trim();
    }
}
