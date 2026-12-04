package com.smartreader.app.ui;

import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spannable;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.reader.ContentLoader;
import com.smartreader.app.reader.PdfBook;
import com.smartreader.app.reader.StyleSpans;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.PageTextRepository;
import com.smartreader.app.repositories.ReadingRepository;
import com.smartreader.app.scanner.LiteraryLayout;
import com.smartreader.app.scanner.OcrEngine;
import com.smartreader.app.scanner.OcrLanguages;
import com.smartreader.app.scanner.PdfTextExtractor;

import java.io.File;
import java.util.List;

/** Muestra la pagina original del PDF junto al texto extraido para comprobar su fidelidad. */
public class PageCompareActivity extends BaseActivity {

    public static final String EXTRA_PAGE = "page";

    private Book book;
    private PageTextRepository texts;
    private PdfBook pdf;
    private int page;
    private ImageView image;
    private TextView extracted;
    private TextView label;
    private Bitmap shown;
    private boolean destroyed;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String id = getIntent().getStringExtra(BookDetailActivity.EXTRA_BOOK_ID);
        book = id == null ? null : new BookRepository(this, LocalUser.ID).getById(id);
        if (book == null || !Book.FORMAT_PDF.equals(book.format)) {
            finish();
            return;
        }
        texts = new PageTextRepository(this);
        try {
            pdf = PdfBook.open(this, new File(book.filePath));
        } catch (Throwable e) {
            finish();
            return;
        }
        page = Math.max(0, Math.min(getIntent().getIntExtra(EXTRA_PAGE, 0), pdf.pageCount() - 1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(themeColor(android.R.attr.windowBackground));
        image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(image, new LinearLayout.LayoutParams(-1, 0, 1f));

        label = new TextView(this);
        label.setGravity(android.view.Gravity.CENTER);
        label.setTextSize(16);
        label.setPadding(dp(8), dp(6), dp(8), dp(2));
        root.addView(label);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.addView(button("◀", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(page - 1);
            }
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        nav.addView(button(getString(R.string.compare_rescan), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rescanPage();
            }
        }), new LinearLayout.LayoutParams(0, -2, 2f));
        nav.addView(button("▶", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(page + 1);
            }
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(nav);

        ScrollView scroll = new ScrollView(this);
        extracted = new TextView(this);
        extracted.setTypeface(Typeface.MONOSPACE);
        extracted.setTextSize(13);
        extracted.setPadding(dp(10), dp(6), dp(10), dp(10));
        scroll.addView(extracted);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        show();
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        return b;
    }

    private void go(int p) {
        if (!busy && p >= 0 && p < pdf.pageCount()) {
            page = p;
            show();
        }
    }

    private void show() {
        label.setText(getString(R.string.compare_page, page + 1, pdf.pageCount()));
        int w = getResources().getDisplayMetrics().widthPixels;
        Bitmap bmp = pdf.render(page, w, w * 3 / 2, 1f);
        image.setImageBitmap(bmp);
        if (shown != null) {
            shown.recycle();
        }
        shown = bmp;
        String[] t = texts.load(book.id, page);
        String body = t == null ? "" : t[0];
        if (body.length() == 0) {
            extracted.setText(R.string.compare_empty);
            return;
        }
        // espacios y saltos visibles: ¶ marca el final de cada linea
        SpannableString s = new SpannableString(body.replace("\n", "¶\n"));
        String spans = texts.loadAllSpans(book.id, pdf.pageCount())[page];
        String[] original = body.split("\n", -1);
        int[] shift = new int[body.length() + 1];
        int extra = 0;
        int pos = 0;
        for (String line : original) {
            for (int k = 0; k < line.length(); k++) {
                shift[pos + k] = extra;
            }
            pos += line.length();
            if (pos < body.length()) {
                shift[pos] = extra;
                extra++;
                pos++;
            }
        }
        for (int[] sp : StyleSpans.parse(spans, body.length())) {
            int st = (sp[2] & StyleSpans.BOLD) != 0 || (sp[2] & StyleSpans.TITLE) != 0 ? Typeface.BOLD : Typeface.ITALIC;
            if ((sp[2] & StyleSpans.BOLD) != 0 && (sp[2] & StyleSpans.ITALIC) != 0) {
                st = Typeface.BOLD_ITALIC;
            }
            int a = sp[0] + shift[Math.min(sp[0], body.length())];
            int b = Math.min(s.length(), sp[1] + shift[Math.max(0, Math.min(sp[1] - 1, body.length()))]);
            if (b > a) {
                s.setSpan(new StyleSpan(st), a, b, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        extracted.setText(s);
    }

    /** Vuelve a leer solo esta pagina (texto directo; OCR si no tiene texto) sin perder marcadores ni notas. */
    private void rescanPage() {
        if (busy) {
            return;
        }
        busy = true;
        label.setText(R.string.compare_working);
        new AsyncTask<Void, Void, Boolean>() {
            @Override
            protected Boolean doInBackground(Void... p) {
                PdfTextExtractor ex = null;
                try {
                    String[] old = texts.load(book.id, page);
                    ex = PdfTextExtractor.open(PageCompareActivity.this, new File(book.filePath));
                    LiteraryLayout.Result r = ex.extractLayout(page);
                    String source = PageTextRepository.SOURCE_TEXT;
                    if (r.text.length() == 0 || (old != null && PageTextRepository.SOURCE_OCR.equals(old[1]))) {
                        List<String> langs = OcrLanguages.available(PageCompareActivity.this);
                        OcrEngine engine = new OcrEngine();
                        if (!langs.isEmpty() && engine.init(PageCompareActivity.this, langs.get(0))) {
                            try {
                                Bitmap bmp = pdf.render(page, 1700, 2400, 1f);
                                if (bmp != null) {
                                    r = engine.recognizeLayout(bmp);
                                    bmp.recycle();
                                    source = PageTextRepository.SOURCE_OCR;
                                }
                            } finally {
                                engine.close();
                            }
                        }
                    }
                    if (r.text.length() == 0) {
                        return false;
                    }
                    texts.saveLayout(book.id, page, r.text, r.spans, source);
                    if (old != null) {
                        new ReadingRepository(PageCompareActivity.this, LocalUser.ID)
                                .remapChapter(book.id, page, old[0], r.text);
                    }
                    ContentLoader.forget();
                    return true;
                } catch (Throwable e) {
                    return false;
                } finally {
                    if (ex != null) {
                        ex.close();
                    }
                }
            }

            @Override
            protected void onPostExecute(Boolean ok) {
                busy = false;
                if (!destroyed) {
                    show();
                    toast(ok ? R.string.compare_done : R.string.compare_nothing);
                }
            }
        }.execute();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (pdf != null) {
            pdf.close();
        }
        super.onDestroy();
    }
}
