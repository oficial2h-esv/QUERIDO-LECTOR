package com.smartreader.app.reader;

/** Capitulo de texto. Las posiciones de lectura son desplazamientos de caracteres dentro de {@link #text}. */
public final class Chapter {
    public final String title;
    public final String text;
    /** Estilos opcionales (ver {@link StyleSpans}); cadena vacia si no hay. */
    public final String spans;

    public Chapter(String title, String text) {
        this(title, text, "");
    }

    public Chapter(String title, String text, String spans) {
        this.title = title;
        this.text = text;
        this.spans = spans == null ? "" : spans;
    }
}
