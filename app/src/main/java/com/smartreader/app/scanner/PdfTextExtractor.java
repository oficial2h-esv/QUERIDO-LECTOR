package com.smartreader.app.scanner;

import android.content.Context;

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.font.PDFont;
import com.tom_roush.pdfbox.pdmodel.font.PDFontDescriptor;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.tom_roush.pdfbox.text.TextPosition;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Extrae el texto incrustado de un PDF, pagina a pagina (no sirve para PDF escaneados: ver {@link OcrEngine}). */
public final class PdfTextExtractor implements java.io.Closeable {
    private final PDDocument doc;
    private final PDFTextStripper stripper;
    private final LineCollector collector;
    private final int pageCount;

    private PdfTextExtractor(PDDocument doc) throws IOException {
        this.doc = doc;
        this.stripper = new PDFTextStripper();
        this.collector = new LineCollector();
        this.pageCount = doc.getNumberOfPages();
    }

    public static PdfTextExtractor open(Context context, File file) throws IOException {
        PDFBoxResourceLoader.init(context.getApplicationContext());
        // Los datos pesados van a un archivo temporal para no agotar la memoria de tabletas antiguas.
        PDDocument d = PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly());
        try {
            return new PdfTextExtractor(d);
        } catch (IOException e) {
            d.close();
            throw e;
        }
    }

    public int pageCount() {
        return pageCount;
    }

    /** Texto de la pagina (0-based), con espacios normalizados. Cadena vacia si no tiene texto. */
    public String extract(int page) throws IOException {
        stripper.setStartPage(page + 1);
        stripper.setEndPage(page + 1);
        return normalize(stripper.getText(doc));
    }

    /**
     * Texto de la pagina con su estructura literaria (parrafos, sangrias, versos, titulos y estilos),
     * deducida de la posicion de cada palabra. Cadena vacia si la pagina no tiene texto.
     */
    public LiteraryLayout.Result extractLayout(int page) throws IOException {
        collector.begin();
        collector.setStartPage(page + 1);
        collector.setEndPage(page + 1);
        collector.getText(doc);
        return LiteraryLayout.build(collector.finish());
    }

    private static final class LineCollector extends PDFTextStripper {
        private final List<LiteraryLayout.Line> done = new ArrayList<LiteraryLayout.Line>();
        private final StringBuilder text = new StringBuilder();
        private final List<int[]> runs = new ArrayList<int[]>();
        private float lineX;
        private float lineRight;
        private float lineY;
        private float lineSize;
        private boolean open;

        LineCollector() throws IOException {
            setSortByPosition(true);
        }

        void begin() {
            done.clear();
            text.setLength(0);
            runs.clear();
            open = false;
        }

        List<LiteraryLayout.Line> finish() {
            flush();
            return new ArrayList<LiteraryLayout.Line>(done);
        }

        private void flush() {
            if (open && text.length() > 0) {
                done.add(new LiteraryLayout.Line(text.toString(), lineX, lineRight, lineY, lineSize,
                        new ArrayList<int[]>(runs)));
            }
            text.setLength(0);
            runs.clear();
            open = false;
        }

        @Override
        protected void writeString(String word, List<TextPosition> positions) throws IOException {
            if (positions == null || positions.isEmpty() || word.length() == 0) {
                return;
            }
            TextPosition first = positions.get(0);
            TextPosition last = positions.get(positions.size() - 1);
            float x = first.getXDirAdj();
            float right = last.getXDirAdj() + last.getWidthDirAdj();
            float y = first.getYDirAdj();
            float size = Math.max(1f, first.getFontSizeInPt());
            if (open && (Math.abs(y - lineY) > 0.6f * size || x < lineRight - size)) {
                flush();
            }
            if (!open) {
                open = true;
                lineX = x;
                lineY = y;
                lineSize = size;
            } else {
                float gap = x - lineRight;
                float spaceW = size * 0.25f;
                int spaces = gap > 3f * spaceW ? Math.min(4, Math.round(gap / spaceW)) : 1;
                for (int i = 0; i < spaces; i++) {
                    text.append(' ');
                }
            }
            int base = text.length();
            text.append(word);
            lineRight = right;
            addRuns(word, positions, base);
        }

        private void addRuns(String word, List<TextPosition> positions, int base) {
            int total = 0;
            for (TextPosition p : positions) {
                total += p.getUnicode().length();
            }
            if (total != word.length()) {
                int f = flagsOf(positions.get(0));
                if (f != 0) {
                    runs.add(new int[]{base, base + word.length(), f});
                }
                return;
            }
            int pos = base;
            for (TextPosition p : positions) {
                int len = p.getUnicode().length();
                int f = flagsOf(p);
                if (f != 0 && len > 0) {
                    int[] lastRun = runs.isEmpty() ? null : runs.get(runs.size() - 1);
                    if (lastRun != null && lastRun[2] == f && lastRun[1] >= pos - 1) {
                        lastRun[1] = pos + len;
                    } else {
                        runs.add(new int[]{pos, pos + len, f});
                    }
                }
                pos += len;
            }
        }

        private static int flagsOf(TextPosition p) {
            PDFont font = p.getFont();
            if (font == null) {
                return 0;
            }
            PDFontDescriptor d = font.getFontDescriptor();
            return LiteraryLayout.fontFlags(font.getName(), d != null && d.isItalic(), d != null && d.isForceBold(),
                    d == null ? 0f : d.getFontWeight());
        }
    }

    static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String t = raw.replace("\r\n", "\n").replace('\r', '\n').replace('\u00a0', ' ');
        // Une lineas partidas por el maquetado, conservando los parrafos (linea en blanco).
        t = t.replaceAll("(?<=[^\\n.!?:;\"”»)])\\n(?=[^\\n])", " ");
        t = t.replaceAll("[ \\t]+", " ").replaceAll(" ?\\n ?", "\n").replaceAll("\\n{3,}", "\n\n");
        return t.trim();
    }

    @Override
    public void close() {
        try {
            doc.close();
        } catch (IOException ignored) {
            // nada que hacer al cerrar
        }
    }
}
