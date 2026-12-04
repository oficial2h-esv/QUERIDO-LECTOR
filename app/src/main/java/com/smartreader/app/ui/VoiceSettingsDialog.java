package com.smartreader.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.settings.AppSettings;
import com.smartreader.app.speech.SpeechController;
import com.smartreader.app.speech.VoiceOption;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Selector de motor, idioma, genero y voz, con velocidad, tono, intensidad de pausas y prueba.
 * Todo se guarda en AppSettings y se aplica de inmediato al controlador.
 */
final class VoiceSettingsDialog {

    private VoiceSettingsDialog() {
    }

    /** Aplica al controlador las preferencias guardadas. */
    static void apply(SpeechController speech, AppSettings s) {
        speech.setRatePercent(s.getSpeechRate());
        speech.setPitchPercent(s.getSpeechPitch());
        speech.setPauseIntensity(s.getSpeechPause());
        speech.setVoice(s.getSpeechVoice());
    }

    private static String sampleFor(Context c, String tag) {
        String l = tag.length() >= 2 ? tag.substring(0, 2).toLowerCase(Locale.ENGLISH) : "es";
        return c.getString("en".equals(l) ? R.string.voice_sample_en
                : "pt".equals(l) ? R.string.voice_sample_pt : R.string.voice_sample_es);
    }

