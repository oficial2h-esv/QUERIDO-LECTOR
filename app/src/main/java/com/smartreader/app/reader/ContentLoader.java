package com.smartreader.app.reader;

import com.smartreader.app.models.Book;

import android.content.Context;
import com.smartreader.app.repositories.PageTextRepository;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Carga el contenido legible de un libro segun su formato y lo conserva en memoria (un solo libro). */
public final class ContentLoader {
    private static final int MAX_TXT_BYTES = 30 * 1024 * 1024;

    private static String cachedId;
    private static BookContent cached;

    private ContentLoader() {
    }

    /** El formato no se puede leer con los motores locales actuales (p. ej. PDF, pendiente de Fase 5). */
    public static final class UnsupportedFormatException extends IOException {
        private static final long serialVersionUID = 1L;

        public UnsupportedFormatException(String format) {
            super("unsupported: " + format);
        }
    }

    public static synchronized BookContent load(Context context, Book book, Labels labels) throws IOException {
        if (book.id.equals(cachedId) && cached != null) {
            return cached;
        }
        File file = new File(book.filePath);
        if (!file.isFile()) {
            throw new IOException("file missing");
        }
        List<Chapter> chapters;
        if (Book.FORMAT_TXT.equals(book.format)) {
            String text = TextUtil.decode(TextUtil.readLimited(new java.io.FileInputStream(file), MAX_TXT_BYTES));
            chapters = TxtParser.parse(text, book.title, labels);
        } else if (Book.FORMAT_EPUB.equals(book.format)) {
            chapters = EpubParser.parse(file, labels);
        } else if (Book.FORMAT_PDF.equals(book.format)) {
            chapters = pdfPages(context, book, labels);
        } else {
            throw new UnsupportedFormatException(book.format);
        }
        if (chapters.isEmpty()) {
            throw new IOException("empty book");
        }
        cached = new BookContent(chapters);
        cachedId = book.id;
        return cached;
    }

    /** PDF: un capitulo por pagina, con el texto ya extraido (o por OCR). Capitulo N = pagina N del PDF. */
    private static List<Chapter> pdfPages(Context context, Book book, Labels labels) throws IOException {
        PageTextRepository texts = new PageTextRepository(context);
        if (book.pageCount <= 0 || texts.countWithText(book.id) == 0) {
            throw new NoTextException();
        }
        String[] pages = texts.loadAll(book.id, book.pageCount);
        String[] styles = texts.loadAllSpans(book.id, book.pageCount);
        List<Chapter> out = new ArrayList<Chapter>(pages.length);
        for (int i = 0; i < pages.length; i++) {
            out.add(new Chapter(labels.part(i + 1), pages[i], styles[i]));
        }
        return out;
    }

    /** El PDF aun no tiene texto: hay que extraerlo o aplicar OCR primero. */
    public static final class NoTextException extends IOException {
        private static final long serialVersionUID = 1L;

        public NoTextException() {
            super("no text");
        }
    }

    public static synchronized void forget() {
        cached = null;
        cachedId = null;
    }
}
