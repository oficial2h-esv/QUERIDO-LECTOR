package com.smartreader.app.repositories;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.smartreader.app.database.DbHelper;
import com.smartreader.app.models.Book;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Libros de un propietario. Toda consulta filtra por owner_id (separacion de datos por usuario). */
public class BookRepository {
    /** Filtro de lista: todas las categorias. */
    public static final String FILTER_ALL = null;
    /** Filtro de lista: libros sin categoria. */
    public static final String FILTER_UNCATEGORIZED = "";

    private static final String COLUMNS = "id, owner_id, title, subtitle, author, author_bio, description, "
            + "synopsis, category_id, year, original_language, available_languages, page_count, chapter_count, "
            + "format, file_size, publication_status, added_by, created_at, file_path, cover_path, content_hash";

    private final DbHelper helper;
    private final String ownerId;

    public BookRepository(Context context, String ownerId) {
        this.helper = DbHelper.get(context);
        this.ownerId = ownerId;
    }

    /** @return true si se inserto. */
    public boolean insert(Book b) {
        return helper.getWritableDatabase().insert("books", null, toValues(b)) != -1;
    }

    public void update(Book b) {
        helper.getWritableDatabase().update("books", toValues(b), "id=? AND owner_id=?",
                new String[]{b.id, ownerId});
    }

    /** Borra el registro y el archivo local del libro. */
    public void delete(Book b) {
        helper.getWritableDatabase().delete("books", "id=? AND owner_id=?", new String[]{b.id, ownerId});
        if (b.filePath != null) {
            new File(b.filePath).delete();
        }
        if (b.coverPath != null) {
            new File(b.coverPath).delete();
        }
    }

    public Book getById(String id) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT " + COLUMNS + " FROM books WHERE id=? AND owner_id=?", new String[]{id, ownerId});
        try {
            return c.moveToFirst() ? fromCursor(c) : null;
        } finally {
            c.close();
        }
    }

    public boolean existsByHash(String hash) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT 1 FROM books WHERE owner_id=? AND content_hash=?", new String[]{ownerId, hash});
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    /** @param categoryFilter FILTER_ALL, FILTER_UNCATEGORIZED o el id de una categoria. */
    public List<Book> list(String categoryFilter) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT " + COLUMNS + " FROM books WHERE owner_id=?";
        String[] args;
        if (categoryFilter == null) {
            args = new String[]{ownerId};
        } else if (categoryFilter.length() == 0) {
            sql += " AND category_id IS NULL";
            args = new String[]{ownerId};
        } else {
            sql += " AND category_id=?";
            args = new String[]{ownerId, categoryFilter};
        }
        Cursor c = db.rawQuery(sql + " ORDER BY title COLLATE NOCASE", args);
        List<Book> out = new ArrayList<Book>();
        try {
            while (c.moveToNext()) {
                out.add(fromCursor(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    private ContentValues toValues(Book b) {
        ContentValues v = new ContentValues();
        v.put("id", b.id);
        v.put("owner_id", ownerId);
        v.put("title", b.title);
        v.put("subtitle", b.subtitle);
        v.put("author", b.author);
        v.put("author_bio", b.authorBio);
        v.put("description", b.description);
        v.put("synopsis", b.synopsis);
        v.put("category_id", b.categoryId);
        v.put("year", b.year);
        v.put("original_language", b.originalLanguage);
        v.put("available_languages", b.availableLanguages);
        v.put("page_count", b.pageCount);
        v.put("chapter_count", b.chapterCount);
        v.put("format", b.format);
        v.put("file_size", b.fileSize);
        v.put("publication_status", b.publicationStatus);
        v.put("added_by", b.addedBy);
        v.put("created_at", b.createdAt);
        v.put("file_path", b.filePath);
        v.put("cover_path", b.coverPath);
        v.put("content_hash", b.contentHash);
        return v;
    }

    private Book fromCursor(Cursor c) {
        Book b = new Book();
        b.id = c.getString(0);
        b.ownerId = c.getString(1);
        b.title = c.getString(2);
        b.subtitle = c.getString(3);
        b.author = c.getString(4);
        b.authorBio = c.getString(5);
        b.description = c.getString(6);
        b.synopsis = c.getString(7);
        b.categoryId = c.getString(8);
        b.year = c.getInt(9);
        b.originalLanguage = c.getString(10);
        b.availableLanguages = c.getString(11);
        b.pageCount = c.getInt(12);
        b.chapterCount = c.getInt(13);
        b.format = c.getString(14);
        b.fileSize = c.getLong(15);
        b.publicationStatus = c.getString(16);
        b.addedBy = c.getString(17);
        b.createdAt = c.getLong(18);
        b.filePath = c.getString(19);
        b.coverPath = c.getString(20);
        b.contentHash = c.getString(21);
        return b;
    }
}
