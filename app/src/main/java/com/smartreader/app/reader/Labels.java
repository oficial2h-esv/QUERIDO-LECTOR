package com.smartreader.app.reader;

/** Textos localizados que necesitan los analizadores (que no dependen de Android). */
public final class Labels {
    public final String front;
    /** Formato con %d, por ejemplo "Parte %d". */
    public final String part;

    public Labels(String front, String part) {
        this.front = front;
        this.part = part;
    }

    public String part(int n) {
        return String.format(part, n);
    }
}
