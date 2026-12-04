package com.smartreader.app.reader;

import java.util.List;

/** Contenido legible de un libro: capitulos y posiciones acumuladas para calcular el progreso global. */
public final class BookContent {
    public final List<Chapter> chapters;
    private final int[] cumulative;
    private final int total;

    public BookContent(List<Chapter> chapters) {
        this.chapters = chapters;
        cumulative = new int[chapters.size() + 1];
        for (int i = 0; i < chapters.size(); i++) {
            cumulative[i + 1] = cumulative[i] + chapters.get(i).text.length();
        }
        total = cumulative[chapters.size()];
    }

    public int totalChars() {
        return total;
    }

    /** Posicion global (0..total) de un punto de un capitulo. */
    public int globalPosition(int chapter, int offset) {
        int len = chapters.get(chapter).text.length();
        return cumulative[chapter] + Math.max(0, Math.min(offset, len));
    }

    /** Porcentaje 0-100. */
    public int percent(int chapter, int offset) {
        if (total == 0) {
            return 0;
        }
        return (int) (globalPosition(chapter, offset) * 100L / total);
    }

    /** Indice del capitulo que contiene la posicion global. */
    public int chapterAt(int globalPos) {
        int last = chapters.size() - 1;
        for (int i = 0; i < last; i++) {
            if (globalPos < cumulative[i + 1]) {
                return i;
            }
        }
        return last;
    }

    public int chapterStart(int chapter) {
        return cumulative[chapter];
    }
}
