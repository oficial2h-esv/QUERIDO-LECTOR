package com.smartreader.app.translation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class TranslationTest {

    @Test
    public void parsesSegmentsKeepingNewlinesAndEscapes() {
        String json = "[[[\"Hello, how are you?\\n\",\"Hola, ¿cómo estás?\\n\",null,null,1],"
                + "[\"\\\"I'm fine\\u2026\\\"\",\"Estoy bien…\",null,null,1]],null,\"es\"]";
        assertEquals("Hello, how are you?\n\"I'm fine…\"", TranslationParser.parse(json));
    }

    @Test
    public void badResponseIsNull() {
        assertNull(TranslationParser.parse("<html>"));
        assertNull(TranslationParser.parse("[]"));
    }

    @Test
    public void chunksCutOnlyAtLinesAndKeepEverything() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            sb.append("Linea numero ").append(i).append(" con algo de texto.\n");
        }
        String text = sb.toString();
        List<String> parts = TextChunker.split(text, 300);
        assertTrue(parts.size() > 1);
        assertEquals(text, join(parts));
    }

    @Test
    public void hugeLineSplitsAtSentence() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            sb.append("Frase ").append(i).append(" del parrafo. ");
        }
        for (String p : TextChunker.split(sb.toString(), 200)) {
            assertTrue(p.length() <= 205);
        }
    }

    @Test
    public void indentIsRestored() {
        assertEquals("    Hello\n\n  World", TextChunker.restoreIndent("    Hola\n\n  Mundo", "Hello\n\nWorld"));
    }

    @Test
    public void detectsLanguages() {
        assertEquals("es", LanguageDetector.detect("El hombre que vivía en la casa de la colina no era un hombre como los demás, "
                + "y por eso la gente del pueblo no hablaba con él ni lo saludaba en la calle."));
        assertEquals("en", LanguageDetector.detect("The man who lived in the house on the hill was not a man like the others, "
                + "and that is why the people of the village did not speak to him or greet him in the street."));
        assertEquals("", LanguageDetector.detect("corto"));
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(parts.get(i));
        }
        return sb.toString();
    }
}
