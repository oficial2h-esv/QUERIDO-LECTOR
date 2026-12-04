package com.smartreader.app.scanner;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Gestion de los archivos de idioma de Tesseract (tessdata). Se instalan en el almacenamiento privado de la app. */
public final class OcrLanguages {
    /** Codigos Tesseract de los idiomas iniciales: espanol, ingles y portugues. */
    public static final String[] CODES = {"spa", "eng", "por"};
    private static final long MIN_VALID_BYTES = 1024 * 1024;
    /** tess-two usa Tesseract 3.05: necesita los modelos 3.04.00 (los "fast" de la serie 4 no funcionan). */
    private static final String URL_BASE = "https://raw.githubusercontent.com/tesseract-ocr/tessdata/3.04.00/";

    private OcrLanguages() {
    }

    public static File dataParent(Context context) {
        return new File(context.getFilesDir(), "ocr");
    }

    private static File tessdata(Context context) {
        return new File(dataParent(context), "tessdata");
    }

    public static File fileFor(Context context, String lang) {
        return new File(tessdata(context), lang + ".traineddata");
    }

    public static boolean isInstalled(Context context, String lang) {
        File f = fileFor(context, lang);
        return f.isFile() && f.length() > MIN_VALID_BYTES;
    }

    /** Idioma Tesseract para un codigo de la app/libro (es, en, pt); null si no es uno de los iniciales. */
    public static String codeFor(String appLanguage) {
        if (appLanguage == null) {
            return null;
        }
        String l = appLanguage.toLowerCase(java.util.Locale.ROOT);
        if (l.startsWith("es") || l.startsWith("spa")) {
            return "spa";
        }
        if (l.startsWith("en") || l.startsWith("eng")) {
            return "eng";
        }
        if (l.startsWith("pt") || l.startsWith("por")) {
            return "por";
        }
        return null;
    }

    /** Los idiomas se incluyen en el APK (assets/tessdata) para funcionar sin internet. */
    public static boolean isBundled(Context context, String lang) {
        try {
            context.getAssets().open("tessdata/" + lang + ".traineddata").close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Deja el idioma listo: ya instalado o copiado desde el APK (una sola vez). */
    public static boolean ensureInstalled(Context context, String lang) {
        if (isInstalled(context, lang)) {
            return true;
        }
        if (!isBundled(context, lang)) {
            return false;
        }
        try {
            copy(context.getAssets().open("tessdata/" + lang + ".traineddata"), fileFor(context, lang), null);
        } catch (IOException e) {
            return false;
        }
        return isInstalled(context, lang);
    }

    /** Idiomas utilizables: instalados o incluidos en el APK. */
    public static List<String> available(Context context) {
        List<String> out = new ArrayList<String>();
        for (String c : CODES) {
            if (isInstalled(context, c) || isBundled(context, c)) {
                out.add(c);
            }
        }
        return out;
    }

    public static List<String> installed(Context context) {
        List<String> out = new ArrayList<String>();
        for (String c : CODES) {
            if (isInstalled(context, c)) {
                out.add(c);
            }
        }
        return out;
    }

    /** Copia un .traineddata local al almacenamiento de la app. */
    public static void importFile(Context context, File source) throws IOException {
        String name = source.getName();
        String lang = name.substring(0, name.length() - ".traineddata".length());
        if (!lang.matches("[a-z_]{2,12}") || source.length() < MIN_VALID_BYTES) {
            throw new IOException("invalid traineddata");
        }
        copy(new FileInputStream(source), fileFor(context, lang), null);
    }

    public interface Progress {
        /** @return false para cancelar. */
        boolean onProgress(long done, long total);
    }

    /** Descarga un idioma por HTTPS (con validacion TLS normal). Solo llamar tras autorizacion del usuario. */
    public static void download(Context context, String lang, Progress progress) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(URL_BASE + lang + ".traineddata").openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        try {
            if (c.getResponseCode() != 200) {
                throw new IOException("HTTP " + c.getResponseCode());
            }
            copy(c.getInputStream(), fileFor(context, lang), progress == null ? null : new Counter(progress,
                    c.getContentLength()));
        } finally {
            c.disconnect();
        }
    }

    private static final class Counter {
        final Progress progress;
        final long total;

        Counter(Progress progress, long total) {
            this.progress = progress;
            this.total = total;
        }
    }

    private static void copy(InputStream in, File target, Counter counter) throws IOException {
        File dir = target.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) {
            in.close();
            throw new IOException("cannot create " + dir);
        }
        File tmp = new File(dir, target.getName() + ".part");
        OutputStream out = new FileOutputStream(tmp);
        boolean ok = false;
        try {
            byte[] buf = new byte[32 * 1024];
            long done = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (counter != null && !counter.progress.onProgress(done, counter.total)) {
                    throw new IOException("cancelled");
                }
            }
            ok = true;
        } finally {
            in.close();
            out.close();
            if (!ok) {
                tmp.delete();
            }
        }
        if (target.exists() && !target.delete()) {
            tmp.delete();
            throw new IOException("cannot replace " + target);
        }
        if (!tmp.renameTo(target)) {
            throw new IOException("cannot rename");
        }
    }
}
