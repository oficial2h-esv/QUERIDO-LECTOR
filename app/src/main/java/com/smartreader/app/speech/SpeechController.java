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
 * Lectura en voz alta (Read Me) con el TextToSpeech del dispositivo. Una oracion por enunciado:
 * el resaltado es por oracion porque no todos los motores informan el avance por palabra.
 * No usa servicios en segundo plano: al salir de la pantalla se detiene.
 */
public final class SpeechController {

    public interface Listener {
        /** El motor esta listo (o fallo; ver {@link #isReady()}). */
        void onReady(boolean ok);

        /** Va a narrarse el fragmento [start, end) del texto. */
        void onSentence(int start, int end);

        /** Termino el texto cargado. */
        void onFinished();

        void onStateChanged(boolean speaking);
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private TextToSpeech tts;
    private boolean ready;
    private String enginePackage;
    private String language = "es";
    private int ratePercent = 100;

    private CharSequence text = "";
    private List<int[]> sentences = new ArrayList<int[]>();
    private int index;
    private boolean speaking;
    private int token;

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
                ready = status == TextToSpeech.SUCCESS;
                if (ready) {
                    tts.setOnUtteranceProgressListener(progress);
                    tts.setSpeechRate(ratePercent / 100f);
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

    /** @return true si el motor puede hablar ese idioma (es, en, pt). */
    public boolean isLanguageAvailable(String lang) {
        if (!isReady()) {
            return false;
        }
        int r = tts.isLanguageAvailable(new Locale(lang));
        return r >= TextToSpeech.LANG_AVAILABLE;
    }

    public void setLanguage(String lang) {
        language = lang == null || lang.length() == 0 ? "es" : lang;
        if (isReady()) {
            applyLanguage();
        }
    }

    public String getLanguage() {
        return language;
    }

    /** Nombres de voces disponibles; solo existen en Android 5+ (vacio en versiones anteriores). */
    public List<String> voiceNames() {
        List<String> names = new ArrayList<String>();
        if (isReady() && Build.VERSION.SDK_INT >= 21) {
            try {
                for (android.speech.tts.Voice v : tts.getVoices()) {
                    if (v.getLocale().getLanguage().equals(language) && !v.isNetworkConnectionRequired()) {
                        names.add(v.getName());
                    }
                }
            } catch (RuntimeException ignored) {
                // algunos motores fallan al listar voces
            }
        }
        return names;
    }

    public void setVoice(String name) {
        if (isReady() && Build.VERSION.SDK_INT >= 21 && name != null && name.length() > 0) {
            try {
                for (android.speech.tts.Voice v : tts.getVoices()) {
                    if (v.getName().equals(name)) {
                        tts.setVoice(v);
                        return;
                    }
                }
            } catch (RuntimeException ignored) {
                // se mantiene la voz actual
            }
        }
    }

    private void applyLanguage() {
        try {
            tts.setLanguage(new Locale(language));
        } catch (RuntimeException ignored) {
            // idioma no soportado
        }
    }

    public void setRatePercent(int percent) {
        ratePercent = percent;
        if (isReady()) {
            tts.setSpeechRate(percent / 100f);
        }
        if (speaking) {
            speakCurrent();
        }
    }

    /** Carga el texto a narrar y deja el cursor en la oracion que contiene startOffset. */
    public void setText(CharSequence t, int startOffset) {
        stopInternal();
        text = t;
        sentences = SentenceSplitter.split(t);
        index = SentenceSplitter.indexAt(sentences, startOffset);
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
        speakCurrent();
    }

    /** Pausa recordando la oracion actual. */
    public void pause() {
        stopInternal();
        listener.onStateChanged(false);
    }

    /** Detiene y vuelve al inicio del texto cargado. */
    public void stop() {
        pause();
        index = 0;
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
        int ni = Math.max(0, Math.min(sentences.size() - 1, index + d));
        index = ni;
        if (speaking) {
            speakCurrent();
        } else {
            int[] s = sentences.get(index);
            listener.onSentence(s[0], s[1]);
        }
    }

    private void speakCurrent() {
        if (!isReady() || index >= sentences.size()) {
            return;
        }
        final int[] s = sentences.get(index);
        final int myToken = ++token;
        listener.onSentence(s[0], s[1]);
        HashMap<String, String> params = new HashMap<String, String>();
        params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "sr-" + myToken);
        int r = tts.speak(text.subSequence(s[0], s[1]).toString(), TextToSpeech.QUEUE_FLUSH, params);
        if (r != TextToSpeech.SUCCESS) {
            speaking = false;
            listener.onStateChanged(false);
        }
    }

    private final UtteranceProgressListener progress = new UtteranceProgressListener() {
        @Override
        public void onStart(String utteranceId) {
        }

        @Override
        public void onDone(final String utteranceId) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (!speaking || !("sr-" + token).equals(utteranceId)) {
                        return; // enunciado viejo (se avanzo o pauso a mano)
                    }
                    if (index + 1 < sentences.size()) {
                        index++;
                        speakCurrent();
                    } else {
                        speaking = false;
                        index = 0;
                        listener.onStateChanged(false);
                        listener.onFinished();
                    }
                }
            });
        }

        @Override
        public void onError(String utteranceId) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    speaking = false;
                    listener.onStateChanged(false);
                }
            });
        }
    };

    private void stopInternal() {
        speaking = false;
        token++;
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
    }

    public void shutdown() {
        shutdownEngine();
    }
}
