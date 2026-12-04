package com.smartreader.app.speech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class SentenceSplitterTest {

    @Test
    public void splitsBySentenceKeepingOffsets() {
        String t = "Hola mundo. ¿Cómo estás? Bien!\nOtra línea";
        List<int[]> s = SentenceSplitter.split(t);
        assertEquals(4, s.size());
        assertEquals("Hola mundo.", t.substring(s.get(0)[0], s.get(0)[1]));
        assertEquals("Bien!", t.substring(s.get(2)[0], s.get(2)[1]));
        assertEquals("Otra línea", t.substring(s.get(3)[0], s.get(3)[1]));
    }

    @Test
    public void doesNotCutDecimalsAndLongTextIsChunked() {
        List<int[]> a = SentenceSplitter.split("Vale 3.5 euros.");
        assertEquals(1, a.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 600; i++) {
            sb.append("palabra ");
        }
        for (int[] r : SentenceSplitter.split(sb)) {
            assertTrue(r[1] - r[0] <= SentenceSplitter.MAX_CHUNK);
        }
    }

    @Test
    public void indexAtFindsSentence() {
        List<int[]> s = SentenceSplitter.split("Uno. Dos. Tres.");
        assertEquals(1, SentenceSplitter.indexAt(s, 6));
    }
}
