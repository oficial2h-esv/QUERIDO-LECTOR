package com.smartreader.app.repositories;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.smartreader.app.database.DbHelper;

/** Texto por pagina de los PDF. Solo se accede a traves de libros del propietario (cascada al borrar). */
public class PageTextRepository {
    public static final String SOURCE_TEXT = "TEXT";
    public static final String SOURCE_OCR = "OCR";
    public static final String SOURCE_NONE = "NONE";

    private final DbHelper helper;

    public PageTextRepository(Context context) {
        helper = DbHelper.get(context);
    }

    public void save(String bookId, int page, String text, String source) {
        ContentValues v = new ContentValues();
        v.put("book_id", bookId);
        v.put("page", page);
        v.put("text", text);
        v.put("source", source);
        helper.getWritableDatabase().insertWithOnConflict("page_text", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Guarda texto con estructura literaria y estilos (v1.0.2). */
    public void saveLayout(String bookId, int page, String text, String spans, String source) {
        ContentValues v = new ContentValues();
        v.put("book_id", bookId);
        v.put("page", page);
        v.put("text", text);
        v.put("source", source);
        v.put("spans", spans == null ? "" : spans);
        v.put("layout", 1);
        helper.getWritableDatabase().insertWithOnConflict("page_text", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Paginas con estructura literaria. */
    public int countStructured(String bookId) {
        return count("SELECT COUNT(*) FROM page_text WHERE book_id=? AND layout=1 AND length(trim(text))>0", bookId);
    }

    /** Texto y origen {texto, fuente} de una pagina; null si no fue procesada. */
    public String[] load(String bookId, int page) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT text, source FROM page_text WHERE book_id=? AND page=?",
                new String[]{bookId, String.valueOf(page)});
        try {
            return c.moveToFirst() ? new String[]{c.getString(0), c.getString(1)} : null;
        } finally {
            c.close();
        }
    }

    /** Estilos de todas las paginas en orden (cadena vacia si no hay). */
    public String[] loadAllSpans(String bookId, int pageCount) {
        String[] out = new String[pageCount];
        for (int i = 0; i < pageCount; i++) {
            out[i] = "";
        }
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT page, spans FROM page_text WHERE book_id=?", new String[]{bookId});
        try {
            while (c.moveToNext()) {
                int p = c.getInt(0);
                if (p >= 0 && p < pageCount) {
                    out[p] = c.getString(1);
                }
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** Paginas ya procesadas (con o sin texto). */
    public int countProcessed(String bookId) {
        return count("SELECT COUNT(*) FROM page_text WHERE book_id=?", bookId);
    }

    public int countWithText(String bookId) {
        return count("SELECT COUNT(*) FROM page_text WHERE book_id=? AND source<>'NONE' AND length(trim(text))>0",
                bookId);
    }

    /** La pagina ya fue procesada (con o sin texto). */
    public boolean isProcessed(String bookId, int page) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT 1 FROM page_text WHERE book_id=? AND page=?", new String[]{bookId, String.valueOf(page)});
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    /** Paginas sin texto utilizable que aun no pasaron por OCR. Debe llamarse tras extraer el texto. */
    public java.util.List<Integer> pagesNeedingOcr(String bookId, int pageCount) {
        java.util.List<Integer> out = new java.util.ArrayList<Integer>();
        boolean[] done = new boolean[pageCount];
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT page FROM page_text WHERE book_id=? AND (source='OCR' OR length(trim(text))>0)",
                new String[]{bookId});
        try {
            while (c.moveToNext()) {
                int p = c.getInt(0);
                if (p >= 0 && p < pageCount) {
                    done[p] = true;
                }
            }
        } finally {
            c.close();
        }
        for (int i = 0; i < pageCount; i++) {
            if (!done[i]) {
                out.add(i);
            }
        }
        return out;
    }

    /** Texto de todas las paginas en orden; las no procesadas salen vacias. */
    public String[] loadAll(String bookId, int pageCount) {
        String[] out = new String[pageCount];
        for (int i = 0; i < pageCount; i++) {
            out[i] = "";
        }
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT page, text FROM page_text WHERE book_id=?", new String[]{bookId});
        try {
            while (c.moveToNext()) {
                int p = c.getInt(0);
                if (p >= 0 && p < pageCount) {
                    out[p] = c.getString(1);
                }
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void deleteAll(String bookId) {
        helper.getWritableDatabase().delete("page_text", "book_id=?", new String[]{bookId});
    }

    private int count(String sql, String bookId) {
        Cursor c = helper.getReadableDatabase().rawQuery(sql, new String[]{bookId});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }
}
