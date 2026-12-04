package com.smartreader.app.library;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.smartreader.app.models.Book;
import com.smartreader.app.reader.PdfBook;
import com.smartreader.app.repositories.BookRepository;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Crea la portada de un libro y la guarda como JPEG en el almacenamiento privado:
 * PDF = primera pagina, EPUB = imagen de portada declarada, y para TXT o si falla, una portada generada
 * con el titulo y el autor. Ejecutar fuera del hilo principal.
 */
public final class CoverGenerator {
    public static final int WIDTH = 300;
    public static final int HEIGHT = 420;
    private static final int NAVY = 0xFF0F1B2D;
    private static final int GOLD = 0xFFC9A227;
    private static final int CREAM = 0xFFF5EFE0;

    private CoverGenerator() {
    }

    /** Garantiza que el libro tenga portada; actualiza la base de datos si se crea. */
    public static void ensureCover(Context context, BookRepository books, Book book) {
        if (book.coverPath != null && new File(book.coverPath).isFile()) {
            return;
        }
        Bitmap bmp = null;
        try {
            if (Book.FORMAT_PDF.equals(book.format)) {
                bmp = fromPdf(context, book);
            } else if (Book.FORMAT_EPUB.equals(book.format)) {
                bmp = fromEpub(book);
            }
        } catch (Throwable ignored) {
            // se usa la portada generada
        }
        if (bmp == null) {
            bmp = generated(book.title, book.author);
        }
        File dir = new File(context.getFilesDir(), "covers");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            bmp.recycle();
            return;
        }
        File out = new File(dir, book.id + ".jpg");
        try {
            FileOutputStream fos = new FileOutputStream(out);
            try {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            } finally {
                fos.close();
            }
            book.coverPath = out.getAbsolutePath();
            books.update(book);
        } catch (IOException e) {
            out.delete();
        } finally {
            bmp.recycle();
        }
    }

    private static Bitmap fromPdf(Context context, Book book) throws IOException {
        PdfBook pdf = PdfBook.open(context, new File(book.filePath));
        try {
            return pdf.render(0, WIDTH, HEIGHT, 1f);
        } finally {
            pdf.close();
        }
    }

    private static Bitmap fromEpub(Book book) throws Exception {
        byte[] data = EpubMetadata.coverImage(new File(book.filePath));
        if (data == null) {
            return null;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= WIDTH && o.outHeight / (sample * 2) >= HEIGHT) {
            sample *= 2;
        }
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap src = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (src == null) {
            return null;
        }
        float k = Math.min((float) WIDTH / src.getWidth(), (float) HEIGHT / src.getHeight());
        if (k >= 1f) {
            return src;
        }
        Bitmap scaled = Bitmap.createScaledBitmap(src, Math.max(1, Math.round(src.getWidth() * k)),
                Math.max(1, Math.round(src.getHeight() * k)), true);
        if (scaled != src) {
            src.recycle();
        }
        return scaled;
    }

    /** Portada para TXT o cuando no hay imagen: fondo azul oscuro, marco dorado, titulo crema. */
    static Bitmap generated(String title, String author) {
        Bitmap bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(NAVY);
        Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
        frame.setColor(GOLD);
        frame.setStyle(Paint.Style.STROKE);
        frame.setStrokeWidth(4);
        c.drawRect(new Rect(14, 14, WIDTH - 14, HEIGHT - 14), frame);

        int inner = WIDTH - 64;
        String t = title == null || title.trim().length() == 0 ? "?" : title.trim();
        if (t.length() > 120) {
            t = t.substring(0, 117) + "...";
        }
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(CREAM);
        tp.setFakeBoldText(true);
        StaticLayout layout = null;
        for (float size = 34; size >= 14; size -= 2) {
            tp.setTextSize(size);
            layout = new StaticLayout(t, tp, inner, Layout.Alignment.ALIGN_CENTER, 1.1f, 0f, false);
            if (layout.getHeight() <= HEIGHT - 190) {
                break;
            }
        }
        c.save();
        c.translate(32, 40 + Math.max(0, (HEIGHT - 190 - layout.getHeight()) / 2f));
        layout.draw(c);
        c.restore();

        if (author != null && author.trim().length() > 0) {
            TextPaint ap = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            ap.setColor(GOLD);
            ap.setTextSize(18);
            StaticLayout al = new StaticLayout(author.trim(), ap, inner, Layout.Alignment.ALIGN_CENTER,
                    1f, 0f, false);
            c.save();
            c.translate(32, HEIGHT - 40 - Math.min(al.getHeight(), 60));
            c.clipRect(0, 0, inner, 60);
            al.draw(c);
            c.restore();
        }
        return bmp;
    }
}
