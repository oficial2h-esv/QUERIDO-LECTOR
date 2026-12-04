package com.smartreader.app.library;

import android.util.Xml;

import com.smartreader.app.models.Book;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Extrae titulo, autor, idioma, descripcion y ano de un EPUB (contenedor OPF). */
final class EpubMetadata {
    private static final int MAX_XML_BYTES = 1024 * 1024;
    private static final int MAX_TEXT = 4000;

    private EpubMetadata() {
    }

    static void read(File epub, Book book) throws IOException, XmlPullParserException {
        ZipFile zip = new ZipFile(epub);
        try {
            ZipEntry container = zip.getEntry("META-INF/container.xml");
            if (container == null) {
                return;
            }
            String opfPath = rootFilePath(readLimited(zip.getInputStream(container)));
            ZipEntry opf = opfPath == null ? null : zip.getEntry(opfPath);
            if (opf == null) {
                return;
            }
            parseOpf(readLimited(zip.getInputStream(opf)), book);
        } finally {
            zip.close();
        }
    }

    private static final int MAX_COVER_BYTES = 6 * 1024 * 1024;

    /** Bytes de la imagen de portada declarada en el OPF (EPUB 2 y 3), o null. */
    static byte[] coverImage(File epub) throws IOException, XmlPullParserException {
        ZipFile zip = new ZipFile(epub);
        try {
            ZipEntry container = zip.getEntry("META-INF/container.xml");
            if (container == null) {
                return null;
            }
            String opfPath = rootFilePath(readLimited(zip.getInputStream(container)));
            ZipEntry opf = opfPath == null ? null : zip.getEntry(opfPath);
            if (opf == null) {
                return null;
            }
            XmlPullParser p = Xml.newPullParser();
            p.setInput(new ByteArrayInputStream(readLimited(zip.getInputStream(opf))), null);
            String coverId = null;
            String coverHref = null;
            java.util.Map<String, String> hrefById = new java.util.HashMap<String, String>();
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev != XmlPullParser.START_TAG) {
                    continue;
                }
                String name = local(p.getName());
                if ("meta".equals(name) && "cover".equals(p.getAttributeValue(null, "name"))) {
                    coverId = p.getAttributeValue(null, "content");
                } else if ("item".equals(name)) {
                    String id = p.getAttributeValue(null, "id");
                    String href = p.getAttributeValue(null, "href");
                    String props = p.getAttributeValue(null, "properties");
                    if (id != null && href != null) {
                        hrefById.put(id, href);
                    }
                    if (href != null && props != null && props.contains("cover-image")) {
                        coverHref = href;
                    }
                }
            }
            if (coverHref == null && coverId != null) {
                coverHref = hrefById.get(coverId);
            }
            if (coverHref == null) {
                return null;
            }
            int slash = opfPath.lastIndexOf('/');
            String base = slash >= 0 ? opfPath.substring(0, slash + 1) : "";
            String path = java.net.URLDecoder.decode(coverHref, "UTF-8");
            ZipEntry img = zip.getEntry(base + path);
            if (img == null || img.getSize() > MAX_COVER_BYTES) {
                return null;
            }
            InputStream in = zip.getInputStream(img);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_COVER_BYTES) {
                        return null;
                    }
                }
                return out.toByteArray();
            } finally {
                in.close();
            }
        } finally {
            zip.close();
        }
    }

    private static String rootFilePath(byte[] xml) throws XmlPullParserException, IOException {
        XmlPullParser p = Xml.newPullParser();
        p.setInput(new ByteArrayInputStream(xml), null);
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
            if (ev == XmlPullParser.START_TAG && "rootfile".equals(local(p.getName()))) {
                return p.getAttributeValue(null, "full-path");
            }
        }
        return null;
    }

    private static void parseOpf(byte[] xml, Book book) throws XmlPullParserException, IOException {
        XmlPullParser p = Xml.newPullParser();
        p.setInput(new ByteArrayInputStream(xml), null);
        boolean hasTitle = false;
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
            if (ev != XmlPullParser.START_TAG) {
                continue;
            }
            String name = local(p.getName());
            if ("title".equals(name) && !hasTitle) {
                String t = clean(p.nextText());
                if (t.length() > 0) {
                    book.title = t;
                    hasTitle = true;
                }
            } else if ("creator".equals(name) && book.author == null) {
                String t = clean(p.nextText());
                book.author = t.length() > 0 ? t : null;
            } else if ("description".equals(name) && book.description == null) {
                String t = clean(p.nextText());
                book.description = t.length() > 0 ? t : null;
            } else if ("language".equals(name) && book.originalLanguage == null) {
                String t = clean(p.nextText()).toLowerCase(java.util.Locale.ROOT);
                if (t.length() >= 2) {
                    book.originalLanguage = t.substring(0, 2);
                    book.availableLanguages = book.originalLanguage;
                }
            } else if ("date".equals(name) && book.year == 0) {
                book.year = yearOf(clean(p.nextText()));
            }
        }
    }

    static int yearOf(String date) {
        if (date.length() >= 4) {
            try {
                int y = Integer.parseInt(date.substring(0, 4));
                if (y > 0) {
                    return y;
                }
            } catch (NumberFormatException ignored) {
                // sin ano valido
            }
        }
        return 0;
    }

    private static String local(String qualified) {
        int i = qualified.indexOf(':');
        return i >= 0 ? qualified.substring(i + 1) : qualified;
    }

    private static String clean(String s) {
        String t = s == null ? "" : s.trim();
        return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT) : t;
    }

    /** Lee como maximo MAX_XML_BYTES para no cargar entradas ZIP gigantes. */
    private static byte[] readLimited(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                if (out.size() > MAX_XML_BYTES) {
                    throw new IOException("XML demasiado grande");
                }
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }
}
