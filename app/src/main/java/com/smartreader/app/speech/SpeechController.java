package com.smartreader.app.speech;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * Lectura en voz alta (Read Me) con el TextToSpeech del dispositivo, sin red ni servicios en segundo plano.
 * Cada oracion se narra por fragmentos (coma, punto y coma, dos puntos) con silencios literarios entre ellos
 * y una entonacion segun sea pregunta, exclamacion o dialogo. El avance por palabra usa el seguimiento nativo
 * del motor (Android 8+); sin el (p. ej. Android 4.2.2) se estima con {@link SpeechTiming}.
 */
public final class SpeechController {

    public interface Listener {
        /** El motor esta listo (o fallo; ver {@link #isReady()}). */
        void onReady(boolean ok);

        /** Va a narrarse el fragmento [start, end) del texto. */
        void onSentence(int start, int end);

        /** Se esta pronunciando la palabra [start, end) del texto. */
        void onWord(int start, int end);

        /** Termino el texto cargado. */
        void onFinished();

        void onStateChanged(boolean speaking);
    }

    private static final String[] CANDIDATE_LANGUAGES = {"es", "es-ES", "es-MX", "es-US", "en", "en-US", "en-GB",
            "en-AU", "en-IN", "pt", "pt-BR", "pt-PT", "fr-FR", "it-IT", "de-DE", "ca-ES"};

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private TextToSpeech tts;
    private boolean ready;
    private String enginePackage;
    private String language = "es";
    private String voiceName = "";
    private int ratePercent = 100;
    private int pitchPercent = 100;
    private int pauseIntensity = 100;

    private CharSequence text = "";
    private List<int[]> sentences = new ArrayList<int[]>();
    private int index;
    private boolean speaking;
    private int token;
    /** Posicion desde la que continuar dentro de la oracion actual; -1 = desde su inicio. */
    private int resumeOffset = -1;
    private int lastWordStart = -1;
    private boolean rangeSeen;
    private List<Prosody.Unit> units = new ArrayList<Prosody.Unit>();
    private int[] unitBase = new int[0];

