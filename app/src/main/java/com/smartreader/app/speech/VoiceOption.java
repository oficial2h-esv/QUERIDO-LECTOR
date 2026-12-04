package com.smartreader.app.speech;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Una voz ofrecida por un motor TTS, con los datos necesarios para ordenarla y mostrarla. */
public final class VoiceOption {
    public static final int GENDER_UNKNOWN = 0;
    public static final int GENDER_FEMALE = 1;
    public static final int GENDER_MALE = 2;

    public final String name;
    public final String locale;
    /** Calidad de Android (100 muy baja ... 500 muy alta); 300 si se desconoce. */
    public final int quality;
    public final boolean network;
    /** El motor la ofrece pero sus datos aun no estan en el dispositivo. */
    public final boolean downloadable;
    public final int gender;

    public VoiceOption(String name, String locale, int quality, boolean network, boolean downloadable) {
        this.name = name;
        this.locale = locale;
        this.quality = quality;
        this.network = network;
        this.downloadable = downloadable;
        this.gender = guessGender(name);
    }

    /** Ningun estandar de Android informa el genero: se deduce del nombre solo si lo declara. */
    static int guessGender(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ENGLISH);
        if (n.contains("female") || n.contains("femenin") || n.contains("woman") || n.contains("mujer")) {
            return GENDER_FEMALE;
        }
        if (n.contains("male") || n.contains("masculin") || n.contains("hombre")) {
            return GENDER_MALE;
        }
        return GENDER_UNKNOWN;
    }

    /** Voces "naturales": calidad alta o nombre de red neuronal. */
    public boolean isNatural() {
        String n = name == null ? "" : name.toLowerCase(Locale.ENGLISH);
        return quality >= 400 || n.contains("neural") || n.contains("natural") || n.contains("wavenet");
    }

    /** Mayor puntaje = se muestra antes: naturales instaladas, luego instaladas, luego descargables. */
    public int score() {
        int s = quality;
        if (isNatural()) {
            s += 1000;
        }
        if (downloadable) {
            s -= 600;
        } else {
            s += 500;
        }
        return s;
    }

    /** Ordena por puntaje descendente y luego por nombre. */
    public static void sort(List<VoiceOption> voices) {
        Collections.sort(voices, new Comparator<VoiceOption>() {
            @Override
            public int compare(VoiceOption a, VoiceOption b) {
                int d = b.score() - a.score();
                return d != 0 ? d : a.name.compareToIgnoreCase(b.name);
            }
        });
    }

    /** @param gender GENDER_UNKNOWN = sin filtro; las de genero desconocido siempre se conservan. */
    public boolean matchesGender(int wanted) {
        return wanted == GENDER_UNKNOWN || gender == GENDER_UNKNOWN || gender == wanted;
    }
}
