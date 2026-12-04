package com.smartreader.app.scanner;

import android.content.Context;
import android.graphics.Bitmap;

import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;

/** OCR local con Tesseract (tess-two, compatible con API 16+). Requiere el archivo de idioma instalado. */
public final class OcrEngine implements java.io.Closeable {
    private final TessBaseAPI api = new TessBaseAPI();
    private boolean ready;

    /** @return false si el idioma no esta instalado o no se pudo iniciar. */
    public boolean init(Context context, String lang) {
        if (!OcrLanguages.ensureInstalled(context, lang)) {
            return false;
        }
        File dataParent = OcrLanguages.dataParent(context);
        ready = api.init(dataParent.getAbsolutePath(), lang);
        return ready;
    }

    /** Reconoce el texto de una imagen. Cadena vacia si no se detecta nada. */
    public String recognize(Bitmap bitmap) {
        if (!ready) {
            return "";
        }
        api.setImage(bitmap);
        String t = api.getUTF8Text();
        api.clear();
        return t == null ? "" : PdfTextExtractor.normalize(t);
    }

    public void stop() {
        api.stop();
    }

    @Override
    public void close() {
        api.end();
    }
}
