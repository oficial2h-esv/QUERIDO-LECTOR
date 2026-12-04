package com.smartreader.app.reader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Utilidades de texto sin dependencias de Android. */
final class TextUtil {
    /** Un capitulo mas largo que esto se divide para no construir disposiciones gigantes en tabletas antiguas. */
    static final int MAX_CHAPTER_CHARS = 60000;

    private static final Pattern ENTITY = Pattern.compile("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]*);");

    private TextUtil() {
    }

    static byte[] readLimited(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try {
            while ((n = in.read(buf)) != -1) {
                if (out.size() + n > max) {
                    throw new IOException("file too large");
                }
                out.write(buf, 0, n);
            }
        } finally {
            in.close();
        }
        return out.toByteArray();
    }

    /** UTF-8 estricto; si no es valido, Windows-1252 (TXT antiguos en espanol/portugues). */
    static String decode(byte[] data) {
        int start = 0;
        if (data.length >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF) {
            start = 3;
        }
        try {
            return Charset.forName("UTF-8").newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data, start, data.length - start)).toString();
        } catch (CharacterCodingException e) {
            return new String(data, start, data.length - start, Charset.forName("windows-1252"));
        }
    }

    /** Divide los capitulos demasiado largos en partes, cortando entre parrafos. */
    static List<Chapter> splitLong(List<Chapter> in, Labels labels) {
        List<Chapter> out = new ArrayList<Chapter>();
        for (Chapter c : in) {
            if (c.text.length() <= MAX_CHAPTER_CHARS) {
                out.add(c);
                continue;
            }
            int part = 1;
            int pos = 0;
            while (pos < c.text.length()) {
                int end = Math.min(c.text.length(), pos + MAX_CHAPTER_CHARS / 2);
                if (end < c.text.length()) {
                    int cut = c.text.indexOf("\n\n", end);
                    end = cut == -1 ? c.text.length() : cut;
                }
                String piece = c.text.substring(pos, end).trim();
                if (piece.length() > 0) {
                    out.add(new Chapter(part == 1 ? c.title : c.title + " (" + part + ")", piece));
                    part++;
                }
                pos = end + 2;
            }
        }
        return out;
    }

    static String decodeEntity(String name) {
        try {
            if (name.startsWith("#x") || name.startsWith("#X")) {
                return new String(Character.toChars(Integer.parseInt(name.substring(2), 16)));
            }
            if (name.startsWith("#")) {
                return new String(Character.toChars(Integer.parseInt(name.substring(1))));
            }
        } catch (IllegalArgumentException e) {
            return "";
        }
        String[][] table = {{"amp", "&"}, {"lt", "<"}, {"gt", ">"}, {"quot", "\""}, {"apos", "'"},
                {"nbsp", " "}, {"mdash", "\u2014"}, {"ndash", "\u2013"}, {"hellip", "\u2026"},
                {"laquo", "\u00AB"}, {"raquo", "\u00BB"}, {"ldquo", "\u201C"}, {"rdquo", "\u201D"},
                {"lsquo", "\u2018"}, {"rsquo", "\u2019"}, {"copy", "\u00A9"}};
        for (String[] e : table) {
            if (e[0].equals(name)) {
                return e[1];
            }
        }
        return " ";
    }

    static String decodeEntities(String s) {
        if (s.indexOf('&') == -1) {
            return s;
        }
        Matcher m = ENTITY.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(decodeEntity(m.group(1))));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
