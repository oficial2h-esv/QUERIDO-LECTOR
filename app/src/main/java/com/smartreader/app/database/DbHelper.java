package com.smartreader.app.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Base SQLite local. Cada cambio de esquema exige subir VERSION y migrar en onUpgrade. */
public final class DbHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "smartreader.db";
    public static final int VERSION = 1;

    private static DbHelper instance;

    private DbHelper(Context context) {
        super(context, DB_NAME, null, VERSION);
    }

    public static synchronized DbHelper get(Context context) {
        if (instance == null) {
            instance = new DbHelper(context.getApplicationContext());
        }
        return instance;
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE categories ("
                + "id TEXT PRIMARY KEY,"
                + "owner_id TEXT NOT NULL,"
                + "name TEXT NOT NULL,"
                + "parent_id TEXT REFERENCES categories(id) ON DELETE SET NULL,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE books ("
                + "id TEXT PRIMARY KEY,"
                + "owner_id TEXT NOT NULL,"
                + "title TEXT NOT NULL,"
                + "subtitle TEXT,"
                + "author TEXT,"
                + "author_bio TEXT,"
                + "description TEXT,"
                + "synopsis TEXT,"
                + "category_id TEXT REFERENCES categories(id) ON DELETE SET NULL,"
                + "year INTEGER NOT NULL DEFAULT 0,"
                + "original_language TEXT,"
                + "available_languages TEXT,"
                + "page_count INTEGER NOT NULL DEFAULT 0,"
                + "chapter_count INTEGER NOT NULL DEFAULT 0,"
                + "format TEXT NOT NULL,"
                + "file_size INTEGER NOT NULL DEFAULT 0,"
                + "publication_status TEXT NOT NULL,"
                + "added_by TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "file_path TEXT NOT NULL,"
                + "cover_path TEXT,"
                + "content_hash TEXT NOT NULL)");
        db.execSQL("CREATE UNIQUE INDEX idx_books_owner_hash ON books(owner_id, content_hash)");
        db.execSQL("CREATE INDEX idx_books_category ON books(category_id)");
        db.execSQL("CREATE INDEX idx_categories_owner ON categories(owner_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1: no hay migraciones todavia.
    }
}
