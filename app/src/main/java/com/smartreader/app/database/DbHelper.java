package com.smartreader.app.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Base SQLite local. Cada cambio de esquema exige subir VERSION y migrar en onUpgrade. */
public final class DbHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "smartreader.db";
    public static final int VERSION = 6;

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
        createReadingTables(db);
        createPageTextTable(db);
        createTranslationTable(db);
    }

    /** v1.0.3: traducciones guardadas aparte del texto original, una por (libro, capitulo, idioma). */
    private static void createTranslationTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS translations ("
                + "book_id TEXT NOT NULL REFERENCES books(id) ON DELETE CASCADE,"
                + "chapter INTEGER NOT NULL,"
                + "lang TEXT NOT NULL,"
                + "text TEXT NOT NULL,"
                + "updated_at INTEGER NOT NULL,"
                + "PRIMARY KEY (book_id, chapter, lang))");
    }

    /** Texto por pagina de PDF (extraido o por OCR). source: TEXT, OCR o NONE (pagina sin texto). layout=1: estructura literaria (v1.0.2). */
    private static void createPageTextTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE page_text ("
                + "book_id TEXT NOT NULL REFERENCES books(id) ON DELETE CASCADE,"
                + "page INTEGER NOT NULL,"
                + "text TEXT NOT NULL,"
                + "source TEXT NOT NULL,"
                + "spans TEXT NOT NULL DEFAULT '',"
                + "layout INTEGER NOT NULL DEFAULT 0,"
                + "PRIMARY KEY (book_id, page))");
    }

    /** Fase 3: progreso de lectura, marcadores y notas. La posicion es (capitulo, desplazamiento de caracteres). */
    private static void createReadingTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE reading_progress ("
                + "book_id TEXT NOT NULL REFERENCES books(id) ON DELETE CASCADE,"
                + "owner_id TEXT NOT NULL,"
                + "chapter INTEGER NOT NULL,"
                + "char_offset INTEGER NOT NULL,"
                + "percent INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL,"
                + "last_line TEXT NOT NULL DEFAULT '',"
                + "PRIMARY KEY (book_id, owner_id))");
        db.execSQL("CREATE TABLE bookmarks ("
                + "id TEXT PRIMARY KEY,"
                + "book_id TEXT NOT NULL REFERENCES books(id) ON DELETE CASCADE,"
                + "owner_id TEXT NOT NULL,"
                + "chapter INTEGER NOT NULL,"
                + "char_offset INTEGER NOT NULL,"
                + "label TEXT,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE notes ("
                + "id TEXT PRIMARY KEY,"
                + "book_id TEXT NOT NULL REFERENCES books(id) ON DELETE CASCADE,"
                + "owner_id TEXT NOT NULL,"
                + "chapter INTEGER NOT NULL,"
                + "char_offset INTEGER NOT NULL,"
                + "quote TEXT,"
                + "text TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_bookmarks_book ON bookmarks(owner_id, book_id)");
        db.execSQL("CREATE INDEX idx_notes_book ON notes(owner_id, book_id)");
        db.execSQL("CREATE INDEX idx_progress_updated ON reading_progress(owner_id, updated_at)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createReadingTables(db);
        }
        if (oldVersion < 5) {
            createTranslationTable(db);
        }
        if (oldVersion >= 2 && oldVersion < 6) {
            // v1.0.4: ultima linea leida en el historial
            db.execSQL("ALTER TABLE reading_progress ADD COLUMN last_line TEXT NOT NULL DEFAULT ''");
        }
        if (oldVersion < 3) {
            createPageTextTable(db);
        } else if (oldVersion < 4) {
            // v1.0.2: estilos y bandera de estructura literaria; el texto anterior se conserva intacto.
            db.execSQL("ALTER TABLE page_text ADD COLUMN spans TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE page_text ADD COLUMN layout INTEGER NOT NULL DEFAULT 0");
        }
    }
}
