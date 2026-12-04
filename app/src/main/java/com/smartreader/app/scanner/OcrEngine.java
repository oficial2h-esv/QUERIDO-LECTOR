package com.smartreader.app.scanner;

import android.content.Context;
import android.graphics.Bitmap;

import com.googlecode.tesseract.android.ResultIterator;
import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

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

    /**
     * Reconoce el texto conservando la estructura (parrafos, sangrias, titulos) segun la posicion de
     * cada linea detectada. Si el motor no entrega lineas, usa el texto plano.
     */
    public LiteraryLayout.Result recognizeLayout(Bitmap bitmap) {
        if (!ready) {
            return new LiteraryLayout.Result("", "");
        }
        api.setImage(bitmap);
        String plain = api.getUTF8Text();
        List<LiteraryLayout.Line> lines = new ArrayList<LiteraryLayout.Line>();
        ResultIterator it = api.getResultIterator();
        if (it != null) {
            try {
                it.begin();
                do {
                    String t = it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE);
                    int[] b = it.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE);
                    if (t != null && b != null && b.length >= 4) {
                        lines.add(new LiteraryLayout.Line(t, b[0], b[2], b[3], 0f, null));
                    }
                } while (it.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE));
            } finally {
                it.delete();
            }
        }
        api.clear();
        if (lines.isEmpty()) {
            return new LiteraryLayout.Result(plain == null ? "" : PdfTextExtractor.normalize(plain), "");
        }
        return LiteraryLayout.build(lines);
    }

    public void stop() {
        api.stop();
    }

    @Override
    public void close() {
        api.end();
    }
}
