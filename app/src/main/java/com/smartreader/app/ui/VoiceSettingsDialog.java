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

        // voz: lista con muestra antes de elegir
        box.addView(label(dc, activity.getString(R.string.speech_voice)));
        final Button voiceBtn = new Button(dc);
        voiceBtn.setText(voiceTitle(activity, settings));
        voiceBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickVoice(activity, speech, settings, voiceBtn);
            }
        });
        box.addView(voiceBtn);
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                voiceBtn.setText(voiceTitle(activity, settings));
            }
        };

        Button narrator = new Button(dc);
        narrator.setText(R.string.voice_narrator);
        narrator.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyNarrator(activity, speech, settings, bookTag, onChanged);
            }
        });
        box.addView(narrator);
        TextView narratorHint = new TextView(dc);
        narratorHint.setText(R.string.voice_narrator_hint);
        narratorHint.setTextSize(12);
        box.addView(narratorHint);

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

    private static String voiceTitle(Context c, AppSettings s) {
        return s.getSpeechVoice().length() == 0 ? c.getString(R.string.speech_voice_default) : s.getSpeechVoice();
    }

    private static int wantedGender(AppSettings s) {
        return "female".equals(s.getSpeechGender()) ? VoiceOption.GENDER_FEMALE
                : "male".equals(s.getSpeechGender()) ? VoiceOption.GENDER_MALE : VoiceOption.GENDER_UNKNOWN;
    }

    private static List<VoiceOption> filtered(SpeechController speech, AppSettings s) {
        List<VoiceOption> out = new ArrayList<VoiceOption>();
        int wanted = wantedGender(s);
        for (VoiceOption v : speech.voiceOptions()) {
            if (wanted == VoiceOption.GENDER_UNKNOWN || v.matchesGender(wanted)) {
                out.add(v);
            }
        }
        return out;
    }

    /** Cada toque en la lista reproduce una muestra de esa voz; solo «Usar» la guarda. */
    private static void pickVoice(final Activity activity, final SpeechController speech, final AppSettings settings,
                                  final Button button) {
        final List<VoiceOption> list = filtered(speech, settings);
        if (list.isEmpty()) {
            android.widget.Toast.makeText(activity, R.string.voice_none, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[list.size() + 1];
        names[0] = activity.getString(R.string.speech_voice_default);
        int checked = 0;
        for (int i = 0; i < list.size(); i++) {
            VoiceOption v = list.get(i);
            names[i + 1] = v.name + " [" + v.locale + "]" + (v.isNatural() ? " ★" : " (" +
                    activity.getString(R.string.voice_standard) + ")") + (v.downloadable ? " ⬇" : "");
            if (v.name.equals(settings.getSpeechVoice())) {
                checked = i + 1;
            }
        }
        final int[] sel = {checked};
        final String previous = settings.getSpeechVoice();
        final String tag = settings.getSpeechLanguage();
        AlertDialog d = new AlertDialog.Builder(activity).setTitle(R.string.voice_pick_title)
                .setSingleChoiceItems(names, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        sel[0] = which;
                        if (which > 0 && list.get(which - 1).downloadable) {
                            android.widget.Toast.makeText(activity, R.string.voice_download_hint,
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                        speech.setVoice(which == 0 ? "" : list.get(which - 1).name);
                        String t = tag.length() == 0 ? speech.getLanguage() : tag;
                        speech.speakSample(sampleFor(activity, t));
                    }
                })
                .setPositiveButton(R.string.voice_use, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        VoiceOption o = sel[0] == 0 ? null : list.get(sel[0] - 1);
                        settings.setSpeechVoice(o == null ? "" : o.name);
                        speech.setVoice(o == null ? "" : o.name);
                        if (o != null && o.downloadable) {
                            installData(activity);
                        }
                        button.setText(voiceTitle(activity, settings));
                    }
                })
                .setNegativeButton(R.string.cancel, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        speech.setVoice(previous);
                    }
                }).create();
        d.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface dlg) {
                speech.setVoice(previous);
            }
        });
        d.show();
    }

    private static void installData(Activity a) {
        try {
            a.startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));
        } catch (RuntimeException e) {
            try {
                a.startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
            } catch (RuntimeException ignored) {
                android.widget.Toast.makeText(a, R.string.speech_failed, android.widget.Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** Motores con voces neuronales conocidas; los demas (eSpeak, Pico...) suenan roboticos. */
    private static boolean knownNatural(String pkg) {
        return pkg.startsWith("com.google.android.tts") || pkg.startsWith("com.samsung.SMT")
                || pkg.startsWith("com.acapelagroup") || pkg.startsWith("com.cereproc")
                || pkg.startsWith("com.ivona") || pkg.startsWith("com.nuance") || pkg.startsWith("com.rhvoice");
    }

    /**
     * Perfil «Narrador literario»: voz mas grave y pausada, pausas largas y, si el motor lo permite, la
     * mejor voz natural del genero elegido. Si solo hay voces roboticas lo dice y ayuda a buscar un motor natural.
     */
    private static void applyNarrator(final Activity activity, final SpeechController speech,
                                      final AppSettings settings, final String bookTag, final Runnable onChanged) {
        settings.setSpeechRate(90);
        settings.setSpeechPitch(88);
        settings.setSpeechPause(135);
        VoiceOption best = null;
        for (VoiceOption v : filtered(speech, settings)) {
            if (v.isNatural() && (best == null || v.score() > best.score())) {
                best = v;
            }
        }
        if (best != null) {
            settings.setSpeechVoice(best.name);
            apply(speech, settings);
            android.widget.Toast.makeText(activity, activity.getString(R.string.voice_narrator_ok, best.name),
                    android.widget.Toast.LENGTH_LONG).show();
            if (onChanged != null) {
                onChanged.run();
            }
            return;
        }
        apply(speech, settings);
        String installedNatural = null;
        String label = "";
        for (TextToSpeech.EngineInfo e : speech.engines()) {
            if (knownNatural(e.name) && !e.name.equals(speech.currentEngine())) {
                installedNatural = e.name;
                label = e.label;
            }
        }
        AlertDialog.Builder b = new AlertDialog.Builder(activity).setTitle(R.string.voice_narrator)
                .setMessage(R.string.voice_no_natural).setNegativeButton(R.string.close, null);
        if (installedNatural != null) {
            final String pkg = installedNatural;
            b.setPositiveButton(activity.getString(R.string.voice_use_engine, label),
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            settings.setSpeechEngine(pkg);
                            settings.setSpeechVoice("");
                            speech.init(pkg);
                        }
                    });
        } else {
            b.setPositiveButton(R.string.voice_find_engine, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    try {
                        activity.startActivity(new Intent(Intent.ACTION_VIEW,
                                android.net.Uri.parse("market://details?id=com.google.android.tts")));
                    } catch (RuntimeException e) {
                        installData(activity);
                    }
                }
            });
        }
        b.show();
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
