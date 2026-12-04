package com.smartreader.app.models;

/** Libro de cualquiera de las bibliotecas. Los enteros en 0 y los textos null significan "desconocido". */
public class Book {
    public static final String FORMAT_PDF = "PDF";
    public static final String FORMAT_EPUB = "EPUB";
    public static final String FORMAT_TXT = "TXT";

    /** Estados de publicación; en la Fase 2 solo existe PRIVATE. */
    public static final String STATUS_PRIVATE = "PRIVATE";

    public String id;
    public String ownerId;
    public String title;
    public String subtitle;
    public String author;
    public String authorBio;
    public String description;
    public String synopsis;
    public String categoryId;
    public int year;
    public String originalLanguage;
    public String availableLanguages;
    public int pageCount;
    public int chapterCount;
    public String format;
    public long fileSize;
    public String publicationStatus = STATUS_PRIVATE;
    public String addedBy;
    public long createdAt;
    public String filePath;
    public String coverPath;
    public String contentHash;
}
