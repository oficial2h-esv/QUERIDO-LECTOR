package com.smartreader.app.repositories;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.smartreader.app.database.DbHelper;

/** Traducciones guardadas para leer sin conexion; nunca sustituyen al texto original. */
public final class TranslationRepository {

    private final DbHelper helper;

    public TranslationRepository(Context context) {
        helper = DbHelper.get(context);
    }

    public void save(String bookId, int chapter, String lang, String text) {
        ContentValues v = new ContentValues();
        v.put("book_id", bookId);
        v.put("chapter", chapter);
        v.put("lang", lang);
        v.put("text", text);
        v.put("updated_at", System.currentTimeMillis());
        helper.getWritableDatabase().insertWithOnConflict("translations", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** @return la traduccion o null si no existe. */
    public String load(String bookId, int chapter, String lang) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT text FROM translations WHERE book_id=? AND chapter=? AND lang=?",
                new String[]{bookId, String.valueOf(chapter), lang});
        try {
            return c.moveToFirst() ? c.getString(0) : null;
        } finally {
            c.close();
        }
    }

    public boolean has(String bookId, int chapter, String lang) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT 1 FROM translations WHERE book_id=? AND chapter=? AND lang=?",
                new String[]{bookId, String.valueOf(chapter), lang});
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    public int count(String bookId, String lang) {
        Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM translations WHERE book_id=? AND lang=?", new String[]{bookId, lang});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }
}
