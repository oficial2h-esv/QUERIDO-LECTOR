package com.smartreader.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.smartreader.app.security.FileValidator;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class FileValidatorTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void detectsFormatByExtension() {
        assertEquals("PDF", FileValidator.formatFromName("Libro.PDF"));
        assertEquals("EPUB", FileValidator.formatFromName("a.epub"));
        assertEquals("TXT", FileValidator.formatFromName("a.txt"));
        assertNull(FileValidator.formatFromName("a.exe"));
        assertNull(FileValidator.formatFromName(null));
    }

    @Test
    public void titleComesFromFileName() {
        assertEquals("Don Quijote", FileValidator.titleFromFileName("/x/Don_Quijote.epub"));
    }

    @Test
    public void pdfNeedsMagicHeader() {
        byte[] ok = "%PDF-1.7 ...".getBytes();
        byte[] bad = "MZ executable".getBytes();
        assertTrue(FileValidator.looksLikePdf(ok, ok.length));
        assertFalse(FileValidator.looksLikePdf(bad, bad.length));
    }

    @Test
    public void textRejectsBinary() {
        assertTrue(FileValidator.looksLikeText("hola".getBytes(), 4));
        assertFalse(FileValidator.looksLikeText(new byte[]{'a', 0, 'b'}, 3));
        assertFalse(FileValidator.looksLikeText(new byte[0], 0));
    }

    @Test
    public void epubNeedsContainer() throws Exception {
        File good = tmp.newFile("good.epub");
        ZipOutputStream z = new ZipOutputStream(new FileOutputStream(good));
        z.putNextEntry(new ZipEntry("META-INF/container.xml"));
        z.write("<container/>".getBytes());
        z.closeEntry();
        z.close();
        assertTrue(FileValidator.isEpub(good));

        File notZip = tmp.newFile("bad.epub");
        FileOutputStream f = new FileOutputStream(notZip);
        f.write("no zip".getBytes());
        f.close();
        assertFalse(FileValidator.isEpub(notZip));
    }
}
