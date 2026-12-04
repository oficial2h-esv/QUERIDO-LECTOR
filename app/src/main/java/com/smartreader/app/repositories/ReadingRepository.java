package com.smartreader.app.repositories;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.smartreader.app.database.DbHelper;
import com.smartreader.app.models.Bookmark;
import com.smartreader.app.models.Note;
import com.smartreader.app.models.ReadingProgress;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Progreso, marcadores y notas de un propietario. Toda consulta filtra por owner_id. */
public class ReadingRepository {
    private final DbHelper helper;
    private final String ownerId;

    public ReadingRepository(Context context, String ownerId) {
        this.helper = DbHelper.get(context);
        this.ownerId = ownerId;
    }

    /**
     * Tras reescanear una pagina de PDF (capitulo = pagina), traslada progreso, marcadores y notas a su
     * posicion equivalente en el texto nuevo. No borra nada.
     */
    public void remapChapter(String bookId, int chapter, String oldText, String newText) {
        SQLiteDatabase db = helper.getWritableDatabase();
        for (String table : new String[]{"reading_progress", "bookmarks", "notes"}) {
            Cursor c = db.rawQuery("SELECT rowid, char_offset FROM " + table
                    + " WHERE book_id=? AND owner_id=? AND chapter=?",
                    new String[]{bookId, ownerId, String.valueOf(chapter)});
            List<long[]> updates = new ArrayList<long[]>();
            try {
                while (c.moveToNext()) {
                    updates.add(new long[]{c.getLong(0), c.getInt(1)});
                }
            } finally {
                c.close();
            }
            for (long[] u : updates) {
                int mapped = com.smartreader.app.scanner.OffsetMapper.map(oldText, newText, (int) u[1]);
                db.execSQL("UPDATE " + table + " SET char_offset=? WHERE rowid=?",
                        new Object[]{mapped, u[0]});
            }
        }
    }

    // ---- progreso e historial ----

    public void saveProgress(String bookId, int chapter, int charOffset, int percent) {
        saveProgress(bookId, chapter, charOffset, percent, "");
    }

    public void saveProgress(String bookId, int chapter, int charOffset, int percent, String lastLine) {
        ContentValues v = new ContentValues();
        v.put("book_id", bookId);
        v.put("owner_id", ownerId);
        v.put("chapter", chapter);
        v.put("char_offset", charOffset);
        v.put("percent", percent);
        v.put("updated_at", System.currentTimeMillis());
        v.put("last_line", lastLine == null ? "" : lastLine);
        helper.getWritableDatabase().insertWithOnConflict("reading_progress", null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    public ReadingProgress getProgress(String bookId) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT p.book_id, b.title, p.chapter, p.char_offset, p.percent, p.updated_at, p.last_line "
                        + "FROM reading_progress p JOIN books b ON b.id=p.book_id AND b.owner_id=p.owner_id "
                        + "WHERE p.owner_id=? AND p.book_id=?", new String[]{ownerId, bookId});
        try {
            return c.moveToFirst() ? progressFrom(c) : null;
        } finally {
            c.close();
        }
    }

