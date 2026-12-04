package com.smartreader.app.models;

/** Categoría o subcategoría (parentId != null) de la biblioteca de un usuario. */
public class Category {
    public String id;
    public String ownerId;
    public String name;
    public String parentId;
    public long createdAt;
}
