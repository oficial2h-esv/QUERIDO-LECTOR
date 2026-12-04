package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.reader.Chapter;
import com.smartreader.app.repositories.TranslationRepository;
import com.smartreader.app.translation.LanguageDetector;
import com.smartreader.app.translation.OnlineTranslator;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.Bookmark;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.models.ReadingProgress;
import com.smartreader.app.reader.BookContent;
import com.smartreader.app.reader.ContentLoader;
import com.smartreader.app.reader.Labels;
import com.smartreader.app.reader.PageView;
import com.smartreader.app.reader.ReaderPalette;
import com.smartreader.app.reader.Searcher;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.ReadingRepository;
import com.smartreader.app.settings.AppSettings;
import com.smartreader.app.settings.ThemeMode;
import com.smartreader.app.speech.SpeechController;

import java.util.List;

/**
 * Lector de paginas. La posicion se guarda como (capitulo, desplazamiento de caracteres), por lo
 * que no se pierde al cambiar el tamano de letra, la orientacion o el interlineado.
 */
public class ReaderActivity extends BaseActivity {
    public static final String EXTRA_CHAPTER = "chapter";
    /** Abre un PDF en modo texto (extraido o por OCR) en lugar de la pagina original. */
    public static final String EXTRA_TEXT_MODE = "text_mode";
    public static final String EXTRA_OFFSET = "offset";
    private static final int REQ_INDEX = 1;
    private static final int MAX_SEARCH_HITS = 100;

    private BookRepository books;
    private ReadingRepository reading;
    private AppSettings settings;
    private Book book;
    private BookContent content;

    private PageView pageView;
    private TextView message;
    private TextView info;
    private SeekBar seek;
    private View top;
    private View bottom;
    private boolean chromeVisible = true;
    private boolean seeking;
    private boolean destroyed;
    private boolean restored;

    private int chapter;
    /** Ancla de la posicion en el capitulo; solo cambia al navegar, nunca al re-maquetar. */
    private int currentOffset;
    private int highlightStart = -1;
    private int highlightEnd = -1;

    private boolean focusOn;
    private boolean focusAuto;
    private boolean focusAtEnd;
    private final Handler autoHandler = new Handler();
    private boolean speechOn;
    private SpeechController speech;

    // ---- traduccion: el motor de voz solo recibe texto del idioma elegido ----
    private TranslationRepository translations;
    private String viewText = "";
    private String viewSpans = "";
    private boolean translatedView;
    private String viewLang = "";
    private String sourceLang;
    private String ttsLang = "es";
    private boolean keepOriginal;
    private boolean autoPlayNext;
    private OnlineTranslator activeTranslator;
    private android.app.ProgressDialog translateDialog;

