package com.smartreader.app.ui;

import com.smartreader.app.models.Category;

import java.util.ArrayList;
import java.util.List;

/** Elemento de Spinner de categorias. id null = sin valor. */
final class CategoryOption {
    final String id;
    final String label;

    CategoryOption(String id, String label) {
        this.id = id;
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }

    /** Opciones iniciales + categorias (subcategorias con sangria). */
    static List<CategoryOption> build(List<CategoryOption> leading, List<Category> categories) {
        List<CategoryOption> out = new ArrayList<CategoryOption>(leading);
        for (Category c : categories) {
            out.add(new CategoryOption(c.id, (c.parentId == null ? "" : "    ") + c.name));
        }
        return out;
    }

    static int indexOf(List<CategoryOption> options, String id) {
        for (int i = 0; i < options.size(); i++) {
            String oid = options.get(i).id;
            if (oid == null ? id == null : oid.equals(id)) {
                return i;
            }
        }
        return 0;
    }
}
