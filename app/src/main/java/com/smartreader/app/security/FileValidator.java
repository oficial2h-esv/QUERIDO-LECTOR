package com.smartreader.app.security;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Validacion de archivos importados: se comprueba el contenido, no solo la extension. */
public final class FileValidator {
    /** Limite de tamano por libro (control de almacenamiento). */
    public static final long MAX_BOOK_BYTES = 300L * 1024 * 1024;

    private FileValidator() {
    }

    /** @return "PDF", "EPUB", "TXT" o null si la extension no esta soportada. */
    public static String formatFromName(String name) {
        if (name == null) {
            return null;
        }
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".pdf")) {
            return "PDF";
        }
        if (n.endsWith(".epub")) {
            return "EPUB";
        }
        if (n.endsWith(".txt")) {
            return "TXT";
        }
        return null;
    }

    public static String titleFromFileName(String name) {
        String t = name == null ? "" : name;
        int slash = Math.max(t.lastIndexOf('/'), t.lastIndexOf('\\'));
        if (slash >= 0) {
            t = t.substring(slash + 1);
        }
        int dot = t.lastIndexOf('.');
        if (dot > 0) {
            t = t.substring(0, dot);
        }
        t = t.replace('_', ' ').trim();
        return t.length() == 0 ? "Sin titulo" : t;
    }

    /** Los PDF empiezan con "%PDF-" dentro de los primeros 1024 bytes. */
    public static boolean looksLikePdf(byte[] head, int len) {
        byte[] magic = {'%', 'P', 'D', 'F', '-'};
        int limit = Math.min(len, 1024) - magic.length;
        for (int i = 0; i <= limit; i++) {
            boolean match = true;
            for (int j = 0; j < magic.length; j++) {
                if (head[i + j] != magic[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
    }

    /** Texto plano: no vacio y sin bytes NUL (descarta binarios renombrados). */
    public static boolean looksLikeText(byte[] head, int len) {
        if (len <= 0) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            if (head[i] == 0) {
                return false;
            }
        }
        return true;
    }

    /** Un EPUB es un ZIP con META-INF/container.xml. */
    public static boolean isEpub(File file) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(file);
            ZipEntry container = zip.getEntry("META-INF/container.xml");
            return container != null;
        } catch (IOException e) {
            return false;
        } finally {
            if (zip != null) {
                try {
                    zip.close();
                } catch (IOException ignored) {
                    // nada que hacer
                }
            }
        }
    }
}
