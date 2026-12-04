package com.smartreader.app.scanner;

import android.content.Context;

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.contentstream.PDFStreamEngine;
import com.tom_roush.pdfbox.contentstream.operator.DrawObject;
import com.tom_roush.pdfbox.contentstream.operator.Operator;
import com.tom_roush.pdfbox.contentstream.operator.state.Concatenate;
import com.tom_roush.pdfbox.contentstream.operator.state.Restore;
import com.tom_roush.pdfbox.contentstream.operator.state.Save;
import com.tom_roush.pdfbox.contentstream.operator.state.SetGraphicsStateParameters;
import com.tom_roush.pdfbox.contentstream.operator.state.SetMatrix;
import com.tom_roush.pdfbox.cos.COSBase;
import com.tom_roush.pdfbox.cos.COSName;
import com.tom_roush.pdfbox.pdmodel.PDPage;
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle;
import com.tom_roush.pdfbox.pdmodel.graphics.PDXObject;
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject;
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject;
import com.tom_roush.pdfbox.util.Matrix;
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

    /**
     * Fotos e ilustraciones de la pagina (0-based) como {x0, y0, x1, y1} en fracciones de la pagina, con y
     * desde arriba. Se ignoran adornos diminutos y las imagenes que ocupan casi toda la pagina (paginas escaneadas).
     */
    public List<float[]> imageBoxes(int page, boolean allowFullPage) throws IOException {
        List<float[]> out = new ArrayList<float[]>();
        PDPage pg = doc.getPage(page);
        if (pg.getRotation() != 0) {
            return out;
        }
        PDRectangle box = pg.getCropBox();
        float pw = box.getWidth();
        float ph = box.getHeight();
        if (pw <= 0 || ph <= 0) {
            return out;
        }
        ImageFinder finder = new ImageFinder();
        finder.processPage(pg);
        for (float[] b : finder.boxes) {
            float w = Math.abs(b[2]) / pw;
            float h = Math.abs(b[3]) / ph;
            if (w < 0.12f || h < 0.06f || (!allowFullPage && w > 0.9f && h > 0.8f)) {
                continue;
            }
            float x0 = Math.max(0f, (b[0] - box.getLowerLeftX()) / pw);
            float x1 = Math.min(1f, x0 + w);
            float y1 = Math.min(1f, 1f - (b[1] - box.getLowerLeftY()) / ph);
            float y0 = Math.max(0f, y1 - h);
            if (x1 > x0 && y1 > y0) {
                out.add(new float[]{x0, y0, x1, y1});
            }
        }
        java.util.Collections.sort(out, new java.util.Comparator<float[]>() {
            @Override
            public int compare(float[] a, float[] b) {
                return Float.compare(a[1], b[1]);
            }
        });
        return out;
    }

    private static final class ImageFinder extends PDFStreamEngine {
        final List<float[]> boxes = new ArrayList<float[]>();

        ImageFinder() {
            addOperator(new Concatenate());
            addOperator(new DrawObject());
            addOperator(new SetGraphicsStateParameters());
            addOperator(new Save());
            addOperator(new Restore());
            addOperator(new SetMatrix());
        }

        @Override
        protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
            if ("Do".equals(operator.getName()) && !operands.isEmpty() && operands.get(0) instanceof COSName) {
                PDXObject x = getResources().getXObject((COSName) operands.get(0));
                if (x instanceof PDImageXObject) {
                    Matrix m = getGraphicsState().getCurrentTransformationMatrix();
                    boxes.add(new float[]{m.getTranslateX(), m.getTranslateY(), m.getScalingFactorX(), m.getScalingFactorY()});
                } else if (x instanceof PDFormXObject) {
                    showForm((PDFormXObject) x);
                }
            } else {
                super.processOperator(operator, operands);
            }
        }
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
