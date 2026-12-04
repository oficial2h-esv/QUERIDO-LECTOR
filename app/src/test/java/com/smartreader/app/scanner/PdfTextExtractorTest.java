package com.smartreader.app.scanner;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PdfTextExtractorTest {
    @Test
    public void joinsWrappedLinesButKeepsParagraphs() {
        String raw = "Esta es una frase partida\npor el maquetado del PDF.\n\nNuevo parrafo.\r\nOtra linea\n";
        assertEquals("Esta es una frase partida por el maquetado del PDF.\n\nNuevo parrafo.\nOtra linea",
                PdfTextExtractor.normalize(raw));
    }

    @Test
    public void emptyAndNullGiveEmptyString() {
        assertEquals("", PdfTextExtractor.normalize(null));
        assertEquals("", PdfTextExtractor.normalize(" \n \n"));
    }

    @Test
    public void collapsesSpacesAndBlankLines() {
        assertEquals("a b.\n\nc", PdfTextExtractor.normalize("a   b.\n\n\n\nc"));
    }
}