    public SpeechController(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    /** Inicia o reinicia el motor; engine vacio = motor predeterminado. */
    public void init(String engine) {
        shutdownEngine();
        enginePackage = engine == null || engine.length() == 0 ? null : engine;
        TextToSpeech.OnInitListener cb = new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                ready = status == TextToSpeech.SUCCESS && tts != null;
                if (ready) {
                    tts.setOnUtteranceProgressListener(progress);
                    applyLanguage();
                }
                listener.onReady(ready);
            }
        };
        try {
            tts = enginePackage == null ? new TextToSpeech(context, cb)
                    : new TextToSpeech(context, cb, enginePackage);
        } catch (RuntimeException e) {
            ready = false;
            listener.onReady(false);
        }
    }

    public boolean isReady() {
        return ready && tts != null;
    }

    public boolean isSpeaking() {
        return speaking;
    }

    /** Paquetes de motores de voz instalados. */
    public List<TextToSpeech.EngineInfo> engines() {
        return tts == null ? new ArrayList<TextToSpeech.EngineInfo>() : tts.getEngines();
    }

    /** Motor en uso (paquete); vacio si es el predeterminado y aun no se conoce. */
    public String currentEngine() {
        if (tts != null) {
            try {
                String d = tts.getDefaultEngine();
                return enginePackage != null ? enginePackage : (d == null ? "" : d);
            } catch (RuntimeException ignored) {
                // motor cerrado
            }
        }
        return enginePackage == null ? "" : enginePackage;
    }

    private static Locale localeOf(String tag) {
        String[] p = tag.replace('_', '-').split("-");
        return p.length >= 2 ? new Locale(p[0], p[1]) : new Locale(p[0]);
    }

    /** @return true si el motor puede hablar ese idioma (es, en-US, pt-BR...). */
    public boolean isLanguageAvailable(String tag) {
        if (!isReady()) {
            return false;
        }
        try {
            return tts.isLanguageAvailable(localeOf(tag)) >= TextToSpeech.LANG_AVAILABLE;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Idiomas y variantes regionales que el motor actual puede narrar. */
    public List<String> availableLanguages() {
        List<String> out = new ArrayList<String>();
        for (String c : CANDIDATE_LANGUAGES) {
            if (isLanguageAvailable(c)) {
                out.add(c);
            }
        }
        return out;
    }

    public void setLanguage(String tag) {
        language = tag == null || tag.length() == 0 ? "es" : tag;
        if (isReady()) {
            applyLanguage();
        }
    }

    public String getLanguage() {
        return language;
    }

    /**
     * Voces del motor para el idioma, ordenadas con las naturales e instaladas primero. Solo existen en
     * Android 5+ (lista vacia antes). Las que exigen internet se omiten para mantener el uso sin conexion.
     */
    public List<VoiceOption> voiceOptions() {
        List<VoiceOption> out = new ArrayList<VoiceOption>();
        if (isReady() && Build.VERSION.SDK_INT >= 21) {
            try {
                String lang = localeOf(language).getLanguage();
                for (android.speech.tts.Voice v : tts.getVoices()) {
                    if (!v.getLocale().getLanguage().equals(lang) || v.isNetworkConnectionRequired()) {
                        continue;
                    }
                    boolean missing = v.getFeatures() != null
                            && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED);
                    out.add(new VoiceOption(v.getName(), v.getLocale().toString(), v.getQuality(), false, missing));
                }
            } catch (RuntimeException ignored) {
                // algunos motores fallan al listar voces
            }
            VoiceOption.sort(out);
        }
        return out;
    }

    public void setVoice(String name) {
        voiceName = name == null ? "" : name;
        if (isReady()) {
            applyVoice();
        }
    }

    private void applyVoice() {
        if (Build.VERSION.SDK_INT < 21 || voiceName.length() == 0) {
            return;
        }
        try {
            for (android.speech.tts.Voice v : tts.getVoices()) {
                if (v.getName().equals(voiceName)) {
                    tts.setVoice(v);
                    return;
                }
            }
        } catch (RuntimeException ignored) {
            // se mantiene la voz actual
        }
    }

    private void applyLanguage() {
        try {
            tts.setLanguage(localeOf(language));
        } catch (RuntimeException ignored) {
            // idioma no soportado
        }
        applyVoice();
    }

    public void setRatePercent(int percent) {
        ratePercent = percent;
        if (speaking) {
            speakCurrent(lastWordStart);
        }
    }

    public void setPitchPercent(int percent) {
        pitchPercent = percent;
    }

    /** Intensidad de las pausas literarias: 0 = sin pausas extra, 100 = normal, 200 = el doble. */
    public void setPauseIntensity(int percent) {
        pauseIntensity = Math.max(0, Math.min(200, percent));
    }

    /** Pronuncia una frase de prueba con la voz, velocidad y tono actuales. */
    public boolean speakSample(String sample) {
        if (!isReady()) {
            return false;
        }
        stopInternal();
        listener.onStateChanged(false);
        try {
            applyProsody(Prosody.NORMAL);
            HashMap<String, String> params = new HashMap<String, String>();
            params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "sr-sample");
            return tts.speak(sample, TextToSpeech.QUEUE_FLUSH, params) == TextToSpeech.SUCCESS;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Carga el texto a narrar y deja el cursor en la oracion que contiene startOffset. */
    public void setText(CharSequence t, int startOffset) {
        stopInternal();
        text = t;
        sentences = SentenceSplitter.split(t);
        index = SentenceSplitter.indexAt(sentences, startOffset);
        resumeOffset = sentences.isEmpty() ? -1 : startOffset;
        lastWordStart = resumeOffset;
    }

    public int currentStart() {
        return sentences.isEmpty() ? 0 : sentences.get(index)[0];
    }

    public void play() {
        if (!isReady() || sentences.isEmpty()) {
            listener.onFinished();
            return;
        }
        speaking = true;
        listener.onStateChanged(true);
        speakCurrent(resumeOffset);
    }

    /** Pausa recordando la palabra actual para continuar desde ahi. */
    public void pause() {
        int w = lastWordStart;
        boolean was = speaking;
        stopInternal();
        if (was && w >= 0 && !sentences.isEmpty()) {
            int[] s = sentences.get(index);
            resumeOffset = w >= s[0] && w < s[1] ? w : -1;
        }
        listener.onStateChanged(false);
    }

    /** Detiene y vuelve al inicio del texto cargado. */
    public void stop() {
        pause();
        index = 0;
        resumeOffset = -1;
        lastWordStart = -1;
    }

    public void next() {
        step(1);
    }

    public void previous() {
        step(-1);
    }

    private void step(int d) {
        if (sentences.isEmpty()) {
            return;
        }
        index = Math.max(0, Math.min(sentences.size() - 1, index + d));
        resumeOffset = -1;
        lastWordStart = -1;
        if (speaking) {
            speakCurrent(-1);
        } else {
            int[] s = sentences.get(index);
            listener.onSentence(s[0], s[1]);
        }
    }

    private void applyProsody(int kind) {
        float rate = Math.max(30, ratePercent + Prosody.rateDelta(kind)) / 100f;
        float pitch = Math.max(30, pitchPercent + pitchPercent * Prosody.pitchDelta(kind) / 100) / 100f;
        tts.setSpeechRate(rate);
        tts.setPitch(pitch);
    }

    private int scaledPause(int baseMs) {
        int r = Math.max(60, Math.min(160, ratePercent));
        return (int) ((long) baseMs * pauseIntensity / 100 * 100 / r);
    }

    private void speakCurrent(int from) {
        if (!isReady() || index >= sentences.size()) {
            return;
        }
        int[] s = sentences.get(index);
        int nextStart = index + 1 < sentences.size() ? sentences.get(index + 1)[0] : text.length();
        List<Prosody.Unit> all = Prosody.plan(text, s[0], s[1], nextStart);
        units = new ArrayList<Prosody.Unit>();
        for (Prosody.Unit u : all) {
            if (from < 0 || u.end > from) {
                units.add(u);
            }
        }
        if (units.isEmpty()) {
            units = all;
            from = -1;
        }
        unitBase = new int[units.size()];
        final int myToken = ++token;
        timer.removeCallbacksAndMessages(null);
        lastWordStart = -1;
        listener.onSentence(s[0], s[1]);
        try {
            for (int k = 0; k < units.size(); k++) {
                Prosody.Unit u = units.get(k);
                int base = Prosody.spokenStart(text, u.start, u.end);
                if (k == 0 && from > base && from < u.end) {
                    base = wordStartBefore(from, base);
                }
                unitBase[k] = base;
                boolean lastUnit = k == units.size() - 1;
                int pause = scaledPause(u.pauseMs);
                boolean silence = pause > 0;
                applyProsody(u.kind);
                HashMap<String, String> params = new HashMap<String, String>();
                params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID,
                        "sr-" + myToken + "-" + (lastUnit && !silence ? "end" : String.valueOf(k)));
                int r = tts.speak(text.subSequence(base, u.end).toString(),
                        k == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, params);
                if (r != TextToSpeech.SUCCESS) {
                    speaking = false;
                    listener.onStateChanged(false);
                    return;
                }
                if (silence) {
                    HashMap<String, String> sp = new HashMap<String, String>();
                    sp.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID,
                            "sr-" + myToken + "-" + (lastUnit ? "end" : k + "p"));
                    tts.playSilence(pause, TextToSpeech.QUEUE_ADD, sp);
                }
            }
        } catch (RuntimeException e) {
            speaking = false;
            listener.onStateChanged(false);
        }
        resumeOffset = -1;
    }

    private int wordStartBefore(int pos, int min) {
        int p = pos;
        while (p > min && !Character.isWhitespace(text.charAt(p - 1))) {
            p--;
        }
        return p;
    }

    private static int tokenOf(String id) {
        if (id == null || !id.startsWith("sr-")) {
            return -1;
        }
        int dash = id.indexOf('-', 3);
        try {
            return Integer.parseInt(dash < 0 ? id.substring(3) : id.substring(3, dash));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int unitOf(String id) {
        int dash = id.lastIndexOf('-');
        String k = id.substring(dash + 1);
        if (k.endsWith("p") || "end".equals(k)) {
            return k.endsWith("p") ? -1 : Integer.MAX_VALUE;
        }
        try {
            return Integer.parseInt(k);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void emitWord(int start, int end) {
        lastWordStart = start;
        listener.onWord(start, end);
    }

    /** Sin seguimiento nativo: reparte el tiempo estimado del fragmento entre sus palabras. */
    private void startFallback(int k) {
        timer.removeCallbacksAndMessages(null);
        if (k < 0 || k >= units.size()) {
            return;
        }
        Prosody.Unit u = units.get(k);
        final List<int[]> words = SpeechTiming.words(text, unitBase[k], u.end);
        long[] at = SpeechTiming.startTimes(text, words, ratePercent + Prosody.rateDelta(u.kind));
        final int myToken = token;
        for (int i = 0; i < words.size(); i++) {
            final int[] w = words.get(i);
            timer.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (speaking && myToken == token) {
                        emitWord(w[0], w[1]);
                    }
                }
            }, at[i]);
        }
    }

    private final UtteranceProgressListener progress = new UtteranceProgressListener() {
        @Override
        public void onStart(final String utteranceId) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (!speaking || tokenOf(utteranceId) != token) {
                        return;
                    }
                    int k = unitOf(utteranceId);
                    if (k == Integer.MAX_VALUE) {
                        k = units.size() - 1;
                    }
                    if (!rangeSeen) {
                        startFallback(k);
                    }
                }
            });
        }

        public void onRangeStart(final String utteranceId, final int start, final int end, int frame) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (!speaking || tokenOf(utteranceId) != token) {
                        return;
                    }
                    int k = unitOf(utteranceId);
                    if (k == Integer.MAX_VALUE) {
                        k = units.size() - 1;
                    }
                    if (k < 0 || k >= units.size()) {
                        return;
                    }
                    if (!rangeSeen) {
                        rangeSeen = true;
                        timer.removeCallbacksAndMessages(null);
                    }
                    int a = unitBase[k] + start;
                    emitWord(a, Math.min(units.get(k).end, unitBase[k] + end));
                }
            });
        }

        @Override
        public void onDone(final String utteranceId) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (!speaking || tokenOf(utteranceId) != token || !utteranceId.endsWith("-end")) {
                        return; // enunciado viejo o fragmento intermedio
                    }
                    timer.removeCallbacksAndMessages(null);
                    if (index + 1 < sentences.size()) {
                        index++;
                        speakCurrent(-1);
                    } else {
                        speaking = false;
                        index = 0;
                        lastWordStart = -1;
                        listener.onStateChanged(false);
                        listener.onFinished();
                    }
                }
            });
        }

        @Override
        public void onError(final String utteranceId) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (tokenOf(utteranceId) != token) {
                        return;
                    }
                    speaking = false;
                    timer.removeCallbacksAndMessages(null);
                    listener.onStateChanged(false);
                }
            });
        }
    };

    private void stopInternal() {
        speaking = false;
        token++;
        timer.removeCallbacksAndMessages(null);
        if (tts != null) {
            try {
                tts.stop();
            } catch (RuntimeException ignored) {
                // motor ya cerrado
            }
        }
    }

    private void shutdownEngine() {
        stopInternal();
        if (tts != null) {
            tts.shutdown();
            tts = null;
        }
        ready = false;
        rangeSeen = false;
    }

    public void shutdown() {
        shutdownEngine();
    }
}
