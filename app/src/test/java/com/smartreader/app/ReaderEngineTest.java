package com.smartreader.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.smartreader.app.reader.BookContent;
import com.smartreader.app.reader.Chapter;
import com.smartreader.app.reader.EpubParser;
import com.smartreader.app.reader.Labels;
import com.smartreader.app.reader.Searcher;
import com.smartreader.app.reader.TxtParser;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ReaderEngineTest {
    private static final Labels LABELS = new Labels("Inicio", "Parte %d");

    @Test
    public void txtDetectsChaptersAndKeepsFrontMatter() {
        String raw = "Un libro de prueba con texto previo suficiente.\n\n"
                + "CAPITULO 1\n\nPrimer capitulo con contenido.\n\n"
                + "Capítulo 2: La vuelta\n\nSegundo capitulo con contenido.\n\n"
                + "II\n\nTercero.\n";
        List<Chapter> ch = TxtParser.parse(raw, "Libro", LABELS);
        assertEquals(4, ch.size());
        assertEquals("Inicio", ch.get(0).title);
        assertEquals("CAPITULO 1", ch.get(1).title);
        assertEquals("Capítulo 2: La vuelta", ch.get(2).title);
        assertEquals("II", ch.get(3).title);
        assertTrue(ch.get(1).text.startsWith("Primer capitulo"));
    }

    @Test
    public void txtWithoutHeadingsIsSplitIntoParts() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1500; i++) {
            sb.append("Este es un parrafo de relleno numero ").append(i).append(" del libro.\n\n");
        }
        List<Chapter> ch = TxtParser.parse(sb.toString(), "Libro", LABELS);
        assertTrue(ch.size() > 2);
        assertEquals("Parte 1", ch.get(0).title);
        for (Chapter c : ch) {
            assertTrue(c.text.length() < 60000);
        }
    }

    @Test
    public void txtHardWrappedLinesAreJoined() {
        String line = "Esta linea esta cortada a mano como en los libros de Gutenberg y mide unos";
        String raw = line + "\n" + line + "\n" + line + "\n\n" + line + "\n" + line + "\n";
        List<Chapter> ch = TxtParser.parse(raw, "Libro", LABELS);
        assertEquals(1, ch.size());
        assertEquals(2, ch.get(0).text.split("\n\n").length);
    }

    @Test
    public void epubReadsSpineInOrderWithTocTitles() throws Exception {
        File f = File.createTempFile("test", ".epub");
        f.deleteOnExit();
        ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f));
        put(z, "META-INF/container.xml",
                "<container><rootfiles><rootfile full-path=\"OEBPS/content.opf\"/></rootfiles></container>");
        put(z, "OEBPS/content.opf", "<package><manifest>"
                + "<item id=\"b\" href=\"text/b.xhtml\" media-type=\"application/xhtml+xml\"/>"
                + "<item id=\"a\" href=\"text/a%20x.xhtml\" media-type=\"application/xhtml+xml\"/>"
                + "<item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/>"
                + "</manifest><spine><itemref idref=\"a\"/><itemref idref=\"b\"/></spine></package>");
        put(z, "OEBPS/toc.ncx", "<ncx><navMap><navPoint><navLabel><text>Uno</text></navLabel>"
                + "<content src=\"text/a%20x.xhtml\"/></navPoint></navMap></ncx>");
        put(z, "OEBPS/text/a x.xhtml", "<html><head><title>t</title></head><body><h1>Ignorado</h1>"
                + "<p>Hola &amp; adi&#243;s, mundo.</p><p>Segundo p&aacute;rrafo.</p></body></html>");
        put(z, "OEBPS/text/b.xhtml", "<html><body><h2>Segundo</h2><p>Texto del segundo capitulo.</p></body></html>");
        z.close();

        List<Chapter> ch = EpubParser.parse(f, LABELS);
        assertEquals(2, ch.size());
        assertEquals("Uno", ch.get(0).title);
        assertEquals("Segundo", ch.get(1).title);
        assertTrue(ch.get(0).text.contains("Hola & adiós, mundo."));
        assertTrue(ch.get(0).text.contains("\n\n"));
    }

    @Test
    public void searchFindsCaseInsensitiveHitsWithPositions() {
        List<Chapter> ch = new ArrayList<Chapter>();
        ch.add(new Chapter("A", "El Sol sale. Otro sol."));
        ch.add(new Chapter("B", "SOL de nuevo"));
        List<Searcher.Hit> hits = Searcher.search(new BookContent(ch), "sol", 10);
        assertEquals(3, hits.size());
        assertEquals(3, hits.get(0).offset);
        assertEquals(1, hits.get(2).chapter);
        assertEquals(0, Searcher.search(new BookContent(ch), "s", 10).size());
    }

    @Test
    public void progressIsIndependentOfLayoutAndMapsBackToChapter() {
        List<Chapter> ch = new ArrayList<Chapter>();
        ch.add(new Chapter("A", "0123456789"));
        ch.add(new Chapter("B", "0123456789"));
        BookContent c = new BookContent(ch);
        assertEquals(50, c.percent(1, 0));
        assertEquals(75, c.percent(1, 5));
        assertEquals(1, c.chapterAt(10));
        assertEquals(0, c.chapterAt(9));
        assertEquals(100, c.percent(1, 999));
    }

    private static void put(ZipOutputStream z, String name, String body) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(body.getBytes("UTF-8"));
        z.closeEntry();
    }
}
