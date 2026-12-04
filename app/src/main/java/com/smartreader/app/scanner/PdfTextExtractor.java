package com.smartreader.app.scanner;

import android.content.Context;

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.IOException;

/** Extrae el texto incrustado de un PDF, pagina a pagina (no sirve para PDF escaneados: ver {@link OcrEngine}). */
public final class PdfTextExtractor implements java.io.Closeable {
    private final PDDocument doc;
    private final PDFTextStripper stripper;
    private final int pageCount;

    private PdfTextExtractor(PDDocument doc) throws IOException {
        this.doc = doc;
        this.stripper = new PDFTextStripper();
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
