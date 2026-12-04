package com.smartreader.app.models;

/** Ultima posicion de lectura de un libro. Independiente del tamano de letra. */
public class ReadingProgress {
    public String bookId;
    public String bookTitle;
    public int chapter;
    public int charOffset;
    public int percent;
    public long updatedAt;
    public String lastLine = "";
}
