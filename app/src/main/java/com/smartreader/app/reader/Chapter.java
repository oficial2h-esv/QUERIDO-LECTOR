package com.smartreader.app.reader;

/** Capitulo de texto. Las posiciones de lectura son desplazamientos de caracteres dentro de {@link #text}. */
public final class Chapter {
    public final String title;
    public final String text;

    public Chapter(String title, String text) {
        this.title = title;
        this.text = text;
    }
}