    /** @param bookTag idioma por defecto cuando no se eligio uno ("es", "en"...). */
    static void show(final Activity activity, final SpeechController speech, final AppSettings settings,
                     final String bookTag, final Runnable onChanged) {
        AlertDialog.Builder b = new AlertDialog.Builder(activity);
        final Context dc = b.getContext();
        final float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * d), (int) (12 * d), (int) (20 * d), (int) (4 * d));

        // motor
        final List<TextToSpeech.EngineInfo> engines = speech.engines();
        if (engines.size() > 1) {
            box.addView(label(dc, activity.getString(R.string.speech_engine)));
            Spinner sp = new Spinner(dc);
            List<String> names = new ArrayList<String>();
            int sel = 0;
            String cur = settings.getSpeechEngine().length() > 0 ? settings.getSpeechEngine()
                    : speech.currentEngine();
            for (int i = 0; i < engines.size(); i++) {
                names.add(engines.get(i).label);
                if (engines.get(i).name.equals(cur)) {
                    sel = i;
                }
            }
            sp.setAdapter(new ArrayAdapter<String>(dc, android.R.layout.simple_spinner_dropdown_item, names));
            sp.setSelection(sel);
            final int[] first = {sel};
            sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    if (pos == first[0]) {
                        return;
                    }
                    first[0] = pos;
                    settings.setSpeechEngine(engines.get(pos).name);
                    settings.setSpeechVoice("");
                    speech.init(engines.get(pos).name);
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> p) {
                }
            });
            box.addView(sp);
        }

        // idioma
        box.addView(label(dc, activity.getString(R.string.speech_language)));
        final List<String> tags = new ArrayList<String>();
        final List<String> langNames = new ArrayList<String>();
        tags.add("");
        langNames.add(activity.getString(R.string.speech_lang_auto));
        for (String t : speech.availableLanguages()) {
            tags.add(t);
            Locale loc = new Locale(t.split("-")[0], t.contains("-") ? t.split("-")[1] : "");
            langNames.add(loc.getDisplayName(loc) + " (" + t + ")");
        }
        Spinner langSp = new Spinner(dc);
        langSp.setAdapter(new ArrayAdapter<String>(dc, android.R.layout.simple_spinner_dropdown_item, langNames));
        int ls = tags.indexOf(settings.getSpeechLanguage());
        langSp.setSelection(Math.max(ls, 0));
        box.addView(langSp);

        // genero
        box.addView(label(dc, activity.getString(R.string.voice_gender)));
        final String[] genders = {"", "female", "male"};
        Spinner genderSp = new Spinner(dc);
        genderSp.setAdapter(new ArrayAdapter<String>(dc, android.R.layout.simple_spinner_dropdown_item,
                new String[]{activity.getString(R.string.voice_gender_any),
                        activity.getString(R.string.voice_gender_female),
                        activity.getString(R.string.voice_gender_male)}));
        for (int i = 0; i < genders.length; i++) {
            if (genders[i].equals(settings.getSpeechGender())) {
                genderSp.setSelection(i);
            }
        }
        box.addView(genderSp);

        // voz
        box.addView(label(dc, activity.getString(R.string.speech_voice)));
        final Spinner voiceSp = new Spinner(dc);
        box.addView(voiceSp);
        final List<VoiceOption> shown = new ArrayList<VoiceOption>();
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                shown.clear();
                List<String> names = new ArrayList<String>();
                names.add(activity.getString(R.string.speech_voice_default));
                int wanted = "female".equals(settings.getSpeechGender()) ? VoiceOption.GENDER_FEMALE
                        : "male".equals(settings.getSpeechGender()) ? VoiceOption.GENDER_MALE
                        : VoiceOption.GENDER_UNKNOWN;
                int sel = 0;
                for (VoiceOption v : speech.voiceOptions()) {
                    if (wanted != VoiceOption.GENDER_UNKNOWN && !v.matchesGender(wanted)) {
                        continue;
                    }
                    shown.add(v);
                    String tag = v.isNatural() ? " ★" : "";
                    tag += v.downloadable ? " ⬇" : "";
                    names.add(v.name + " [" + v.locale + "]" + tag);
                    if (v.name.equals(settings.getSpeechVoice())) {
                        sel = shown.size();
                    }
                }
                voiceSp.setAdapter(new ArrayAdapter<String>(dc,
                        android.R.layout.simple_spinner_dropdown_item, names));
                voiceSp.setSelection(sel);
            }
        };
        refresh.run();
        final boolean[] ready = {false};
        voiceSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (!ready[0]) {
                    ready[0] = true;
                    return;
                }
                if (pos == 0) {
                    settings.setSpeechVoice("");
                    speech.setVoice("");
                } else if (pos - 1 < shown.size()) {
                    VoiceOption o = shown.get(pos - 1);
                    if (o.downloadable) {
                        try {
                            activity.startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));
                        } catch (RuntimeException ignored) {
                            // sin instalador de voces
                        }
                    }
                    settings.setSpeechVoice(o.name);
                    speech.setVoice(o.name);
                }
                if (onChanged != null) {
                    onChanged.run();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> p) {
            }
        });
        final boolean[] langReady = {false};
        langSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (!langReady[0]) {
                    langReady[0] = true;
                    return;
                }
                settings.setSpeechLanguage(tags.get(pos));
                settings.setSpeechVoice("");
                ready[0] = false;
                speech.setLanguage(tags.get(pos).length() == 0 ? bookTag : tags.get(pos));
                refresh.run();
                if (onChanged != null) {
                    onChanged.run();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> p) {
            }
        });
        final boolean[] gReady = {false};
        genderSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (!gReady[0]) {
                    gReady[0] = true;
                    return;
                }
                settings.setSpeechGender(genders[pos]);
                ready[0] = false;
                refresh.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> p) {
            }
        });

        // velocidad, tono, pausas
        addSeek(dc, box, activity.getString(R.string.speech_rate_label), 40, 250, 5, settings.getSpeechRate(),
                new SeekSink() {
                    @Override
                    public void set(int v) {
                        settings.setSpeechRate(v);
                        speech.setRatePercent(v);
                    }
                });
        addSeek(dc, box, activity.getString(R.string.voice_pitch), 50, 200, 5, settings.getSpeechPitch(),
                new SeekSink() {
                    @Override
                    public void set(int v) {
                        settings.setSpeechPitch(v);
                        speech.setPitchPercent(v);
                    }
                });
        addSeek(dc, box, activity.getString(R.string.voice_pause), 0, 200, 10, settings.getSpeechPause(),
                new SeekSink() {
                    @Override
                    public void set(int v) {
                        settings.setSpeechPause(v);
                        speech.setPauseIntensity(v);
                    }
                });

        Button test = new Button(dc);
        test.setText(R.string.voice_test);
        test.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String tag = settings.getSpeechLanguage().length() == 0 ? bookTag : settings.getSpeechLanguage();
                speech.setLanguage(tag);
                apply(speech, settings);
                if (!speech.speakSample(sampleFor(dc, tag))) {
                    android.widget.Toast.makeText(dc, R.string.speech_failed, android.widget.Toast.LENGTH_SHORT)
                            .show();
                }
            }
        });
        box.addView(test);

        ScrollView scroll = new ScrollView(dc);
        scroll.addView(box);
        b.setTitle(R.string.voice_title).setView(scroll)
                .setPositiveButton(R.string.close, null)
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        if (onChanged != null) {
                            onChanged.run();
                        }
                    }
                }).show();
    }

    private interface SeekSink {
        void set(int value);
    }

    private static TextView label(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setPadding(0, (int) (8 * c.getResources().getDisplayMetrics().density), 0, 0);
        return t;
    }

    private static void addSeek(Context c, LinearLayout box, final String name, final int min, int max,
                                final int step, int value, final SeekSink sink) {
        final TextView l = new TextView(c);
        l.setText(name + ": " + value + "%");
        SeekBar sb = new SeekBar(c);
        sb.setMax((max - min) / step);
        sb.setProgress((value - min) / step);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                l.setText(name + ": " + (min + progress * step) + "%");
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                sink.set(min + s.getProgress() * step);
            }
        });
        box.addView(l);
        box.addView(sb);
    }
}
