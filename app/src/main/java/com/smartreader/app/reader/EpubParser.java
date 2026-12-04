package com.smartreader.app.reader;

import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Lee el texto de un EPUB siguiendo el orden del "spine". Solo texto: las imagenes y el
 * formato original no se muestran todavia (pendiente, ver DEVELOPMENT_PROGRESS.md).
 */
public final class EpubParser {
    private static final int MAX_ENTRY_BYTES = 20 * 1024 * 1024;
    private static final int MIN_CHAPTER_CHARS = 20;

    private static final Pattern FULL_PATH = Pattern.compile("full-path\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern TAG = Pattern.compile("<(item|itemref)\\b([^>]*)>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR = Pattern.compile("([a-zA-Z:_-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
    private static final Pattern NAV_POINT = Pattern.compile(
            "<navLabel>\\s*<text>(.*?)</text>\\s*</navLabel>\\s*<content\\s+src\\s*=\\s*[\"']([^\"']+)[\"']",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern NAV_LINK = Pattern.compile(
            "<a\\b[^>]*href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern HEADING = Pattern.compile("<h[1-3]\\b[^>]*>(.*?)</h[1-3]>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE = Pattern.compile("<title\\b[^>]*>(.*?)</title>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private EpubParser() {
    }

    public static List<Chapter> parse(File epub, Labels labels) throws IOException {
        ZipFile zip = new ZipFile(epub);
        try {
            ZipEntry container = zip.getEntry("META-INF/container.xml");
            if (container == null) {
                throw new IOException("not an epub");
            }
            Matcher m = FULL_PATH.matcher(TextUtil.decode(
                    TextUtil.readLimited(zip.getInputStream(container), MAX_ENTRY_BYTES)));
            if (!m.find()) {
                throw new IOException("no rootfile");
            }
            String opfPath = m.group(1);
            ZipEntry opfEntry = zip.getEntry(opfPath);
            if (opfEntry == null) {
                throw new IOException("opf missing");
            }
            String opf = TextUtil.decode(TextUtil.readLimited(zip.getInputStream(opfEntry), MAX_ENTRY_BYTES));
            String baseDir = opfPath.contains("/") ? opfPath.substring(0, opfPath.lastIndexOf('/') + 1) : "";

            Map<String, String> hrefById = new HashMap<String, String>();
            String tocHref = null;
            String navHref = null;
            List<String> spine = new ArrayList<String>();
            Matcher t = TAG.matcher(opf);
            while (t.find()) {
                Map<String, String> a = attrs(t.group(2));
                if ("item".equalsIgnoreCase(t.group(1))) {
                    String id = a.get("id");
                    String href = a.get("href");
                    if (id != null && href != null) {
                        hrefById.put(id, href);
                        if ("application/x-dtbncx+xml".equals(a.get("media-type"))) {
                            tocHref = href;
                        }
                        String props = a.get("properties");
                        if (props != null && props.contains("nav")) {
                            navHref = href;
                        }
                    }
                } else if (a.get("idref") != null) {
                    spine.add(a.get("idref"));
                }
            }

            Map<String, String> tocLabels = new HashMap<String, String>();
            if (navHref != null) {
                readNav(zip, resolve(baseDir, navHref), tocLabels);
            }
            if (tocLabels.isEmpty() && tocHref != null) {
                readNcx(zip, resolve(baseDir, tocHref), tocLabels);
            }

            List<Chapter> chapters = new ArrayList<Chapter>();
            int n = 0;
            for (String idref : spine) {
                String href = hrefById.get(idref);
                if (href == null) {
                    continue;
                }
                String path = resolve(baseDir, href);
                ZipEntry e = zip.getEntry(path);
                if (e == null) {
                    continue;
                }
                String html = TextUtil.decode(TextUtil.readLimited(zip.getInputStream(e), MAX_ENTRY_BYTES));
                String text = htmlToText(html);
                if (text.length() < MIN_CHAPTER_CHARS) {
                    continue;
                }
                n++;
                String title = tocLabels.get(path);
                if (title == null || title.length() == 0) {
                    title = firstHeading(html);
                }
                if (title == null || title.length() == 0) {
                    title = labels.part(n);
                }
                chapters.add(new Chapter(title, text));
            }
            return TextUtil.splitLong(chapters, labels);
        } finally {
            zip.close();
        }
    }

    private static void readNcx(ZipFile zip, String path, Map<String, String> out) throws IOException {
        ZipEntry e = zip.getEntry(path);
        if (e == null) {
            return;
        }
        String dir = path.contains("/") ? path.substring(0, path.lastIndexOf('/') + 1) : "";
        Matcher m = NAV_POINT.matcher(TextUtil.decode(TextUtil.readLimited(zip.getInputStream(e), MAX_ENTRY_BYTES)));
        while (m.find()) {
            addLabel(out, resolve(dir, stripFragment(m.group(2))), m.group(1));
        }
    }

    private static void readNav(ZipFile zip, String path, Map<String, String> out) throws IOException {
        ZipEntry e = zip.getEntry(path);
        if (e == null) {
            return;
        }
        String dir = path.contains("/") ? path.substring(0, path.lastIndexOf('/') + 1) : "";
        Matcher m = NAV_LINK.matcher(TextUtil.decode(TextUtil.readLimited(zip.getInputStream(e), MAX_ENTRY_BYTES)));
        while (m.find()) {
            addLabel(out, resolve(dir, stripFragment(m.group(1))), m.group(2));
        }
    }

    private static void addLabel(Map<String, String> out, String path, String rawLabel) {
        String label = clean(rawLabel);
        if (label.length() > 0 && !out.containsKey(path)) {
            out.put(path, label);
        }
    }

    private static String stripFragment(String href) {
        int i = href.indexOf('#');
        return i == -1 ? href : href.substring(0, i);
    }

    private static String firstHeading(String html) {
        Matcher h = HEADING.matcher(html);
        if (h.find()) {
            String s = clean(h.group(1));
            if (s.length() > 0) {
                return s;
            }
        }
        Matcher t = TITLE.matcher(html);
        return t.find() ? clean(t.group(1)) : null;
    }

    private static String clean(String html) {
        return TextUtil.decodeEntities(html.replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " ").trim();
    }

    private static Map<String, String> attrs(String s) {
        Map<String, String> out = new HashMap<String, String>();
        Matcher m = ATTR.matcher(s);
        while (m.find()) {
            out.put(m.group(1), m.group(2) != null ? m.group(2) : m.group(3));
        }
        return out;
    }

    /** Une la ruta base con un href relativo, resolviendo "..", "." y %XX. */
    static String resolve(String baseDir, String href) {
        String h = href;
        try {
            h = URLDecoder.decode(href.replace("+", "%2B"), "UTF-8");
        } catch (Exception ignored) {
            // se usa el href tal cual
        }
        String full = h.startsWith("/") ? h.substring(1) : baseDir + h;
        List<String> parts = new ArrayList<String>();
        for (String p : full.split("/")) {
            if (p.equals("..")) {
                if (!parts.isEmpty()) {
                    parts.remove(parts.size() - 1);
                }
            } else if (p.length() > 0 && !p.equals(".")) {
                parts.add(p);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(p);
        }
        return sb.toString();
    }

    /** XHTML a texto: un parrafo por bloque, separados por linea en blanco. */
    static String htmlToText(String html) {
        String s = html;
        s = s.replaceAll("(?is)<head\\b.*?</head>", " ");
        s = s.replaceAll("(?is)<(script|style)\\b.*?</\\1>", " ");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)</(p|div|h[1-6]|li|tr|blockquote|section|pre)\\s*>", "\n");
        s = s.replaceAll("<[^>]*>", "");
        s = TextUtil.decodeEntities(s);
        StringBuilder out = new StringBuilder();
        for (String line : s.split("\n")) {
            String t = line.replaceAll("[ \\t\\u00A0\\u200B]+", " ").trim();
            if (t.length() > 0) {
                if (out.length() > 0) {
                    out.append("\n\n");
                }
                out.append(t);
            }
        }
        return out.toString();
    }
}
