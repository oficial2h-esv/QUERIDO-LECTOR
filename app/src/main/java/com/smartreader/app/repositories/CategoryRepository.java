package com.smartreader.app.repositories;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.smartreader.app.database.DbHelper;
import com.smartreader.app.models.Category;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CategoryRepository {
    private final DbHelper helper;
    private final String ownerId;

    public CategoryRepository(Context context, String ownerId) {
        this.helper = DbHelper.get(context);
        this.ownerId = ownerId;
    }

    public Category create(String name, String parentId) {
        Category c = new Category();
        c.id = UUID.randomUUID().toString();
        c.ownerId = ownerId;
        c.name = name.trim();
        c.parentId = parentId;
        c.createdAt = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("id", c.id);
        v.put("owner_id", ownerId);
        v.put("name", c.name);
        v.put("parent_id", parentId);
        v.put("created_at", c.createdAt);
        return helper.getWritableDatabase().insert("categories", null, v) == -1 ? null : c;
    }

    /** Categorias principales seguidas de sus subcategorias, ordenadas por nombre. */
    public List<Category> listOrdered() {
        List<Category> all = new ArrayList<Category>();
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor cur = db.rawQuery("SELECT id, name, parent_id, created_at FROM categories "
                + "WHERE owner_id=? ORDER BY name COLLATE NOCASE", new String[]{ownerId});
        try {
            while (cur.moveToNext()) {
                Category c = new Category();
                c.id = cur.getString(0);
                c.ownerId = ownerId;
                c.name = cur.getString(1);
                c.parentId = cur.isNull(2) ? null : cur.getString(2);
                c.createdAt = cur.getLong(3);
                all.add(c);
            }
        } finally {
            cur.close();
        }
        List<Category> ordered = new ArrayList<Category>();
        for (Category parent : all) {
            if (parent.parentId == null) {
                ordered.add(parent);
                for (Category child : all) {
                    if (parent.id.equals(child.parentId)) {
                        ordered.add(child);
                    }
                }
            }
        }
        // Subcategorias cuyo padre fue eliminado quedan con parent_id NULL, asi que ya estan incluidas.
        return ordered;
    }

    /** Los libros de la categoria quedan sin categoria; las subcategorias pasan a principales. */
    public void delete(String id) {
        helper.getWritableDatabase().delete("categories", "id=? AND owner_id=?", new String[]{id, ownerId});
    }
}