    // ---- karaoke letra por letra ----
    private final Handler karaoke = new Handler();
    private int kWordStart = -1;
    private int kWordEnd = -1;
    private int kLast = -1;
    private long kStart;
    private long kDuration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reader);
        restored = savedInstanceState != null;
        settings = AppSettings.get(this);
        books = new BookRepository(this, LocalUser.ID);
        reading = new ReadingRepository(this, LocalUser.ID);
        translations = new TranslationRepository(this);

        pageView = (PageView) findViewById(R.id.reader_page);
        message = (TextView) findViewById(R.id.reader_message);
        info = (TextView) findViewById(R.id.reader_info);
        seek = (SeekBar) findViewById(R.id.reader_seek);
        top = findViewById(R.id.reader_top);
        bottom = findViewById(R.id.reader_bottom);

        String bookId = getIntent().getStringExtra(BookDetailActivity.EXTRA_BOOK_ID);
        book = bookId == null ? null : books.getById(bookId);
        if (book == null) {
            finish();
            return;
        }
        if (Book.FORMAT_PDF.equals(book.format) && !getIntent().getBooleanExtra(EXTRA_TEXT_MODE, false)) {
            Intent pdfIntent = new Intent(this, PdfReaderActivity.class);
            pdfIntent.putExtras(getIntent());
            startActivity(pdfIntent);
            finish();
            return;
        }
        android.text.SpannableString titleText = new android.text.SpannableString("v" + versionName() + "  " + book.title);
        int vEnd = versionName().length() + 1;
        titleText.setSpan(new android.text.style.RelativeSizeSpan(0.55f), 0, vEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) findViewById(R.id.reader_title)).setText(titleText);
        wireControls();
        applyStyle();
        message.setText(R.string.reader_loading);
        new LoadTask().execute();
    }

    private void wireControls() {
        findViewById(R.id.reader_back).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                finish();
            }
        }));
        findViewById(R.id.reader_btn_index).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                openIndex();
            }
        }));
        findViewById(R.id.reader_btn_search).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                showSearchDialog();
            }
        }));
        findViewById(R.id.reader_btn_bookmark).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                toggleBookmark();
            }
        }));
        findViewById(R.id.reader_btn_note).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                showNoteDialog();
            }
        }));
        findViewById(R.id.reader_btn_text).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                showTextSettings();
            }
        }));
        View original = findViewById(R.id.reader_btn_original);
        original.setVisibility(Book.FORMAT_PDF.equals(book.format) ? View.VISIBLE : View.GONE);
        original.setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                saveProgress();
                startActivity(new Intent(ReaderActivity.this, PdfReaderActivity.class)
                        .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id)
                        .putExtra(EXTRA_CHAPTER, chapter));
                finish();
            }
        }));
        View compare = findViewById(R.id.reader_btn_compare);
        compare.setVisibility(Book.FORMAT_PDF.equals(book.format) ? View.VISIBLE : View.GONE);
        compare.setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(ReaderActivity.this, PageCompareActivity.class)
                        .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id)
                        .putExtra(PageCompareActivity.EXTRA_PAGE, chapter));
            }
        }));
        findViewById(R.id.focus_speak).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setSpeech(true);
            }
        }));
        findViewById(R.id.reader_btn_focus).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setFocus(!focusOn);
            }
        }));
        findViewById(R.id.reader_btn_speech).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setSpeech(!speechOn);
            }
        }));
        findViewById(R.id.focus_prev).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                focusMove(-1);
            }
        }));
        findViewById(R.id.focus_next).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                focusMove(1);
            }
        }));
        findViewById(R.id.focus_auto).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setAuto(!focusAuto);
            }
        }));
        findViewById(R.id.focus_settings).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                showFocusSettings();
            }
        }));
        findViewById(R.id.focus_exit).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setFocus(false);
            }
        }));
        findViewById(R.id.speech_prev).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                if (speech != null) {
                    speech.previous();
                }
            }
        }));
        findViewById(R.id.speech_next).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                if (speech != null) {
                    speech.next();
                }
            }
        }));
        findViewById(R.id.speech_play).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                if (speech == null || !speech.isReady()) {
                    return;
                }
                if (speech.isSpeaking()) {
                    speech.pause();
                } else {
                    speech.play();
                }
            }
        }));
        findViewById(R.id.speech_settings).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                showSpeechSettings();
            }
        }));
        findViewById(R.id.speech_exit).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setSpeech(false);
            }
        }));
        findViewById(R.id.reader_btn_fullscreen).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                setChrome(false);
            }
        }));
        findViewById(R.id.reader_prev_page).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                previousPage();
            }
        }));
        findViewById(R.id.reader_next_page).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                nextPage();
            }
        }));
        findViewById(R.id.reader_prev_chapter).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                gotoChapter(chapter - 1);
            }
        }));
        findViewById(R.id.reader_next_chapter).setOnClickListener(click(new Runnable() {
            @Override
            public void run() {
                gotoChapter(chapter + 1);
            }
        }));

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                seeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                seeking = false;
                if (content != null) {
                    int pos = (int) ((long) s.getProgress() * content.totalChars() / s.getMax());
                    int c = content.chapterAt(pos);
                    navigateTo(c, pos - content.chapterStart(c));
                }
            }
        });

        final GestureDetector gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                float x = e.getX() / Math.max(1, pageView.getWidth());
                if (content == null) {
                    return true;
                }
                if (x < 0.25f) {
                    previousPage();
                } else if (x > 0.75f) {
                    nextPage();
                } else if (speechOn && speech != null && speech.isReady()
                        && pageView.offsetAt(e.getX(), e.getY()) >= 0) {
                    // tocar un texto elige desde donde empezar o seguir la lectura
                    currentOffset = pageView.offsetAt(e.getX(), e.getY());
                    saveProgress();
                    narrSentStart = -1;
                    pageView.setNarration(-1, -1, -1, -1);
                    boolean was = speech.isSpeaking();
                    speech.setText(viewText, currentOffset);
                    if (was) {
                        speech.play();
                    } else {
                        pageView.setNarration(currentOffset, currentOffset + 1, -1, -1);
                    }
                } else if (focusOn) {
                    pageView.focusAtY(e.getY());
                    currentOffset = pageView.getFocusOffset();
                    saveProgress();
                    restartAuto();
                } else {
                    setChrome(!chromeVisible);
                }
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null || content == null) {
                    return false;
                }
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > dp(80) && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    if (dx < 0) {
                        nextPage();
                    } else {
                        previousPage();
                    }
                    return true;
                }
                return false;
            }
        });
        pageView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                return gestures.onTouchEvent(event);
            }
        });
        pageView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) {
                    relayout();
                }
            }
        });
    }

    private View.OnClickListener click(final Runnable action) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (content != null || v.getId() == R.id.reader_back) {
                    action.run();
                }
            }
        };
    }

    // ---- carga ----

    private final class LoadTask extends AsyncTask<Void, Void, Object> {
        @Override
        protected Object doInBackground(Void... params) {
            try {
                return ContentLoader.load(ReaderActivity.this, book, new Labels(getString(R.string.reader_front),
                        getString(Book.FORMAT_PDF.equals(book.format) ? R.string.pdf_page : R.string.reader_part)));
            } catch (Exception e) {
                return e;
            }
        }

        @Override
        protected void onPostExecute(Object result) {
            if (destroyed) {
                return;
            }
            if (result instanceof BookContent) {
                onLoaded((BookContent) result);
            } else if (result instanceof ContentLoader.NoTextException) {
                startActivity(new Intent(ReaderActivity.this, PdfPrepareActivity.class)
                        .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id));
                finish();
            } else if (result instanceof ContentLoader.UnsupportedFormatException) {
                message.setText(getString(R.string.reader_unsupported, book.format));
                bottom.setVisibility(View.GONE);
            } else {
                message.setText(getString(R.string.reader_error, ((Exception) result).getMessage()));
                bottom.setVisibility(View.GONE);
            }
        }
    }

    private void onLoaded(BookContent loaded) {
        content = loaded;
        message.setVisibility(View.GONE);
        if (book.chapterCount != content.chapters.size()) {
            book.chapterCount = content.chapters.size();
            books.update(book);
        }
        int startChapter = 0;
        int startOffset = 0;
        Intent in = getIntent();
        if (in.hasExtra(EXTRA_CHAPTER) && !restored) {
            startChapter = in.getIntExtra(EXTRA_CHAPTER, 0);
            startOffset = in.getIntExtra(EXTRA_OFFSET, 0);
        } else {
            ReadingProgress p = reading.getProgress(book.id);
            if (p != null) {
                startChapter = p.chapter;
                startOffset = p.charOffset;
            }
        }
        startChapter = Math.max(0, Math.min(startChapter, content.chapters.size() - 1));
        showChapter(startChapter, startOffset);
        saveProgress();
    }

    // ---- navegacion ----

    private void showChapter(int c, int offset) {
        chapter = c;
        loadView(c);
        int origLen = Math.max(1, content.chapters.get(c).text.length());
        currentOffset = translatedView && offset != Integer.MAX_VALUE
                ? (int) Math.min(viewText.length(), (long) offset * viewText.length() / origLen) : offset;
        pageView.setChapterText(viewText, viewSpans);
        pageView.setFigures(null, null, false);
        relayout();
        loadFigures(c);
    }

    private com.smartreader.app.reader.FigureStore figures;

    /** Muestra las fotos de la pagina del PDF encima de su texto (se recortan del original la primera vez). */
    private void loadFigures(final int c) {
        if (book == null || !Book.FORMAT_PDF.equals(book.format) || book.filePath == null) {
            return;
        }
        final int w = pageView.getWidth() - pageView.getPaddingLeft() - pageView.getPaddingRight();
        final int h = pageView.getHeight() - pageView.getPaddingTop() - pageView.getPaddingBottom();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (figures == null) {
            figures = new com.smartreader.app.reader.FigureStore(this, book.id, new java.io.File(book.filePath));
        }
        final com.smartreader.app.reader.FigureStore store = figures;
        final int textLen = content.chapters.get(c).text.trim().length();
        new AsyncTask<Void, Void, com.smartreader.app.reader.FigureStore.Result>() {
            @Override
            protected com.smartreader.app.reader.FigureStore.Result doInBackground(Void... p) {
                return store.load(c, w, h * 6 / 10, textLen);
            }

            @Override
            protected void onPostExecute(com.smartreader.app.reader.FigureStore.Result r) {
                if (r == null || destroyed || chapter != c) {
                    return;
                }
                pageView.setFigures(r.top, r.bottom, r.full);
                relayout();
            }
        }.execute();
    }

    private void loadView(int c) {
        Chapter ch = content.chapters.get(c);
        String t = viewLang.length() > 0 ? translations.load(book.id, c, viewLang) : null;
        translatedView = t != null;
        viewText = translatedView ? t : ch.text;
        viewSpans = translatedView ? "" : ch.spans;
    }

    /** Desplazamiento equivalente en el texto original (las posiciones guardadas siempre son del original). */
    private int toOrig(int off) {
        if (!translatedView || content == null) {
            return off;
        }
        int ol = content.chapters.get(chapter).text.length();
        return (int) Math.min(ol, (long) off * ol / Math.max(1, viewText.length()));
    }

    /** Maqueta con el tamano actual y muestra la pagina que contiene el ancla. */
    private void relayout() {
        if (content == null || !pageView.rebuild()) {
            return;
        }
        boolean keepFocus = focusOn && pageView.getFocusOffset() >= 0;
        pageView.setPage(pageView.pageForOffset(keepFocus ? pageView.getFocusOffset() : currentOffset));
        pageView.setHighlight(highlightStart, highlightEnd);
        if (focusOn && !keepFocus) {
            if (focusAtEnd) {
                pageView.focusLastOnPage();
            } else {
                pageView.focusFirstOnPage();
            }
            focusAtEnd = false;
        }
        updateInfo();
    }

    private void navigateTo(int c, int offset) {
        clearHighlight();
        focusAtEnd = offset == Integer.MAX_VALUE;
        showChapter(c, offset);
        anchorToPage();
        saveProgress();
        resyncSpeech();
    }

    private void anchorToPage() {
        if (pageView.getPageCount() > 0) {
            currentOffset = pageView.pageStartOffset(pageView.getPage());
            updateInfo();
        }
    }

    private void clearHighlight() {
        highlightStart = -1;
        highlightEnd = -1;
        pageView.setHighlight(-1, -1);
    }

    private void nextPage() {
        if (content == null) {
            return;
        }
        clearHighlight();
        if (pageView.getPage() + 1 < pageView.getPageCount()) {
            pageView.setPage(pageView.getPage() + 1);
            if (focusOn) {
                pageView.focusFirstOnPage();
            }
            anchorToPage();
            saveProgress();
            resyncSpeech();
        } else if (chapter + 1 < content.chapters.size()) {
            navigateTo(chapter + 1, 0);
        } else {
            toast(R.string.reader_end);
        }
    }

    private void previousPage() {
        if (content == null) {
            return;
        }
        clearHighlight();
        if (pageView.getPage() > 0) {
            pageView.setPage(pageView.getPage() - 1);
            if (focusOn) {
                pageView.focusFirstOnPage();
            }
            anchorToPage();
            saveProgress();
            resyncSpeech();
        } else if (chapter > 0) {
            navigateTo(chapter - 1, Integer.MAX_VALUE);
        } else {
            toast(R.string.reader_start);
        }
    }

    private void gotoChapter(int c) {
        if (c < 0) {
            toast(R.string.reader_start);
        } else if (c >= content.chapters.size()) {
            toast(R.string.reader_end);
        } else {
            navigateTo(c, 0);
        }
    }

    private void saveProgress() {
        if (content != null) {
            reading.saveProgress(book.id, chapter, toOrig(currentOffset),
                    content.percent(chapter, toOrig(currentOffset)), lastLineText());
        }
    }

    /** Linea que se estaba leyendo, para mostrarla en el historial. */
    private String lastLineText() {
        int n = viewText.length();
        if (n == 0) {
            return "";
        }
        int pos = Math.max(0, Math.min(currentOffset, n - 1));
        int a = viewText.lastIndexOf('\n', pos) + 1;
        int b = viewText.indexOf('\n', pos);
        if (b < 0) {
            b = n;
        }
        if (b - a > 110) {
            a = pos;
            b = Math.min(b, a + 110);
        }
        return viewText.substring(a, b).trim();
    }

    @Override
    protected void onResume() {
        super.onResume();
        startFocusKaraoke();
    }

    private void updateInfo() {
        if (content == null || pageView.getPageCount() == 0) {
            return;
        }
        int percent = content.percent(chapter, toOrig(currentOffset));
        info.setText(getString(R.string.reader_info, chapter + 1, content.chapters.size(),
                pageView.getPage() + 1, pageView.getPageCount(), percent));
        if (!seeking && content.totalChars() > 0) {
            seek.setProgress((int) ((long) content.globalPosition(chapter, toOrig(currentOffset)) * seek.getMax()
                    / content.totalChars()));
        }
    }

    // ---- apariencia ----

    private void applyStyle() {
        ReaderPalette pal = ReaderPalette.of(settings.getReaderTheme(),
                focusOn ? 100 : settings.getReaderContrast());
        float px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, settings.getReaderFontSp(),
                getResources().getDisplayMetrics());
        int spacing = focusOn ? settings.getFocusLineSpacing() : settings.getReaderLineSpacing();
        pageView.setStyle(px, spacing / 100f, pal.text, pal.highlight);
        int dim = ReaderPalette.blend(pal.text, pal.background, settings.getFocusDim() / 100f);
        pageView.setAllItalic(settings.getReaderItalic());
        pageView.setFocusStyle(focusOn, focusOn && settings.getFocusBold(),
                focusOn ? settings.getFocusWordSpacing() : 0, dim, pal.highlight & 0x55FFFFFF | 0x55000000);
        pageView.setNarrationStyle(ReaderPalette.blend(pal.text, pal.background, 0.72f),
                ReaderPalette.blend(pal.text, pal.background, 0.55f), 0xFFFFB300);
        pageView.setBackgroundColor(pal.background);
        message.setTextColor(pal.secondary);
        findViewById(R.id.reader_root).setBackgroundColor(pal.background);
    }

    private void setChrome(boolean show) {
        chromeVisible = show;
        top.setVisibility(show ? View.VISIBLE : View.GONE);
        bottom.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
    }

    // ---- marcadores y notas ----

    private String pageSnippet(int max) {
        String s = pageView.pageText(pageView.getPage()).toString().replaceAll("\\s+", " ").trim();
        return s.length() > max ? s.substring(0, max) + "\u2026" : s;
    }

    private void toggleBookmark() {
        int p = pageView.getPage();
        Bookmark existing = reading.findBookmark(book.id, chapter, toOrig(pageView.pageStartOffset(p)),
                toOrig(pageView.pageEndOffset(p)) + 1);
        if (existing != null) {
            reading.deleteBookmark(existing.id);
            toast(R.string.reader_bookmark_removed);
        } else {
            reading.addBookmark(book.id, chapter, toOrig(pageView.pageStartOffset(p)),
                    content.chapters.get(chapter).title + ": " + pageSnippet(60));
            toast(R.string.reader_bookmark_added);
        }
    }

    private void showNoteDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        Context dc = b.getContext();
        final EditText input = new EditText(dc);
        input.setHint(R.string.reader_note_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(3);
        input.setGravity(android.view.Gravity.TOP);
        final int start = toOrig(pageView.pageStartOffset(pageView.getPage()));
        final String quote = pageSnippet(160);
        b.setTitle(R.string.reader_note_title).setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String t = input.getText().toString().trim();
                        if (t.length() > 0) {
                            reading.addNote(book.id, chapter, start, quote, t);
                            toast(R.string.reader_note_saved);
                        }
                    }
                }).show();
    }

    // ---- indice y busqueda ----

    private void openIndex() {
        Intent i = new Intent(this, ChapterIndexActivity.class);
        i.putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id);
        i.putExtra(ChapterIndexActivity.EXTRA_CURRENT, chapter);
        startActivityForResult(i, REQ_INDEX);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_INDEX && resultCode == RESULT_OK && data != null && content != null) {
            gotoChapter(data.getIntExtra(EXTRA_CHAPTER, chapter));
        }
    }

    private void showSearchDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        final EditText input = new EditText(b.getContext());
        input.setHint(R.string.reader_search_hint);
        input.setSingleLine(true);
        b.setView(input).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.reader_search, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        runSearch(input.getText().toString());
                    }
                }).show();
    }

    private void runSearch(String query) {
        if (query.trim().length() < Searcher.MIN_QUERY) {
            toast(R.string.reader_search_short);
            return;
        }
        final List<Searcher.Hit> hits = Searcher.search(content, query, MAX_SEARCH_HITS);
        if (hits.isEmpty()) {
            toast(R.string.reader_search_none);
            return;
        }
        String[] items = new String[hits.size()];
        for (int i = 0; i < items.length; i++) {
            Searcher.Hit h = hits.get(i);
            items[i] = content.chapters.get(h.chapter).title + "\n" + h.snippet;
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.reader_search_results, hits.size()))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Searcher.Hit h = hits.get(which);
                        showChapter(h.chapter, h.offset);
                        highlightStart = h.offset;
                        highlightEnd = h.offset + h.length;
                        relayout();
                        anchorToPage();
                        saveProgress();
                    }
                }).setNegativeButton(R.string.close, null).show();
    }

    // ---- ajustes de lectura ----

    private void showTextSettings() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        Context dc = b.getContext();
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(4));

        final TextView fontLabel = new TextView(dc);
        final SeekBar font = new SeekBar(dc);
        font.setMax(AppSettings.READER_FONT_MAX - AppSettings.READER_FONT_MIN);
        font.setProgress(settings.getReaderFontSp() - AppSettings.READER_FONT_MIN);
        fontLabel.setText(getString(R.string.reader_font_size, settings.getReaderFontSp()));
        font.setOnSeekBarChangeListener(new RestyleListener() {
            @Override
            void onValue(int progress, boolean commit) {
                int v = AppSettings.READER_FONT_MIN + progress;
                fontLabel.setText(getString(R.string.reader_font_size, v));
                if (commit) {
                    settings.setReaderFontSp(v);
                }
            }
        });

        final TextView spacingLabel = new TextView(dc);
        final SeekBar spacing = new SeekBar(dc);
        spacing.setMax((AppSettings.READER_SPACING_MAX - AppSettings.READER_SPACING_MIN) / 5);
        spacing.setProgress((settings.getReaderLineSpacing() - AppSettings.READER_SPACING_MIN) / 5);
        spacingLabel.setText(getString(R.string.reader_line_spacing, settings.getReaderLineSpacing()));
        spacing.setOnSeekBarChangeListener(new RestyleListener() {
            @Override
            void onValue(int progress, boolean commit) {
                int v = AppSettings.READER_SPACING_MIN + progress * 5;
                spacingLabel.setText(getString(R.string.reader_line_spacing, v));
                if (commit) {
                    settings.setReaderLineSpacing(v);
                }
            }
        });

        final TextView contrastLabel = new TextView(dc);
        final SeekBar contrast = new SeekBar(dc);
        contrast.setMax(100);
        contrast.setProgress(settings.getReaderContrast());
        contrastLabel.setText(getString(R.string.reader_contrast, settings.getReaderContrast()));
        contrast.setOnSeekBarChangeListener(new RestyleListener() {
            @Override
            void onValue(int progress, boolean commit) {
                contrastLabel.setText(getString(R.string.reader_contrast, progress));
                if (commit) {
                    settings.setReaderContrast(progress);
                }
            }
        });

        TextView themeLabel = new TextView(dc);
        themeLabel.setText(R.string.reader_theme);
        RadioGroup themes = new RadioGroup(dc);
        themes.setOrientation(RadioGroup.HORIZONTAL);
        final ThemeMode[] modes = {ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SEPIA};
        int[] names = {R.string.theme_light, R.string.theme_dark, R.string.theme_sepia};
        for (int i = 0; i < modes.length; i++) {
            RadioButton rb = new RadioButton(dc);
            rb.setId(i + 1);
            rb.setText(names[i]);
            themes.addView(rb);
            if (modes[i] == settings.getReaderTheme()) {
                rb.setChecked(true);
            }
        }
        themes.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int id) {
                settings.setReaderTheme(modes[id - 1]);
                applyStyle();
                relayout();
            }
        });

        box.addView(fontLabel);
        box.addView(font);
        box.addView(spacingLabel);
        box.addView(spacing);
        box.addView(contrastLabel);
        box.addView(contrast);
        box.addView(themeLabel);
        box.addView(themes);
        android.widget.CheckBox italic = new android.widget.CheckBox(dc);
        italic.setText(R.string.reader_italic);
        italic.setChecked(settings.getReaderItalic());
        italic.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton v, boolean checked) {
                settings.setReaderItalic(checked);
                applyStyle();
                relayout();
            }
        });
        box.addView(italic);
        android.widget.ScrollView scroll = new android.widget.ScrollView(dc);
        scroll.addView(box);
        b.setTitle(R.string.reader_settings).setView(scroll).setPositiveButton(R.string.close, null).show();
    }

    /** Actualiza la etiqueta mientras se mueve y aplica el cambio al soltar (re-maquetar es costoso). */
    private abstract class RestyleListener implements SeekBar.OnSeekBarChangeListener {
        abstract void onValue(int progress, boolean commit);

        @Override
        public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
            onValue(progress, false);
        }

        @Override
        public void onStartTrackingTouch(SeekBar s) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar s) {
            onValue(s.getProgress(), true);
            applyStyle();
            relayout();
        }
    }

    // ---- Focus ----

    private long lastSaveAt;
    private int fkOffset = -1;
    private long fkStart;
    private long[] fkTimes = new long[0];

    /** Karaoke del modo Focus: la linea con foco se ilumina en dorado al ritmo de las palabras por minuto. */
    private final Runnable focusKaraoke = new Runnable() {
        @Override
        public void run() {
            if (destroyed || !focusOn || speechOn) {
                return;
            }
            int off = pageView.getFocusOffset();
            if (off < 0) {
                autoHandler.postDelayed(this, 250);
                return;
            }
            long now = android.os.SystemClock.uptimeMillis();
            if (off != fkOffset) {
                fkOffset = off;
                fkStart = now;
                fkTimes = focusTimes();
            }
            long elapsed = now - fkStart;
            pageView.setFocusProgress(pageView.focusLineStart()
                    + com.smartreader.app.reader.FocusTiming.litCount(fkTimes, elapsed));
            autoHandler.postDelayed(this, elapsed < com.smartreader.app.reader.FocusTiming.total(fkTimes) ? 40 : 250);
        }
    };

    private long[] focusTimes() {
        int a = pageView.focusLineStart();
        int b = pageView.focusLineEnd();
        if (a < 0 || b <= a || b > viewText.length()) {
            return new long[0];
        }
        return com.smartreader.app.reader.FocusTiming.build(viewText.substring(a, b).replace('\n', ' '),
                60000 / Math.max(1, settings.getFocusWpm()), settings.getSpeechPause());
    }

    private void startFocusKaraoke() {
        autoHandler.removeCallbacks(focusKaraoke);
        fkOffset = -1;
        if (focusOn && !speechOn) {
            focusKaraoke.run();
        }
    }

    private void setFocus(boolean on) {
        if (on == focusOn || content == null) {
            return;
        }
        if (!on || speechOn) {
            setAuto(false);
        }
        focusOn = on;
        updatePanels();
        applyStyle();
        if (on) {
            pageView.setFocusOffset(-1);
            if (settings.getFocusHideUi()) {
                setChrome(false);
            }
        } else {
            autoHandler.removeCallbacks(focusKaraoke);
            pageView.setFocusProgress(-1);
            setChrome(true);
        }
        relayout();
        startFocusKaraoke();
        if (!on) {
            saveProgress();
        }
    }

    private void focusMove(int dir) {
        if (!focusOn || content == null) {
            return;
        }
        if (pageView.moveFocus(dir)) {
            currentOffset = pageView.getFocusOffset();
            saveProgress();
            updateInfo();
        } else if (dir > 0 && chapter + 1 < content.chapters.size()) {
            navigateTo(chapter + 1, 0);
        } else if (dir < 0 && chapter > 0) {
            navigateTo(chapter - 1, Integer.MAX_VALUE);
        } else {
            setAuto(false);
            toast(dir > 0 ? R.string.reader_end : R.string.reader_start);
            return;
        }
        restartAuto();
    }

    private final Runnable autoStep = new Runnable() {
        @Override
        public void run() {
            if (focusOn && focusAuto) {
                focusMove(1);
            }
        }
    };

    private void setAuto(boolean on) {
        focusAuto = on && focusOn;
        autoHandler.removeCallbacks(autoStep);
        pageView.setKeepScreenOn(focusAuto);
        ((Button) findViewById(R.id.focus_auto)).setText(focusAuto ? R.string.focus_auto_stop : R.string.focus_auto_start);
        if (focusAuto) {
            scheduleAuto();
        }
    }

    private void restartAuto() {
        if (focusAuto) {
            autoHandler.removeCallbacks(autoStep);
            scheduleAuto();
        }
    }

    private void scheduleAuto() {
        long ms = com.smartreader.app.reader.FocusTiming.total(focusTimes());
        autoHandler.postDelayed(autoStep, Math.max(400, ms));
    }

    private void showFocusSettings() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        Context dc = b.getContext();
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(4));

        final TextView dimLabel = new TextView(dc);
        SeekBar dim = new SeekBar(dc);
        dim.setMax(95);
        dim.setProgress(settings.getFocusDim());
        dimLabel.setText(getString(R.string.focus_dim, settings.getFocusDim()));
        dim.setOnSeekBarChangeListener(new RestyleListener() {
            @Override
            void onValue(int progress, boolean commit) {
                dimLabel.setText(getString(R.string.focus_dim, progress));
                if (commit) {
                    settings.setFocusDim(progress);
                }
            }
        });

        final CheckBox bold = new CheckBox(dc);
        bold.setText(R.string.focus_bold);
        bold.setChecked(settings.getFocusBold());
        bold.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean checked) {
                settings.setFocusBold(checked);
                applyStyle();
                relayout();
            }
        });

        final TextView wordLabel = new TextView(dc);
        SeekBar word = new SeekBar(dc);
        word.setMax(150);
        word.setProgress(settings.getFocusWordSpacing());
        wordLabel.setText(getString(R.string.focus_word_spacing, settings.getFocusWordSpacing()));
        word.setOnSeekBarChangeListener(new RestyleListener() {
            @Override
            void onValue(int progress, boolean commit) {
                wordLabel.setText(getString(R.string.focus_word_spacing, progress));
                if (commit) {
                    settings.setFocusWordSpacing(progress);
                }
            }
        });

        final TextView lineLabel = new TextView(dc);
        SeekBar line = new SeekBar(dc);
        final int lineMin = AppSettings.READER_SPACING_MIN;
        line.setMax((AppSettings.READER_SPACING_MAX + 40 - lineMin) / 5);
        line.setProgress((settings.getFocusLineSpacing() - lineMin) / 5);
        lineLabel.setText(getString(R.string.focus_line_spacing, settings.getFocusLineSpacing()));
        line.setOnSeekBarChangeListener(new RestyleListener() {
            @Override
            void onValue(int progress, boolean commit) {
                int v = lineMin + progress * 5;
                lineLabel.setText(getString(R.string.focus_line_spacing, v));
                if (commit) {
                    settings.setFocusLineSpacing(v);
                }
            }
        });

        final TextView wpmLabel = new TextView(dc);
        SeekBar wpm = new SeekBar(dc);
        wpm.setMax((AppSettings.FOCUS_WPM_MAX - AppSettings.FOCUS_WPM_MIN) / 10);
        wpm.setProgress((settings.getFocusWpm() - AppSettings.FOCUS_WPM_MIN) / 10);
        wpmLabel.setText(getString(R.string.focus_wpm, settings.getFocusWpm()));
        wpm.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                wpmLabel.setText(getString(R.string.focus_wpm, AppSettings.FOCUS_WPM_MIN + progress * 10));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                settings.setFocusWpm(AppSettings.FOCUS_WPM_MIN + s.getProgress() * 10);
                restartAuto();
            }
        });

        CheckBox hide = new CheckBox(dc);
        hide.setText(R.string.focus_hide_ui);
        hide.setChecked(settings.getFocusHideUi());
        hide.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean checked) {
                settings.setFocusHideUi(checked);
                setChrome(!checked);
            }
        });

        box.addView(dimLabel);
        box.addView(dim);
        box.addView(bold);
        box.addView(wordLabel);
        box.addView(word);
        box.addView(lineLabel);
        box.addView(line);
        box.addView(wpmLabel);
        box.addView(wpm);
        box.addView(hide);
        android.widget.ScrollView scroll = new android.widget.ScrollView(dc);
        scroll.addView(box);
        b.setTitle(R.string.focus_title).setView(scroll).setPositiveButton(R.string.close, null).show();
    }

    // ---- Read Me (voz) ----

    /** Idioma del texto original: se detecta en el propio texto y, si no es concluyente, se usa el del libro. */
    private String bookLanguage() {
        if (sourceLang == null) {
            String found = "";
            for (int i = 0; i < Math.min(content.chapters.size(), 25) && found.length() == 0; i++) {
                found = LanguageDetector.detect(content.chapters.get((chapter + i) % content.chapters.size()).text);
            }
            if (found.length() == 0) {
                String l = book.originalLanguage;
                found = l == null || l.length() < 2 ? "es" : l.substring(0, 2).toLowerCase(java.util.Locale.ENGLISH);
            }
            sourceLang = found;
        }
        return sourceLang;
    }

    private String speechLanguage() {
        String l = settings.getSpeechLanguage();
        return l.length() == 0 ? bookLanguage() : l;
    }

    private static String base(String tag) {
        return tag.length() >= 2 ? tag.substring(0, 2).toLowerCase(java.util.Locale.ENGLISH) : tag;
    }

    private void ensureView(String lang) {
        viewLang = lang;
        boolean has = lang.length() > 0 && translations.has(book.id, chapter, lang);
        if (has != translatedView) {
            showChapter(chapter, toOrig(currentOffset));
        }
    }

    /**
     * Deja listo el texto y el idioma de voz coherentes entre si: o traduccion al idioma elegido, o el
     * original con su propio idioma. Si falta la traduccion, pregunta antes de usar internet.
     */
    private void resolveLanguage(final Runnable ok) {
        String target = base(speechLanguage());
        String source = bookLanguage();
        if (source.equals(target)) {
            ensureView("");
            ttsLang = speechLanguage();
            ok.run();
            return;
        }
        if (translations.has(book.id, chapter, target)) {
            ensureView(target);
            ttsLang = speechLanguage();
            ok.run();
            return;
        }
        if (keepOriginal) {
            ensureView("");
            ttsLang = source;
            ok.run();
            return;
        }
        askTranslation(target, source, ok);
    }

    private void askTranslation(final String target, final String source, final Runnable ok) {
        final int pending = content.chapters.size() - translations.count(book.id, target);
        new AlertDialog.Builder(this)
                .setTitle(R.string.tr_title)
                .setMessage(getString(R.string.tr_missing, langName(source), langName(target)))
                .setPositiveButton(R.string.tr_chapter, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        downloadTranslation(target, source, false, ok);
                    }
                })
                .setNeutralButton(getString(R.string.tr_book, pending), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        downloadTranslation(target, source, true, ok);
                    }
                })
                .setNegativeButton(R.string.tr_original, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        keepOriginal = true;
                        resolveLanguage(ok);
                    }
                }).show();
    }

    private static String langName(String code) {
        java.util.Locale l = new java.util.Locale(code);
        return l.getDisplayLanguage(l);
    }

    private boolean online() {
        android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        android.net.NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected();
    }

    private void downloadTranslation(final String target, final String source, final boolean all,
                                     final Runnable ok) {
        if (!online()) {
            new AlertDialog.Builder(this).setMessage(R.string.tr_offline)
                    .setPositiveButton(R.string.tr_original, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            keepOriginal = true;
                            resolveLanguage(ok);
                        }
                    }).setNegativeButton(R.string.close, null).show();
            return;
        }
        final List<Integer> todo = new java.util.ArrayList<Integer>();
        for (int i = 0; i < content.chapters.size(); i++) {
            int c = (chapter + i) % content.chapters.size();
            if (!all && c != chapter) {
                continue;
            }
            if (!translations.has(book.id, c, target)) {
                todo.add(c);
            }
        }
        final OnlineTranslator tr = new OnlineTranslator();
        activeTranslator = tr;
        translateDialog = new android.app.ProgressDialog(this);
        translateDialog.setMessage(getString(R.string.tr_working));
        translateDialog.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        translateDialog.setMax(todo.size());
        translateDialog.setCancelable(false);
        translateDialog.setButton(android.app.ProgressDialog.BUTTON_NEGATIVE, getString(R.string.cancel),
                new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        tr.cancel();
                    }
                });
        translateDialog.show();
        new android.os.AsyncTask<Void, Integer, String>() {
            @Override
            protected String doInBackground(Void... p) {
                try {
                    int n = 0;
                    for (int c : todo) {
                        String t = content.chapters.get(c).text;
                        translations.save(book.id, c, target, t.trim().length() == 0 ? t
                                : tr.translate(t, source, target));
                        publishProgress(++n);
                    }
                    return null;
                } catch (java.io.IOException e) {
                    return "cancelled".equals(e.getMessage()) ? "" : String.valueOf(e.getMessage());
                }
            }

            @Override
            protected void onProgressUpdate(Integer... v) {
                if (!destroyed && translateDialog != null) {
                    translateDialog.setProgress(v[0]);
                }
            }

            @Override
            protected void onPostExecute(String error) {
                if (destroyed) {
                    return;
                }
                if (translateDialog != null) {
                    translateDialog.dismiss();
                    translateDialog = null;
                }
                if (error != null) {
                    if (error.length() > 0) {
                        android.widget.Toast.makeText(ReaderActivity.this, getString(R.string.tr_failed, error),
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                resolveLanguage(ok);
            }
        }.execute();
    }

    private void updatePanels() {
        findViewById(R.id.focus_panel).setVisibility(focusOn && !speechOn ? View.VISIBLE : View.GONE);
        findViewById(R.id.speech_panel).setVisibility(speechOn ? View.VISIBLE : View.GONE);
    }

    private int narrSentStart = -1;
    private int narrSentEnd = -1;

    private void setSpeech(boolean on) {
        if (on == speechOn || content == null) {
            return;
        }
        speechOn = on;
        if (on) {
            setAuto(false);
            autoHandler.removeCallbacks(focusKaraoke);
            pageView.setFocusProgress(-1);
        }
        updatePanels();
        if (!on) {
            startFocusKaraoke();
            karaoke.removeCallbacks(karaokeTick);
            if (translatedView) {
                // al salir de Read Me se vuelve al texto original, en la misma posicion
                int orig = toOrig(currentOffset);
                viewLang = "";
                showChapter(chapter, orig);
            }
            if (speech != null) {
                speech.stop();
            }
            pageView.setKeepScreenOn(false);
            narrSentStart = -1;
            pageView.setNarration(-1, -1, -1, -1);
            clearHighlight();
            saveProgress();
            return;
        }
        if (speech == null) {
            speech = new SpeechController(this, speechListener);
            speech.init(settings.getSpeechEngine());
        } else {
            startNarration();
        }
    }

    private final SpeechController.Listener speechListener = new SpeechController.Listener() {
        @Override
        public void onReady(boolean ok) {
            if (destroyed || !speechOn) {
                return;
            }
            if (!ok) {
                speechUnavailable(getString(R.string.speech_no_engine));
                return;
            }
            startNarration();
        }

        @Override
        public void onSentence(int start, int end) {
            if (destroyed || !speechOn) {
                return;
            }
            highlightStart = start;
            highlightEnd = end;
            int p = pageView.pageForOffset(start);
            if (p != pageView.getPage()) {
                pageView.setPage(p);
            }
            karaoke.removeCallbacks(karaokeTick);
            kWordStart = -1;
            kLast = -1;
            narrSentStart = start;
            narrSentEnd = end;
            pageView.setHighlight(-1, -1);
            pageView.setNarration(start, end, -1, -1);
            currentOffset = start;
            saveProgress();
            updateInfo();
        }

        @Override
        public void onWord(int start, int end) {
            if (destroyed || !speechOn || narrSentStart < 0) {
                return;
            }
            int p = pageView.pageForOffset(start);
            if (p != pageView.getPage()) {
                pageView.setPage(p);
            }
            kWordStart = start;
            kWordEnd = end;
            kStart = android.os.SystemClock.uptimeMillis();
            // ~14 letras por segundo a velocidad normal; la velocidad elegida lo escala
            kDuration = Math.max(150L, (long) (end - start) * 7100L / Math.max(40, settings.getSpeechRate()));
            kLast = -1;
            karaoke.removeCallbacks(karaokeTick);
            karaokeTick.run();
            currentOffset = start;
            if (kStart - lastSaveAt > 4000) {
                lastSaveAt = kStart;
                saveProgress();
            }
        }

        @Override
        public void onFinished() {
            if (destroyed || !speechOn || content == null) {
                return;
            }
            if (chapter + 1 < content.chapters.size()) {
                autoPlayNext = true;
                navigateTo(chapter + 1, 0);
            } else {
                toast(R.string.reader_end);
            }
        }

        @Override
        public void onStateChanged(boolean speaking) {
            ((Button) findViewById(R.id.speech_play)).setText(speaking ? R.string.speech_pause : R.string.speech_play);
            if (!speaking) {
                karaoke.removeCallbacks(karaokeTick);
            }
            pageView.setKeepScreenOn(speaking);
        }
    };

    /** Avanza la iluminacion letra a letra dentro de la palabra que se esta diciendo. */
    private final Runnable karaokeTick = new Runnable() {
        @Override
        public void run() {
            if (destroyed || !speechOn || kWordStart < 0 || narrSentStart < 0) {
                return;
            }
            float f = Math.min(1f, (android.os.SystemClock.uptimeMillis() - kStart) / (float) kDuration);
            int pos = kWordStart + (int) Math.ceil((kWordEnd - kWordStart) * f);
            if (pos != kLast) {
                kLast = pos;
                pageView.setNarration(narrSentStart, narrSentEnd, kWordStart, pos);
            }
            if (f < 1f) {
                karaoke.postDelayed(this, 40);
            }
        }
    };

    /** Empieza a narrar desde la posicion actual. */
    private void startNarration() {
        beginSpeech(true);
    }

    /** Prepara idioma, texto y voz y deja la narracion lista (y la reproduce si play). */
    private void beginSpeech(final boolean play) {
        if (content == null || speech == null || !speech.isReady()) {
            return;
        }
        resolveLanguage(new Runnable() {
            @Override
            public void run() {
                if (destroyed || !speechOn) {
                    return;
                }
                speech.setLanguage(ttsLang);
                if (!speech.isLanguageAvailable(ttsLang)) {
                    speechUnavailable(getString(R.string.speech_no_language, ttsLang));
                    return;
                }
                VoiceSettingsDialog.apply(speech, settings);
                if (viewText.trim().length() == 0) {
                    toast(R.string.speech_empty);
                    return;
                }
                speech.setText(viewText, currentOffset);
                if (play) {
                    speech.play();
                }
            }
        });
    }

    private void speechUnavailable(String msg) {
        new AlertDialog.Builder(this).setMessage(msg)
                .setPositiveButton(R.string.speech_install, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));
                        } catch (RuntimeException e) {
                            toast(R.string.speech_failed);
                        }
                    }
                }).setNegativeButton(R.string.close, null).show();
    }

    /** Si se cambio de pagina o capitulo a mano, la narracion continua desde la nueva posicion. */
    private void resyncSpeech() {
        if (!speechOn || speech == null || !speech.isReady() || content == null) {
            return;
        }
        boolean was = speech.isSpeaking() || autoPlayNext;
        autoPlayNext = false;
        beginSpeech(was);
    }

    private void showSpeechSettings() {
        if (speech == null) {
            return;
        }
        final boolean was = speech.isSpeaking();
        speech.pause();
        VoiceSettingsDialog.show(this, speech, settings, bookLanguage(), new Runnable() {
            @Override
            public void run() {
                if (!destroyed && speechOn && speech.isReady() && !speech.isSpeaking()) {
                    startNarrationIfWas(was);
                }
            }
        });
    }

    private void startNarrationIfWas(boolean was) {
        keepOriginal = false;
        beginSpeech(was);
    }

    // ---- ciclo de vida y teclas ----

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (content != null && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            int dir = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ? 1 : -1;
            if (focusOn && !speechOn) {
                focusMove(dir);
            } else if (dir > 0) {
                nextPage();
            } else {
                previousPage();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (content != null && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (!chromeVisible) {
            setChrome(true);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        autoHandler.removeCallbacks(focusKaraoke);
        setAuto(false);
        if (speech != null && speech.isSpeaking()) {
            speech.pause();
        }
        saveProgress();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (figures != null) {
            final com.smartreader.app.reader.FigureStore f = figures;
            figures = null;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    f.close();
                }
            }).start();
        }
        autoHandler.removeCallbacksAndMessages(null);
        karaoke.removeCallbacksAndMessages(null);
        if (activeTranslator != null) {
            activeTranslator.cancel();
        }
        if (translateDialog != null) {
            translateDialog.dismiss();
        }
        if (speech != null) {
            speech.shutdown();
            speech = null;
        }
        if (isFinishing()) {
            ContentLoader.forget();
        }
        super.onDestroy();
    }
}
