package com.smartreader.app.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Rect;

import com.smartreader.app.scanner.PdfTextExtractor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Fotos e ilustraciones de las paginas de un PDF. Se recortan del PDF original (que queda intacto) la primera
 * vez que se abre la pagina y se guardan en disco; despues se leen sin volver a analizar el PDF.
 */
public final class FigureStore {
    private final Context context;
    private final File pdf;
    private final File dir;
    private PdfTextExtractor extractor;
    private PdfBook render;

    public FigureStore(Context context, String bookId, File pdf) {
        this.context = context.getApplicationContext();
        this.pdf = pdf;
        this.dir = new File(this.context.getFilesDir(), "figures/" + bookId);
    }

    /** Imagen compuesta con las figuras de la pagina, del ancho pedido y de alto maximo maxH; null si no hay. */
    public synchronized Bitmap load(int page, int width, int maxH) {
        try {
            List<File> files = files(page, width);
            if (files.isEmpty()) {
                return null;
            }
            return compose(files, width, maxH);
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    private List<File> files(int page, int width) throws IOException {
        List<File> out = new ArrayList<File>();
        File none = new File(dir, "p" + page + ".none");
        if (none.exists()) {
            return out;
        }
        File[] cached = dir.listFiles();
        String prefix = "p" + page + "_";
        if (cached != null) {
            for (File f : cached) {
                if (f.getName().startsWith(prefix)) {
                    out.add(f);
                }
            }
        }
        if (!out.isEmpty()) {
            java.util.Collections.sort(out);
            return out;
        }
        if (!dir.isDirectory() && !dir.mkdirs()) {
            return out;
        }
        if (extractor == null) {
            extractor = PdfTextExtractor.open(context, pdf);
        }
        if (render == null) {
            render = PdfBook.open(context, pdf);
        }
        List<float[]> boxes = extractor.imageBoxes(page);
        for (int i = 0; i < boxes.size() && i < 6; i++) {
            float[] b = boxes.get(i);
            Bitmap bmp = render.renderCrop(page, b[0], b[1], b[2], b[3], Math.max(width, 600));
            if (bmp == null) {
                continue;
            }
            File f = new File(dir, prefix + i + ".jpg");
            FileOutputStream os = new FileOutputStream(f);
            try {
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, os);
                out.add(f);
            } finally {
                os.close();
                bmp.recycle();
            }
        }
        if (out.isEmpty()) {
            new File(dir, "p" + page + ".none").createNewFile();
        }
        return out;
    }

    private static Bitmap compose(List<File> files, int width, int maxH) {
        List<Bitmap> bmps = new ArrayList<Bitmap>();
        int gap = 10;
        float total = 0;
        for (File f : files) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (b != null) {
                bmps.add(b);
                total += b.getHeight() * Math.min(1f, (float) width / b.getWidth()) + gap;
            }
        }
        if (bmps.isEmpty()) {
            return null;
        }
        float k = Math.min(1f, maxH / Math.max(1f, total));
        Bitmap out = Bitmap.createBitmap(width, Math.max(1, (int) total), Bitmap.Config.RGB_565);
        out.eraseColor(0xFFFFFFFF);
        Canvas c = new Canvas(out);
        float y = 0;
        for (Bitmap b : bmps) {
            float s = Math.min(1f, (float) width / b.getWidth());
            int w = Math.round(b.getWidth() * s);
            int h = Math.round(b.getHeight() * s);
            int x = (width - w) / 2;
            c.drawBitmap(b, null, new Rect(x, Math.round(y), x + w, Math.round(y) + h), null);
            y += h + gap;
            b.recycle();
        }
        if (k < 1f) {
            Bitmap small = Bitmap.createScaledBitmap(out, Math.max(1, Math.round(width * k)),
                    Math.max(1, Math.round(out.getHeight() * k)), true);
            out.recycle();
            return small;
        }
        return out;
    }

    public synchronized void close() {
        if (extractor != null) {
            extractor.close();
            extractor = null;
        }
        if (render != null) {
            render.close();
            render = null;
        }
    }
}
