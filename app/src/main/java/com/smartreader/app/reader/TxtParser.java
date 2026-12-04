package com.smartreader.app.reader;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Convierte texto plano en capitulos detectando encabezados tipicos (Capitulo, Chapter, Prologo...). */
public final class TxtParser {
    private static final int FALLBACK_PART_CHARS = 15000;

    private static final Pattern KEYWORD_HEADING = Pattern.compile(
            "^(cap[i\u00ED]tulo|chapter|parte|part|libro|book|pr[o\u00F3]logo|prologue|prefacio|preface|"
                    + "introducci[o\u00F3]n|introduction|introdu[c\u00E7][a\u00E3]o|ep[i\u00ED]logo|epilogue|"
                    + "conclusi[o\u00F3]n|conclusion|conclus[a\u00E3]o|pref[a\u00E1]cio)\\b.{0,70}$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ROMAN = Pattern.compile("^[IVXLC]{1,8}\\.?$");

    private TxtParser() {
    }

    public static List<Chapter> parse(String raw, String bookTitle, Labels labels) {
        String text = raw.replace("\r\n", "\n").replace('\r', '\n').replace('\u0000', ' ');
        List<String> lines = new ArrayList<String>();
        for (String l : text.split("\n", -1)) {
            lines.add(rtrim(l));
        }
        lines = unwrapIfHardWrapped(lines);

        List<Chapter> chapters = new ArrayList<Chapter>();
        String currentTitle = labels.front;
        StringBuilder body = new StringBuilder();
        int headings = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            boolean blankBefore = i == 0 || lines.get(i - 1).trim().length() == 0;
            boolean blankAfter = i == lines.size() - 1 || lines.get(i + 1).trim().length() == 0;
            if (blankBefore && blankAfter && isHeading(line)) {
                addChapter(chapters, currentTitle, body);
                currentTitle = line;
                body = new StringBuilder();
                headings++;
                continue;
            }
            body.append(lines.get(i)).append('\n');
        }
        addChapter(chapters, currentTitle, body);

        if (headings < 2) {
            chapters = splitByLength(chapters.isEmpty() ? "" : joinAll(chapters), bookTitle, labels);
        }
        return TextUtil.splitLong(chapters, labels);
    }

    static boolean isHeading(String line) {
        if (line.length() == 0 || line.length() > 80) {
            return false;
        }
        return KEYWORD_HEADING.matcher(line).matches() || ROMAN.matcher(line).matches();
    }

    private static String joinAll(List<Chapter> chapters) {
        StringBuilder sb = new StringBuilder();
        for (Chapter c : chapters) {
            if (sb.length() > 0) {
                sb.append("\n\n");
            }
            sb.append(c.text);
        }
        return sb.toString();
    }

    private static List<Chapter> splitByLength(String all, String bookTitle, Labels labels) {
        List<Chapter> out = new ArrayList<Chapter>();
        if (all.length() <= FALLBACK_PART_CHARS * 13 / 10) {
            if (all.length() > 0) {
                out.add(new Chapter(bookTitle, all));
            }
            return out;
        }
        int pos = 0;
        int n = 1;
        while (pos < all.length()) {
            int end = Math.min(all.length(), pos + FALLBACK_PART_CHARS);
            if (end < all.length()) {
                int cut = all.indexOf("\n\n", end);
                end = cut == -1 ? all.length() : cut;
            }
            String piece = all.substring(pos, end).trim();
            if (piece.length() > 0) {
                out.add(new Chapter(labels.part(n++), piece));
            }
            pos = end;
        }
        return out;
    }

    private static void addChapter(List<Chapter> out, String title, StringBuilder body) {
        String t = collapseBlankLines(body.toString()).trim();
        if (t.length() > 0) {
            out.add(new Chapter(title, t));
        }
    }

    private static String collapseBlankLines(String s) {
        return s.replaceAll("\n{3,}", "\n\n");
    }

    private static String rtrim(String s) {
        int end = s.length();
        while (end > 0 && Character.isWhitespace(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(0, end);
    }

    /** Muchos TXT (p. ej. Gutenberg) cortan cada linea a ~70 caracteres: se unen para que fluyan en pantalla. */
    private static List<String> unwrapIfHardWrapped(List<String> lines) {
        int wrappedBlocks = 0;
        int multiBlocks = 0;
        List<List<String>> blocks = new ArrayList<List<String>>();
        List<String> cur = new ArrayList<String>();
        for (String l : lines) {
            if (l.trim().length() == 0) {
                if (!cur.isEmpty()) {
                    blocks.add(cur);
                    cur = new ArrayList<String>();
                }
            } else {
                cur.add(l);
            }
        }
        if (!cur.isEmpty()) {
            blocks.add(cur);
        }
        for (List<String> b : blocks) {
            if (b.size() >= 2) {
                multiBlocks++;
                int sum = 0;
                for (String l : b) {
                    sum += l.trim().length();
                }
                int avg = sum / b.size();
                if (avg >= 40 && avg <= 100) {
                    wrappedBlocks++;
                }
            }
        }
        if (multiBlocks == 0 || wrappedBlocks * 2 <= multiBlocks) {
            return lines;
        }
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < blocks.size(); i++) {
            List<String> b = blocks.get(i);
            if (b.size() == 1 || isHeading(b.get(0).trim())) {
                for (String l : b) {
                    out.add(l);
                }
            } else {
                StringBuilder sb = new StringBuilder();
                for (String l : b) {
                    if (sb.length() > 0) {
                        sb.append(' ');
                    }
                    sb.append(l.trim());
                }
                out.add(sb.toString());
            }
            out.add("");
        }
        return out;
    }
}