    /** Libros leidos, del mas reciente al mas antiguo. */
    public List<ReadingProgress> history() {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT p.book_id, b.title, p.chapter, p.char_offset, p.percent, p.updated_at, p.last_line "
                        + "FROM reading_progress p JOIN books b ON b.id=p.book_id AND b.owner_id=p.owner_id "
                        + "WHERE p.owner_id=? ORDER BY p.updated_at DESC", new String[]{ownerId});
        List<ReadingProgress> out = new ArrayList<ReadingProgress>();
        try {
            while (c.moveToNext()) {
                out.add(progressFrom(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    public ReadingProgress lastRead() {
        List<ReadingProgress> h = history();
        return h.isEmpty() ? null : h.get(0);
    }

    public void deleteProgress(String bookId) {
        helper.getWritableDatabase().delete("reading_progress", "owner_id=? AND book_id=?",
                new String[]{ownerId, bookId});
    }

    private ReadingProgress progressFrom(Cursor c) {
        ReadingProgress p = new ReadingProgress();
        p.bookId = c.getString(0);
        p.bookTitle = c.getString(1);
        p.chapter = c.getInt(2);
        p.charOffset = c.getInt(3);
        p.percent = c.getInt(4);
        p.updatedAt = c.getLong(5);
        p.lastLine = c.getString(6);
        return p;
    }

    // ---- marcadores ----

    public void addBookmark(String bookId, int chapter, int charOffset, String label) {
        ContentValues v = new ContentValues();
        v.put("id", UUID.randomUUID().toString());
        v.put("book_id", bookId);
        v.put("owner_id", ownerId);
        v.put("chapter", chapter);
        v.put("char_offset", charOffset);
        v.put("label", label);
        v.put("created_at", System.currentTimeMillis());
        helper.getWritableDatabase().insert("bookmarks", null, v);
    }

    /** Marcador dentro de [from, to) del capitulo, o null. */
    public Bookmark findBookmark(String bookId, int chapter, int from, int to) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT m.id, m.book_id, b.title, m.chapter, m.char_offset, m.label, m.created_at "
                        + "FROM bookmarks m JOIN books b ON b.id=m.book_id AND b.owner_id=m.owner_id "
                        + "WHERE m.owner_id=? AND m.book_id=? AND m.chapter=? AND m.char_offset>=? AND m.char_offset<? "
                        + "LIMIT 1",
                new String[]{ownerId, bookId, String.valueOf(chapter), String.valueOf(from), String.valueOf(to)});
        try {
            return c.moveToFirst() ? bookmarkFrom(c) : null;
        } finally {
            c.close();
        }
    }

    /** @param bookId libro concreto o null para todos. */
    public List<Bookmark> listBookmarks(String bookId) {
        String sql = "SELECT m.id, m.book_id, b.title, m.chapter, m.char_offset, m.label, m.created_at "
                + "FROM bookmarks m JOIN books b ON b.id=m.book_id AND b.owner_id=m.owner_id "
                + "WHERE m.owner_id=?";
        String[] args = bookId == null ? new String[]{ownerId} : new String[]{ownerId, bookId};
        if (bookId != null) {
            sql += " AND m.book_id=?";
        }
        Cursor c = helper.getReadableDatabase().rawQuery(
                sql + " ORDER BY b.title COLLATE NOCASE, m.chapter, m.char_offset", args);
        List<Bookmark> out = new ArrayList<Bookmark>();
        try {
            while (c.moveToNext()) {
                out.add(bookmarkFrom(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void deleteBookmark(String id) {
        helper.getWritableDatabase().delete("bookmarks", "id=? AND owner_id=?", new String[]{id, ownerId});
    }

    private Bookmark bookmarkFrom(Cursor c) {
        Bookmark m = new Bookmark();
        m.id = c.getString(0);
        m.bookId = c.getString(1);
        m.bookTitle = c.getString(2);
        m.chapter = c.getInt(3);
        m.charOffset = c.getInt(4);
        m.label = c.getString(5);
        m.createdAt = c.getLong(6);
        return m;
    }

    // ---- notas ----

    public void addNote(String bookId, int chapter, int charOffset, String quote, String text) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("id", UUID.randomUUID().toString());
        v.put("book_id", bookId);
        v.put("owner_id", ownerId);
        v.put("chapter", chapter);
        v.put("char_offset", charOffset);
        v.put("quote", quote);
        v.put("text", text);
        v.put("created_at", now);
        v.put("updated_at", now);
        helper.getWritableDatabase().insert("notes", null, v);
    }

    public void updateNoteText(String id, String text) {
        ContentValues v = new ContentValues();
        v.put("text", text);
        v.put("updated_at", System.currentTimeMillis());
        helper.getWritableDatabase().update("notes", v, "id=? AND owner_id=?", new String[]{id, ownerId});
    }

    /** @param bookId libro concreto o null para todos. */
    public List<Note> listNotes(String bookId) {
        String sql = "SELECT n.id, n.book_id, b.title, n.chapter, n.char_offset, n.quote, n.text, "
                + "n.created_at, n.updated_at FROM notes n "
                + "JOIN books b ON b.id=n.book_id AND b.owner_id=n.owner_id WHERE n.owner_id=?";
        String[] args = bookId == null ? new String[]{ownerId} : new String[]{ownerId, bookId};
        if (bookId != null) {
            sql += " AND n.book_id=?";
        }
        Cursor c = helper.getReadableDatabase().rawQuery(
                sql + " ORDER BY b.title COLLATE NOCASE, n.chapter, n.char_offset", args);
        List<Note> out = new ArrayList<Note>();
        try {
            while (c.moveToNext()) {
                Note n = new Note();
                n.id = c.getString(0);
                n.bookId = c.getString(1);
                n.bookTitle = c.getString(2);
                n.chapter = c.getInt(3);
                n.charOffset = c.getInt(4);
                n.quote = c.getString(5);
                n.text = c.getString(6);
                n.createdAt = c.getLong(7);
                n.updatedAt = c.getLong(8);
                out.add(n);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void deleteNote(String id) {
        helper.getWritableDatabase().delete("notes", "id=? AND owner_id=?", new String[]{id, ownerId});
    }
}
