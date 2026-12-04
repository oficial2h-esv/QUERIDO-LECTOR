package com.smartreader.app.scanner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.smartreader.app.reader.StyleSpans;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class LiteraryLayoutTest {
    private static final float CW = 5f;

    private static LiteraryLayout.Line line(String t, float x, float y, float size) {
        return new LiteraryLayout.Line(t, x, x + t.length() * CW, y, size, null);
    }

    /** Linea que llega al margen derecho (700). */
    private static LiteraryLayout.Line full(String t, float x, float y) {
        return new LiteraryLayout.Line(t, x, 700f, y, 12f, null);
    }

    @Test
    public void joinsWrappedLinesAndKeepsIndentedParagraphs() {
        List<LiteraryLayout.Line> in = Arrays.asList(
                full("Era una tarde larga y el sol caia sobre los techos de la ciudad vieja", 100, 100),
                line("mientras ella esperaba en la plaza.", 100, 114, 12),
                full("Otro parrafo empieza aqui con sangria y llega al final de la linea ok", 130, 128),
                line("y termina.", 100, 142, 12));
        String t = LiteraryLayout.build(in).text;
        assertTrue(t, t.startsWith("Era una tarde larga"));
        assertTrue(t, t.contains("vieja mientras ella esperaba en la plaza.\n"));
        assertTrue(t, t.endsWith("linea ok y termina."));
    }

    @Test
    public void keepsPoemLinesAndStanzaBreaks() {
        List<LiteraryLayout.Line> in = Arrays.asList(
                full("Esto es texto de relleno para fijar el margen derecho de la pagina completa", 100, 50),
                full("Esto es texto de relleno para fijar el margen derecho de la pagina completa", 100, 64),
                full("Esto es texto de relleno para fijar el margen derecho de la pagina completa", 100, 78),
                line("Verso uno", 100, 92, 12),
                line("Verso dos", 100, 106, 12),
                line("Verso tres", 100, 140, 12));
        String t = LiteraryLayout.build(in).text;
        assertTrue(t, t.endsWith("Verso uno\nVerso dos\n\nVerso tres"));
    }

    @Test
    public void keepsDialogDashesOnTheirOwnLine() {
        List<LiteraryLayout.Line> in = Arrays.asList(
                full("Esto es texto de relleno para fijar el margen derecho de la pagina completa", 100, 50),
                full("\u2014Hola, \u00bfquien eres? \u2014pregunto con la voz temblando por el miedo que sentia", 100, 64),
                line("\u2014Nadie... \u00a1vete!", 100, 78, 12));
        String t = LiteraryLayout.build(in).text;
        assertTrue(t, t.contains("\n\u2014Hola, \u00bfquien eres? \u2014pregunto"));
        assertTrue(t, t.endsWith("sentia\n\u2014Nadie... \u00a1vete!"));
    }

    @Test
    public void detectsTitleBySizeAndDropsPageNumber() {
        List<LiteraryLayout.Line> in = Arrays.asList(
                line("CAPITULO PRIMERO", 280, 60, 20),
                full("Texto del primer parrafo que ocupa toda la linea disponible en la pagina", 100, 100),
                line("fin.", 100, 114, 12),
                line("12", 340, 700, 10));
        LiteraryLayout.Result r = LiteraryLayout.build(in);
        assertTrue(r.text, r.text.startsWith("CAPITULO PRIMERO\n\nTexto del primer"));
        assertTrue(r.text, r.text.endsWith("pagina fin."));
        assertEquals("0,16," + StyleSpans.TITLE, r.spans);
    }

    @Test
    public void neverChangesWords() {
        List<LiteraryLayout.Line> in = Arrays.asList(
                full("Dijo: \u00abno\u2026 \u00bfseguro?\u00bb y se fue, ", 100, 100),
                line("sin mas.", 100, 114, 12));
        assertEquals("Dijo: \u00abno\u2026 \u00bfseguro?\u00bb y se fue, sin mas.",
                LiteraryLayout.build(in).text);
    }

    @Test
    public void carriesItalicRuns() {
        List<int[]> runs = new ArrayList<int[]>();
        runs.add(new int[]{5, 9, StyleSpans.ITALIC});
        LiteraryLayout.Line l = new LiteraryLayout.Line("Una  casa", 100, 145, 100, 12, runs);
        LiteraryLayout.Result r = LiteraryLayout.build(Arrays.asList(l));
        assertEquals("Una  casa", r.text);
        assertEquals("5,9," + StyleSpans.ITALIC, r.spans);
    }

    @Test
    public void emptyInputGivesEmptyText() {
        assertEquals("", LiteraryLayout.build(new ArrayList<LiteraryLayout.Line>()).text);
    }

    @Test
    public void fontFlagsFromName() {
        assertEquals(StyleSpans.BOLD | StyleSpans.ITALIC,
                LiteraryLayout.fontFlags("ABCDEF+Garamond-BoldItalic", false, false, 0));
        assertEquals(StyleSpans.ITALIC, LiteraryLayout.fontFlags("Times-Roman", true, false, 0));
        assertEquals(0, LiteraryLayout.fontFlags("Times-Roman", false, false, 400));
    }
}
