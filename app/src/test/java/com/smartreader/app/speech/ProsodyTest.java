package com.smartreader.app.speech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class ProsodyTest {
    private static List<Prosody.Unit> plan(String t) {
        List<int[]> s = SentenceSplitter.split(t);
        return Prosody.plan(t, s.get(0)[0], s.get(0)[1], s.size() > 1 ? s.get(1)[0] : t.length());
    }

    @Test
    public void splitsAtCommasWithPauses() {
        List<Prosody.Unit> u = plan("Entro, miro, y se fue.");
        assertEquals(3, u.size());
        assertEquals(Prosody.PAUSE_COMMA, u.get(0).pauseMs);
        assertEquals(Prosody.PAUSE_COMMA, u.get(1).pauseMs);
        assertEquals(Prosody.PAUSE_PERIOD, u.get(2).pauseMs);
        assertTrue(u.get(2).last);
    }

    @Test
    public void ellipsisPausesLonger() {
        assertEquals(Prosody.PAUSE_ELLIPSIS, plan("No sé\u2026").get(0).pauseMs);
        assertEquals(Prosody.PAUSE_ELLIPSIS, plan("No sé...").get(0).pauseMs);
    }

    @Test
    public void questionAndExclamationOnlyOnLastClause() {
        List<Prosody.Unit> u = plan("Dime, \u00bfquien eres?");
        assertEquals(Prosody.NORMAL, u.get(0).kind);
        assertEquals(Prosody.QUESTION, u.get(1).kind);
        assertEquals(Prosody.EXCLAMATION, plan("\u00a1Vete!").get(0).kind);
    }

    @Test
    public void dialogDashMarksDialog() {
        assertEquals(Prosody.DIALOG, plan("\u2014Hola, amigo.").get(1).kind);
    }

    @Test
    public void paragraphAndLineBreaksAddPause() {
        List<int[]> s = SentenceSplitter.split("Uno.\n\nDos.");
        List<Prosody.Unit> u = Prosody.plan("Uno.\n\nDos.", s.get(0)[0], s.get(0)[1], s.get(1)[0]);
        assertEquals(Prosody.PAUSE_PERIOD + Prosody.PAUSE_PARAGRAPH, u.get(0).pauseMs);
        s = SentenceSplitter.split("Verso uno.\nVerso dos.");
        u = Prosody.plan("Verso uno.\nVerso dos.", s.get(0)[0], s.get(0)[1], s.get(1)[0]);
        assertEquals(Prosody.PAUSE_PERIOD + Prosody.PAUSE_LINE, u.get(0).pauseMs);
    }

    @Test
    public void unitsKeepOriginalCharacters() {
        String t = "Dijo \u00abno, nunca\u00bb: y se fue.";
        List<Prosody.Unit> u = plan(t);
        assertEquals("Dijo \u00abno,", t.substring(u.get(0).start, u.get(0).end));
        assertEquals("y se fue.", t.substring(u.get(u.size() - 1).start, u.get(u.size() - 1).end));
    }

    @Test
    public void wordTimingIsMonotonicAndRateScaled() {
        String t = "Una frase de cinco palabras.";
        List<int[]> w = SpeechTiming.words(t, 0, t.length());
        assertEquals(5, w.size());
        long[] a = SpeechTiming.startTimes(t, w, 100);
        long[] b = SpeechTiming.startTimes(t, w, 200);
        for (int i = 1; i < a.length; i++) {
            assertTrue(a[i] > a[i - 1]);
        }
        assertTrue(b[4] < a[4]);
        assertEquals(2, SpeechTiming.wordAt(w, t.indexOf("de") + 1));
    }

    @Test
    public void voicesSortNaturalInstalledFirstAndFilterGender() {
        List<VoiceOption> v = new ArrayList<VoiceOption>();
        v.add(new VoiceOption("es-low", "es", 200, false, false));
        v.add(new VoiceOption("es-download", "es", 400, false, true));
        v.add(new VoiceOption("es-neural-female", "es", 400, false, false));
        v.add(new VoiceOption("es-male-normal", "es", 300, false, false));
        VoiceOption.sort(v);
        assertEquals("es-neural-female", v.get(0).name);
        assertEquals("es-low", v.get(v.size() - 1).name);
        assertTrue(v.get(0).matchesGender(VoiceOption.GENDER_FEMALE));
        assertTrue(!v.get(0).matchesGender(VoiceOption.GENDER_MALE));
    }
}
