package com.smartreader.app.reader;

import java.util.ArrayList;
import java.util.List;

/** Busqueda de texto dentro del libro, sin distinguir mayusculas. */
public final class Searcher {
    public static final int MIN_QUERY = 2;

    public static final class Hit {
        public final int chapter;
        public final int offset;
        public final int length;
        public final String snippet;

        Hit(int chapter, int offset, int length, String snippet) {
            this.chapter = chapter;
            this.offset = offset;
            this.length = length;
            this.snippet = snippet;
        }
    }

    private Searcher() {
    }

    public static List<Hit> search(BookContent content, String query, int maxHits) {
        List<Hit> hits = new ArrayList<Hit>();
        String q = query == null ? "" : query.trim();
        if (q.length() < MIN_QUERY) {
            return hits;
        }
        for (int c = 0; c < content.chapters.size() && hits.size() < maxHits; c++) {
            String text = content.chapters.get(c).text;
            int last = text.length() - q.length();
            for (int i = 0; i <= last && hits.size() < maxHits; i++) {
                if (text.regionMatches(true, i, q, 0, q.length())) {
                    hits.add(new Hit(c, i, q.length(), snippet(text, i, q.length())));
                    i += q.length() - 1;
                }
            }
        }
        return hits;
    }

    private static String snippet(String text, int pos, int len) {
        int from = Math.max(0, pos - 30);
        int to = Math.min(text.length(), pos + len + 50);
        String s = text.substring(from, to).replace('\n', ' ');
        return (from > 0 ? "\u2026" : "") + s + (to < text.length() ? "\u2026" : "");
    }
}
