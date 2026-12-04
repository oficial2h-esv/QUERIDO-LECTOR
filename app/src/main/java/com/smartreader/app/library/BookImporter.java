package com.smartreader.app.library;

import android.content.Context;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.reader.PdfBook;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.security.FileValidator;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.UUID;

/**
 * Importa un libro (PDF, EPUB o TXT) a la biblioteca personal: copia al almacenamiento privado de la app,
 * valida el contenido, evita duplicados por SHA-256 y extrae metadatos cuando es posible.
 * Debe ejecutarse fuera del hilo principal.
 */
public class BookImporter {

    /** Error esperado con un mensaje para el usuario. */
    public static class ImportException extends Exception {
        public final int messageRes;

        public ImportException(int messageRes) {
            super("import error");
            this.messageRes = messageRes;
        }
    }

    private final Context context;
    private final BookRepository books;

    public BookImporter(Context context) {
        this.context = context.getApplicationContext();
        this.books = new BookRepository(this.context, LocalUser.ID);
    }

    public Book importBook(InputStream in, String displayName, long declaredSize)
            throws ImportException, IOException {
        String format = FileValidator.formatFromName(displayName);
        if (format == null) {
            throw new ImportException(R.string.import_unsupported);
        }
        if (declaredSize > FileValidator.MAX_BOOK_BYTES) {
            throw new ImportException(R.string.import_too_large);
        }
        File dir = new File(context.getFilesDir(), "books");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("No se pudo crear " + dir);
        }
        if (declaredSize > 0 && dir.getUsableSpace() < declaredSize) {
            throw new ImportException(R.string.import_no_space);
        }

        String id = UUID.randomUUID().toString();
        File tmp = new File(dir, id + ".part");
        File dest = null;
        boolean done = false;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] head = new byte[4096];
            int headLen = 0;
            long total = 0;
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > FileValidator.MAX_BOOK_BYTES) {
                        throw new ImportException(R.string.import_too_large);
                    }
                    if (headLen < head.length) {
                        int c = Math.min(n, head.length - headLen);
                        System.arraycopy(buf, 0, head, headLen, c);
                        headLen += c;
                    }
                    md.update(buf, 0, n);
                    out.write(buf, 0, n);
                }
            } finally {
                out.close();
            }

            boolean valid;
            if (Book.FORMAT_PDF.equals(format)) {
                valid = FileValidator.looksLikePdf(head, headLen);
            } else if (Book.FORMAT_EPUB.equals(format)) {
                valid = FileValidator.isEpub(tmp);
            } else {
                valid = FileValidator.looksLikeText(head, headLen);
            }
            if (!valid) {
                throw new ImportException(R.string.import_invalid);
            }

            String hash = toHex(md.digest());
            if (books.existsByHash(hash)) {
                throw new ImportException(R.string.import_duplicate);
            }

            dest = new File(dir, id + "." + format.toLowerCase(Locale.ROOT));
            if (!tmp.renameTo(dest)) {
                throw new IOException("No se pudo mover el archivo");
            }

            Book b = new Book();
            b.id = id;
            b.ownerId = LocalUser.ID;
            b.addedBy = LocalUser.ID;
            b.title = FileValidator.titleFromFileName(displayName);
            b.format = format;
            b.fileSize = total;
            b.createdAt = System.currentTimeMillis();
            b.filePath = dest.getAbsolutePath();
            b.contentHash = hash;
            if (Book.FORMAT_EPUB.equals(format)) {
                try {
                    EpubMetadata.read(dest, b);
                } catch (Exception e) {
                    // metadatos opcionales: se conserva el titulo del nombre de archivo
                }
            }
            if (Book.FORMAT_PDF.equals(format)) {
                readPdfInfo(dest, b);
            }
            if (!books.insert(b)) {
                throw new IOException("No se pudo guardar el libro");
            }
            done = true;
            CoverGenerator.ensureCover(context, books, b);
            return b;
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e.getMessage());
        } finally {
            tmp.delete();
            if (!done && dest != null) {
                dest.delete();
            }
        }
    }

    /** Numero de paginas, titulo y autor del PDF cuando el archivo los declara. */
    private void readPdfInfo(File file, Book b) {
        PdfBook pdf = null;
        try {
            pdf = PdfBook.open(context, file);
            b.pageCount = pdf.pageCount();
            String[] meta = pdf.meta();
            if (meta[0] != null && meta[0].trim().length() > 1) {
                b.title = limit(meta[0]);
            }
            if (meta[1] != null && meta[1].trim().length() > 0) {
                b.author = limit(meta[1]);
            }
            if (meta[2] != null && meta[2].trim().length() > 0) {
                b.description = limit(meta[2]);
            }
        } catch (Throwable ignored) {
            // metadatos opcionales: se conserva el titulo del nombre de archivo
        } finally {
            if (pdf != null) {
                pdf.close();
            }
        }
    }

    private static String limit(String s) {
        String t = s.trim();
        return t.length() > 300 ? t.substring(0, 300) : t;
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte x : bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", x));
        }
        return sb.toString();
    }
}
