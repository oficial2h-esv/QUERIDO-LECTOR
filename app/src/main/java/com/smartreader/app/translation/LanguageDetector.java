package com.smartreader.app.translation;

import java.util.Locale;

/** Detecta es/en/pt/fr/it/de por palabras frecuentes. Sin red; devuelve "" si no hay certeza. */
public final class LanguageDetector {

    private static final String[][] WORDS = {
            {"es", "el la los las de que y en un una por con para es se no su al lo como mas pero sus le ya o fue este"},
            {"en", "the and of to in is that it was for on with as he she his her you at by this had not are but from they"},
            {"pt", "o a os as de que e em um uma por com para os nao se na do da dos das mais como mas foi ele ela seu sua"},
            {"fr", "le la les des et en un une du que qui dans pour pas sur au avec est il elle ce se ne vous nous"},
            {"it", "il lo la i gli le di che e in un una per con non su si del della dei come ma era lui lei suo"},
            {"de", "der die das und in den von zu mit sich des auf fur ist im dem nicht ein eine als auch es war er sie"},
    };

    private LanguageDetector() {
    }

    public static String detect(CharSequence text) {
        if (text == null || text.length() < 40) {
            return "";
        }
        String t = text.length() > 6000 ? text.subSequence(0, 6000).toString() : text.toString();
        String[] tokens = t.toLowerCase(Locale.ENGLISH).split("[^\\p{L}]+");
        int best = 0;
        int second = 0;
        String lang = "";
        for (String[] entry : WORDS) {
            java.util.HashSet<String> set = new java.util.HashSet<String>(java.util.Arrays.asList(entry[1].split(" ")));
            int score = 0;
            for (String w : tokens) {
                if (set.contains(w)) {
                    score++;
                }
            }
            if (score > best) {
                second = best;
                best = score;
                lang = entry[0];
            } else if (score > second) {
                second = score;
            }
        }
        return best >= 8 && best > second * 1.15 ? lang : "";
    }
}
