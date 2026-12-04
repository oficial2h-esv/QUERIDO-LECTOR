package com.smartreader.app.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.ParcelFileDescriptor;

import com.shockwave.pdfium.PdfDocument;
import com.shockwave.pdfium.PdfiumCore;
import com.shockwave.pdfium.util.Size;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** PDF abierto con PDFium. Conserva las paginas originales; las dibuja como imagen. Acceso serializado. */
public final class PdfBook {
    /** Limite de pixeles por pagina para no agotar la memoria de tabletas antiguas (RGB_565 = 2 bytes/pixel). */
    private static final int MAX_PIXELS = 5 * 1000 * 1000;

    public static final class OutlineEntry {
        public final String title;
        public final int page;
        public final int level;

        OutlineEntry(String title, int page, int level) {
            this.title = title;
            this.page = page;
            this.level = level;
        }
    }

    private final PdfiumCore core;
    private final PdfDocument doc;
    private final ParcelFileDescriptor fd;
    private final int pageCount;
    private boolean closed;

    private PdfBook(PdfiumCore core, PdfDocument doc, ParcelFileDescriptor fd) {
        this.core = core;
        this.doc = doc;
        this.fd = fd;
        this.pageCount = core.getPageCount(doc);
    }

    /** @throws IOException si el archivo esta danado o protegido con contrasena. */
    public static PdfBook open(Context context, File file) throws IOException {
        ParcelFileDescriptor fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        PdfiumCore core = new PdfiumCore(context.getApplicationContext());
        try {
            return new PdfBook(core, core.newDocument(fd), fd);
        } catch (IOException e) {
            fd.close();
            throw e;
        } catch (RuntimeException e) {
            fd.close();
            throw new IOException(String.valueOf(e.getMessage()));
        }
    }

    public int pageCount() {
        return pageCount;
    }

    /** Metadatos del PDF: {titulo, autor, asunto}; elementos nulos o vacios si no existen. */
    public synchronized String[] meta() {
        if (closed) {
            return new String[3];
        }
        PdfDocument.Meta m = core.getDocumentMeta(doc);
        return new String[]{m.getTitle(), m.getAuthor(), m.getSubject()};
    }

    /** Indice (marcadores internos) del PDF, aplanado con su nivel de sangria. Puede estar vacio. */
    public synchronized List<OutlineEntry> outline() {
        List<OutlineEntry> out = new ArrayList<OutlineEntry>();
        if (!closed) {
            collect(core.getTableOfContents(doc), 0, out);
        }
        return out;
    }

    private void collect(List<PdfDocument.Bookmark> nodes, int level, List<OutlineEntry> out) {
        for (PdfDocument.Bookmark b : nodes) {
            int page = (int) b.getPageIdx();
            if (b.getTitle() != null && page >= 0 && page < pageCount) {
                out.add(new OutlineEntry(b.getTitle().trim(), page, level));
            }
            if (b.hasChildren()) {
                collect(b.getChildren(), level + 1, out);
            }
        }
    }

    /**
     * Dibuja una pagina ajustada a la vista y multiplicada por el zoom.
     * @return null si el documento ya se cerro.
     */
    public synchronized Bitmap render(int page, int viewW, int viewH, float zoom) {
        if (closed || page < 0 || page >= pageCount || viewW <= 0 || viewH <= 0) {
            return null;
        }
        core.openPage(doc, page);
        Size size = core.getPageSize(doc, page);
        float pw = Math.max(1, size.getWidth());
        float ph = Math.max(1, size.getHeight());
        float fit = Math.min(viewW / pw, viewH / ph) * zoom;
        int w = Math.max(1, Math.round(pw * fit));
        int h = Math.max(1, Math.round(ph * fit));
        if ((long) w * h > MAX_PIXELS) {
            float k = (float) Math.sqrt((double) MAX_PIXELS / ((long) w * h));
            w = Math.max(1, (int) (w * k));
            h = Math.max(1, (int) (h * k));
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        core.renderPageBitmap(doc, bmp, page, 0, 0, w, h);
        return bmp;
    }

    /** Recorta una zona de la pagina (fracciones x0,y0,x1,y1 desde arriba) con el ancho pedido. */
    public synchronized Bitmap renderCrop(int page, float fx0, float fy0, float fx1, float fy1, int maxW) {
        if (closed || page < 0 || page >= pageCount || maxW <= 0) {
            return null;
        }
        core.openPage(doc, page);
        Size size = core.getPageSize(doc, page);
        float pw = Math.max(1, size.getWidth());
        float ph = Math.max(1, size.getHeight());
        float cw = (fx1 - fx0) * pw;
        float ch = (fy1 - fy0) * ph;
        float scale = Math.min(maxW / cw, 4f);
        int w = Math.max(1, Math.round(cw * scale));
        int h = Math.max(1, Math.round(ch * scale));
        if ((long) w * h > MAX_PIXELS) {
            float k = (float) Math.sqrt((double) MAX_PIXELS / ((long) w * h));
            scale *= k;
            w = Math.max(1, Math.round(cw * scale));
            h = Math.max(1, Math.round(ch * scale));
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        bmp.eraseColor(0xFFFFFFFF);
        int pageW = Math.round(pw * scale);
        int pageH = Math.round(ph * scale);
        core.renderPageBitmap(doc, bmp, page, -Math.round(fx0 * pageW), -Math.round(fy0 * pageH), pageW, pageH);
        return bmp;
    }

    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        core.closeDocument(doc);
        try {
            fd.close();
        } catch (IOException ignored) {
            // nada que hacer al cerrar
        }
    }
}
