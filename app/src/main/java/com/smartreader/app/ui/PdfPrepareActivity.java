package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.reader.ContentLoader;
import com.smartreader.app.reader.PdfBook;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.PageTextRepository;
import com.smartreader.app.repositories.ReadingRepository;
import com.smartreader.app.scanner.LiteraryLayout;
import com.smartreader.app.scanner.OcrEngine;
import com.smartreader.app.scanner.OcrLanguages;
import com.smartreader.app.scanner.PdfTextExtractor;
import com.smartreader.app.settings.AppSettings;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Prepara el texto de un PDF para busqueda, Focus, Read Me y traduccion: extraccion del texto incrustado y,
 * para paginas escaneadas, OCR local. Todo se guarda en SQLite y funciona sin conexion.
 */
public class PdfPrepareActivity extends BaseActivity {
    private static final int REQ_IMPORT = 1;
    private static final int[] APPROX_MB = {16, 22, 13}; // spa, eng, por

    private Book book;
    private PageTextRepository texts;
    private TextView status;
    private ProgressBar progress;
    private Button extract;
    private Button ocr;
    private Button langs;
    private Button read;
    private Button rescan;
    private Button cancel;
    private volatile boolean cancelled;
    private boolean busy;
    private boolean destroyed;
    private String importLang;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf_prepare);
        setupHeader(R.string.prep_title, true);
        String id = getIntent().getStringExtra(BookDetailActivity.EXTRA_BOOK_ID);
        book = id == null ? null : new BookRepository(this, LocalUser.ID).getById(id);
        if (book == null || !Book.FORMAT_PDF.equals(book.format)) {
            finish();
            return;
        }
        texts = new PageTextRepository(this);
        ((TextView) findViewById(R.id.prep_book)).setText(book.title);
        status = (TextView) findViewById(R.id.prep_status);
        progress = (ProgressBar) findViewById(R.id.prep_progress);
        extract = (Button) findViewById(R.id.prep_extract);
        ocr = (Button) findViewById(R.id.prep_ocr);
        langs = (Button) findViewById(R.id.prep_langs);
        read = (Button) findViewById(R.id.prep_read);
        findViewById(R.id.prep_compare).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(PdfPrepareActivity.this, PageCompareActivity.class)
                        .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id));
            }
        });
        rescan = (Button) findViewById(R.id.prep_rescan);
        rescan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(PdfPrepareActivity.this).setMessage(R.string.prep_rescan_confirm)
                        .setPositiveButton(R.string.prep_start, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                new RescanTask().execute();
                            }
                        }).setNegativeButton(R.string.cancel, null).show();
            }
        });
        cancel = (Button) findViewById(R.id.prep_cancel);

        extract.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new ExtractTask().execute();
            }
        });
        ocr.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOcr();
            }
        });
        langs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLanguages();
            }
        });
        read.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ContentLoader.forget();
                startActivity(new Intent(PdfPrepareActivity.this, ReaderActivity.class)
                        .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id)
                        .putExtra(ReaderActivity.EXTRA_TEXT_MODE, true));
                finish();
            }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelled = true;
            }
        });
        new CountTask().execute();
    }

    /** Si el PDF no tiene numero de paginas conocido (nunca se abrio), lo obtiene antes de continuar. */
    private final class CountTask extends AsyncTask<Void, Void, Integer> {
        @Override
        protected Integer doInBackground(Void... p) {
            if (book.pageCount > 0) {
                return book.pageCount;
            }
            PdfBook pdf = null;
            try {
                pdf = PdfBook.open(PdfPrepareActivity.this, new File(book.filePath));
                return pdf.pageCount();
            } catch (IOException e) {
                return 0;
            } finally {
                if (pdf != null) {
                    pdf.close();
                }
            }
        }

        @Override
        protected void onPostExecute(Integer n) {
            if (destroyed) {
                return;
            }
            if (n > 0 && book.pageCount != n) {
                book.pageCount = n;
                new BookRepository(PdfPrepareActivity.this, LocalUser.ID).update(book);
            }
            refresh();
        }
    }

    private void refresh() {
        int total = book.pageCount;
        int withText = texts.countWithText(book.id);
        int processed = texts.countProcessed(book.id);
        int needOcr = processed < total ? 0 : texts.pagesNeedingOcr(book.id, total).size();
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.prep_status, withText, total, Math.max(0, total - processed), needOcr));
        List<String> installed = OcrLanguages.available(this);
        sb.append('\n').append(getString(R.string.prep_ocr_installed,
                installed.isEmpty() ? getString(R.string.prep_none) : names(installed)));
        status.setText(sb.toString());
        extract.setEnabled(!busy && total > 0 && processed < total);
        ocr.setEnabled(!busy && total > 0 && processed >= total && needOcr > 0);
        langs.setEnabled(!busy);
        read.setEnabled(!busy && withText > 0);
        rescan.setEnabled(!busy && processed > 0);
        cancel.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private String names(List<String> codes) {
        StringBuilder sb = new StringBuilder();
        for (String c : codes) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(displayName(c));
        }
        return sb.toString();
    }

    private static String displayName(String code) {
        String two = "spa".equals(code) ? "es" : "eng".equals(code) ? "en" : "pt";
        String n = new Locale(two).getDisplayLanguage(new Locale(two));
        return n.length() == 0 ? code : Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    private void setBusy(boolean b) {
        busy = b;
        cancelled = false;
        progress.setVisibility(b ? View.VISIBLE : View.INVISIBLE);
        progress.setProgress(0);
        refresh();
    }

    // ---- extraccion de texto incrustado ----

    private final class ExtractTask extends AsyncTask<Void, Integer, String> {
        @Override
        protected void onPreExecute() {
            setBusy(true);
            progress.setMax(Math.max(1, book.pageCount));
        }

        @Override
        protected String doInBackground(Void... p) {
            PdfTextExtractor ex = null;
            try {
                ex = PdfTextExtractor.open(PdfPrepareActivity.this, new File(book.filePath));
                int n = ex.pageCount();
                for (int i = 0; i < n && !cancelled; i++) {
                    if (!texts.isProcessed(book.id, i)) {
                        LiteraryLayout.Result r;
                        try {
                            r = ex.extractLayout(i);
                        } catch (Exception e) {
                            r = new LiteraryLayout.Result("", "");
                        }
                        texts.saveLayout(book.id, i, r.text, r.spans, r.text.length() > 0
                                ? PageTextRepository.SOURCE_TEXT : PageTextRepository.SOURCE_NONE);
                    }
                    publishProgress(i + 1, n);
                }
                return null;
            } catch (Throwable e) {
                return String.valueOf(e.getMessage());
            } finally {
                if (ex != null) {
                    ex.close();
                }
            }
        }

        @Override
        protected void onProgressUpdate(Integer... v) {
            if (!destroyed) {
                progress.setMax(v[1]);
                progress.setProgress(v[0]);
                status.setText(getString(R.string.prep_working_extract, v[0], v[1]));
            }
        }

        @Override
        protected void onPostExecute(String error) {
            finishJob(error);
        }
    }

    // ---- reescaneo con estructura literaria (conserva progreso, marcadores y notas) ----

    private final class RescanTask extends AsyncTask<Void, Integer, String> {
        @Override
        protected void onPreExecute() {
            setBusy(true);
        }

        @Override
        protected String doInBackground(Void... p) {
            PdfTextExtractor ex = null;
            PdfBook pdf = null;
            OcrEngine engine = null;
            try {
                ex = PdfTextExtractor.open(PdfPrepareActivity.this, new File(book.filePath));
                List<String> installed = OcrLanguages.available(PdfPrepareActivity.this);
                if (!installed.isEmpty()) {
                    OcrEngine e = new OcrEngine();
                    if (e.init(PdfPrepareActivity.this, installed.get(0))) {
                        engine = e;
                        pdf = PdfBook.open(PdfPrepareActivity.this, new File(book.filePath));
                    }
                }
                ReadingRepository reading = new ReadingRepository(PdfPrepareActivity.this, LocalUser.ID);
                int n = ex.pageCount();
                for (int i = 0; i < n && !cancelled; i++) {
                    String[] old = texts.load(book.id, i);
                    if (old != null) {
                        LiteraryLayout.Result r = null;
                        boolean wasOcr = PageTextRepository.SOURCE_OCR.equals(old[1]);
                        if (!wasOcr) {
                            try {
                                r = ex.extractLayout(i);
                            } catch (Exception e) {
                                r = null;
                            }
                        }
                        String source = PageTextRepository.SOURCE_TEXT;
                        if ((wasOcr || r == null || r.text.length() == 0) && engine != null && pdf != null) {
                            Bitmap bmp = pdf.render(i, 1700, 2400, 1f);
                            if (bmp != null) {
                                r = engine.recognizeLayout(bmp);
                                bmp.recycle();
                                source = PageTextRepository.SOURCE_OCR;
                            }
                        }
                        if (r != null && r.text.length() > 0) {
                            texts.saveLayout(book.id, i, r.text, r.spans, source);
                            reading.remapChapter(book.id, i, old[0], r.text);
                        }
                    }
                    publishProgress(i + 1, n);
                }
                return null;
            } catch (Throwable e) {
                return String.valueOf(e.getMessage());
            } finally {
                if (engine != null) {
                    engine.close();
                }
                if (pdf != null) {
                    pdf.close();
                }
                if (ex != null) {
                    ex.close();
                }
            }
        }

        @Override
        protected void onProgressUpdate(Integer... v) {
            if (!destroyed) {
                progress.setMax(v[1]);
                progress.setProgress(v[0]);
                status.setText(getString(R.string.prep_working_rescan, v[0], v[1]));
            }
        }

        @Override
        protected void onPostExecute(String error) {
            finishJob(error);
        }
    }

    private void finishJob(String error) {
        if (destroyed) {
            return;
        }
        ContentLoader.forget();
        setBusy(false);
        if (error != null) {
            status.setText(getString(R.string.reader_error, error));
        }
    }

    // ---- OCR ----

    private void startOcr() {
        List<String> installed = OcrLanguages.available(this);
        if (installed.isEmpty()) {
            toast(R.string.ocr_missing);
            showLanguages();
            return;
        }
        String preferred = OcrLanguages.codeFor(book.originalLanguage);
        if (preferred == null) {
            preferred = OcrLanguages.codeFor(AppSettings.get(this).getLanguage().key);
        }
        if (installed.size() == 1) {
            new OcrTask(installed.get(0)).execute();
            return;
        }
        final String[] codes = installed.toArray(new String[0]);
        String[] labels = new String[codes.length];
        int checked = 0;
        for (int i = 0; i < codes.length; i++) {
            labels[i] = displayName(codes[i]);
            if (codes[i].equals(preferred)) {
                checked = i;
            }
        }
        final int[] sel = {checked};
        new AlertDialog.Builder(this).setTitle(R.string.ocr_choose_lang)
                .setSingleChoiceItems(labels, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        sel[0] = which;
                    }
                }).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.prep_start, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        new OcrTask(codes[sel[0]]).execute();
                    }
                }).show();
    }

    private final class OcrTask extends AsyncTask<Void, Integer, String> {
        private final String lang;

        OcrTask(String lang) {
            this.lang = lang;
        }

        @Override
        protected void onPreExecute() {
            setBusy(true);
        }

        @Override
        protected String doInBackground(Void... p) {
            PdfBook pdf = null;
            OcrEngine engine = new OcrEngine();
            try {
                if (!engine.init(PdfPrepareActivity.this, lang)) {
                    return getString(R.string.ocr_init_failed);
                }
                pdf = PdfBook.open(PdfPrepareActivity.this, new File(book.filePath));
                List<Integer> pages = texts.pagesNeedingOcr(book.id, pdf.pageCount());
                int done = 0;
                for (int page : pages) {
                    if (cancelled) {
                        break;
                    }
                    Bitmap bmp = pdf.render(page, 1700, 2400, 1f);
                    LiteraryLayout.Result r = new LiteraryLayout.Result("", "");
                    if (bmp != null) {
                        r = engine.recognizeLayout(bmp);
                        bmp.recycle();
                    }
                    texts.saveLayout(book.id, page, r.text, r.spans, PageTextRepository.SOURCE_OCR);
                    publishProgress(++done, pages.size());
                }
                return null;
            } catch (Throwable e) {
                return String.valueOf(e.getMessage());
            } finally {
                engine.close();
                if (pdf != null) {
                    pdf.close();
                }
            }
        }

        @Override
        protected void onProgressUpdate(Integer... v) {
            if (!destroyed) {
                progress.setMax(v[1]);
                progress.setProgress(v[0]);
                status.setText(getString(R.string.prep_working_ocr, v[0], v[1]));
            }
        }

        @Override
        protected void onPostExecute(String error) {
            finishJob(error);
        }
    }

    // ---- idiomas de OCR ----

    private void showLanguages() {
        final String[] codes = OcrLanguages.CODES;
        String[] labels = new String[codes.length];
        for (int i = 0; i < codes.length; i++) {
            labels[i] = displayName(codes[i]) + (OcrLanguages.isInstalled(this, codes[i]) || OcrLanguages.isBundled(this, codes[i])
                    ? "  ✔" : "  (~" + APPROX_MB[i] + " MB)");
        }
        new AlertDialog.Builder(this).setTitle(R.string.ocr_languages)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        installLanguage(which);
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void installLanguage(final int index) {
        final String lang = OcrLanguages.CODES[index];
        String[] options = {getString(R.string.ocr_download), getString(R.string.ocr_import)};
        new AlertDialog.Builder(this).setTitle(displayName(lang))
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            confirmDownload(lang, APPROX_MB[index]);
                        } else {
                            importLang = lang;
                            startActivityForResult(new Intent(PdfPrepareActivity.this, FileBrowserActivity.class)
                                    .putExtra(FileBrowserActivity.EXTRA_TRAINEDDATA, true), REQ_IMPORT);
                        }
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void confirmDownload(final String lang, int mb) {
        new AlertDialog.Builder(this).setTitle(R.string.ocr_download)
                .setMessage(getString(R.string.ocr_download_msg, mb))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ocr_download, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        new DownloadTask(lang).execute();
                    }
                }).show();
    }

    private final class DownloadTask extends AsyncTask<Void, Long, String> {
        private final String lang;

        DownloadTask(String lang) {
            this.lang = lang;
        }

        @Override
        protected void onPreExecute() {
            setBusy(true);
            progress.setMax(100);
        }

        @Override
        protected String doInBackground(Void... p) {
            try {
                OcrLanguages.download(PdfPrepareActivity.this, lang, new OcrLanguages.Progress() {
                    @Override
                    public boolean onProgress(long done, long total) {
                        publishProgress(done, total);
                        return !cancelled;
                    }
                });
                return null;
            } catch (Throwable e) {
                return cancelled ? "" : String.valueOf(e.getMessage());
            }
        }

        @Override
        protected void onProgressUpdate(Long... v) {
            if (!destroyed && v[1] > 0) {
                progress.setProgress((int) (v[0] * 100 / v[1]));
                status.setText(getString(R.string.ocr_downloading, (int) (v[0] / (1024 * 1024))));
            }
        }

        @Override
        protected void onPostExecute(String error) {
            if (destroyed) {
                return;
            }
            setBusy(false);
            if (error == null) {
                toast(R.string.ocr_installed_ok);
            } else if (error.length() > 0) {
                status.setText(getString(R.string.ocr_download_failed, error));
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_IMPORT && resultCode == RESULT_OK && data != null && importLang != null) {
            File f = new File(data.getStringExtra(FileBrowserActivity.EXTRA_PATH));
            try {
                if (!f.getName().equals(importLang + ".traineddata")) {
                    toast(R.string.ocr_wrong_file);
                    return;
                }
                OcrLanguages.importFile(this, f);
                toast(R.string.ocr_installed_ok);
                refresh();
            } catch (IOException e) {
                toast(R.string.ocr_wrong_file);
            }
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        cancelled = true;
        super.onDestroy();
    }
}
