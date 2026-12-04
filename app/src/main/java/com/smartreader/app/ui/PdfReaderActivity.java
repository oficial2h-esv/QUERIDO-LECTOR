package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.InputType;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.library.BookFileProvider;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.Bookmark;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.models.ReadingProgress;
import com.smartreader.app.reader.PdfBook;
import com.smartreader.app.reader.PdfPageView;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.ReadingRepository;
import com.smartreader.app.settings.AppSettings;
import com.smartreader.app.settings.ThemeMode;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Lector de PDF con las paginas originales. Posicion = numero de pagina (se guarda como "capitulo"
 * en las tablas de progreso, marcadores y notas; el desplazamiento es 0).
 */
public class PdfReaderActivity extends BaseActivity {
    private static final int REQ_INDEX = 1;
    private static final float ZOOM_STEP = 2.5f;

    private BookRepository books;
    private ReadingRepository reading;
    private AppSettings settings;
    private Book book;
    private PdfBook pdf;

    private PdfPageView pageView;
    private TextView message;
    private TextView info;
    private SeekBar seek;
    private View top;
    private View bottom;
    private boolean chromeVisible = true;
    private boolean destroyed;
    private boolean restored;

    private int page;
    private float zoom = 1f;
    private int renderToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf_reader);
        restored = savedInstanceState != null;
        settings = AppSettings.get(this);
        books = new BookRepository(this, LocalUser.ID);
        reading = new ReadingRepository(this, LocalUser.ID);
        pageView = (PdfPageView) findViewById(R.id.reader_page);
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
        ((TextView) findViewById(R.id.reader_title)).setText(book.title);
        applyMode();
        wireControls();
        message.setText(R.string.reader_loading);
        new OpenTask().execute();
    }

    private void applyMode() {
        ThemeMode mode = settings.getReaderTheme();
        pageView.setMode(mode);
        int bg = mode == ThemeMode.DARK ? 0xFF0F1B2D : mode == ThemeMode.SEPIA ? 0xFFE9DEC3 : 0xFFE4E4E4;
        findViewById(R.id.reader_root).setBackgroundColor(bg);
        message.setTextColor(mode == ThemeMode.DARK ? 0xFFF5EFE0 : 0xFF333333);
    }

    private void wireControls() {
        findViewById(R.id.reader_back).setOnClickListener(click(false, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        }));
        findViewById(R.id.reader_btn_index).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent(PdfReaderActivity.this, ChapterIndexActivity.class);
                i.putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id);
                i.putExtra(ChapterIndexActivity.EXTRA_CURRENT, page);
                startActivityForResult(i, REQ_INDEX);
            }
        }));
        findViewById(R.id.reader_btn_bookmark).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                toggleBookmark();
            }
        }));
        findViewById(R.id.reader_btn_note).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                showNoteDialog();
            }
        }));
        findViewById(R.id.reader_btn_text).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                saveProgress();
                startActivity(new Intent(PdfReaderActivity.this, ReaderActivity.class)
                        .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id)
                        .putExtra(ReaderActivity.EXTRA_TEXT_MODE, true)
                        .putExtra(ReaderActivity.EXTRA_CHAPTER, page));
                finish();
            }
        }));
        findViewById(R.id.reader_btn_mode).setOnClickListener(click(false, new Runnable() {
            @Override
            public void run() {
                ThemeMode cur = settings.getReaderTheme();
                settings.setReaderTheme(cur == ThemeMode.LIGHT ? ThemeMode.DARK
                        : cur == ThemeMode.DARK ? ThemeMode.SEPIA : ThemeMode.LIGHT);
                applyMode();
            }
        }));
        findViewById(R.id.reader_btn_fullscreen).setOnClickListener(click(false, new Runnable() {
            @Override
            public void run() {
                setChrome(false);
            }
        }));
        findViewById(R.id.reader_prev_page).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                gotoPage(page - 1);
            }
        }));
        findViewById(R.id.reader_next_page).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                gotoPage(page + 1);
            }
        }));
        findViewById(R.id.reader_prev_chapter).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                gotoPage(page - 10);
            }
        }));
        findViewById(R.id.reader_next_chapter).setOnClickListener(click(true, new Runnable() {
            @Override
            public void run() {
                gotoPage(page + 10);
            }
        }));
        ((Button) findViewById(R.id.reader_prev_chapter)).setText(R.string.pdf_back_10);
        ((Button) findViewById(R.id.reader_next_chapter)).setText(R.string.pdf_forward_10);

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser && pdf != null) {
                    info.setText(getString(R.string.pdf_info, progress + 1, pdf.pageCount(),
                            percent(progress)));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                gotoPage(s.getProgress());
            }
        });

        final GestureDetector gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (pdf == null) {
                    return true;
                }
                float x = e.getX() / Math.max(1, pageView.getWidth());
                if (x < 0.2f) {
                    gotoPage(page - 1);
                } else if (x > 0.8f) {
                    gotoPage(page + 1);
                } else {
                    setChrome(!chromeVisible);
                }
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (pdf != null) {
                    zoom = zoom > 1f ? 1f : ZOOM_STEP;
                    render();
                }
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (pageView.isZoomedBeyondView()) {
                    pageView.panBy(-dx, -dy);
                    return true;
                }
                return false;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null || pdf == null || pageView.isZoomedBeyondView()) {
                    return false;
                }
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dx) > dp(80) && Math.abs(dx) > Math.abs(e2.getY() - e1.getY()) * 1.5f) {
                    gotoPage(dx < 0 ? page + 1 : page - 1);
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
                if ((r - l != or - ol || b - t != ob - ot) && pdf != null) {
                    render();
                }
            }
        });
    }

    private View.OnClickListener click(final boolean needsPdf, final Runnable action) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!needsPdf || pdf != null) {
                    action.run();
                }
            }
        };
    }

    // ---- apertura ----

    private final class OpenTask extends AsyncTask<Void, Void, Object> {
        @Override
        protected Object doInBackground(Void... params) {
            try {
                return PdfBook.open(PdfReaderActivity.this, new File(book.filePath));
            } catch (IOException e) {
                return e;
            } catch (Throwable t) {
                return new IOException(String.valueOf(t.getMessage()));
            }
        }

        @Override
        protected void onPostExecute(Object result) {
            if (destroyed) {
                if (result instanceof PdfBook) {
                    ((PdfBook) result).close();
                }
                return;
            }
            if (result instanceof PdfBook) {
                onOpened((PdfBook) result);
            } else {
                showFailure(((Exception) result).getMessage());
            }
        }
    }

    private void showFailure(String detail) {
        message.setText(getString(R.string.reader_error, detail));
        bottom.setVisibility(View.GONE);
        Button external = (Button) findViewById(R.id.reader_open_external);
        external.setVisibility(View.VISIBLE);
        external.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openExternally();
            }
        });
    }

    /** Respaldo para PDF que el motor no puede abrir (danados o con contrasena). */
    private void openExternally() {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(BookFileProvider.uriFor(new File(book.filePath).getName()), "application/pdf");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast(R.string.reader_no_external);
        }
    }

    private void onOpened(PdfBook opened) {
        pdf = opened;
        message.setVisibility(View.GONE);
        if (pdf.pageCount() <= 0) {
            showFailure("0");
            return;
        }
        if (book.pageCount != pdf.pageCount()) {
            book.pageCount = pdf.pageCount();
            books.update(book);
        }
        seek.setMax(Math.max(1, pdf.pageCount() - 1));
        int start = 0;
        Intent in = getIntent();
        if (in.hasExtra(ReaderActivity.EXTRA_CHAPTER) && !restored) {
            start = in.getIntExtra(ReaderActivity.EXTRA_CHAPTER, 0);
        } else {
            ReadingProgress p = reading.getProgress(book.id);
            if (p != null) {
                start = p.chapter;
            }
        }
        page = Math.max(0, Math.min(start, pdf.pageCount() - 1));
        render();
        saveProgress();
    }

    // ---- paginas ----

    private void gotoPage(int target) {
        if (pdf == null) {
            return;
        }
        int p = Math.max(0, Math.min(target, pdf.pageCount() - 1));
        if (p == page) {
            toast(target < 0 ? R.string.reader_start : R.string.reader_end);
            return;
        }
        page = p;
        zoom = 1f;
        render();
        saveProgress();
    }

    private void render() {
        if (pdf == null || pageView.getWidth() <= 0) {
            return;
        }
        final int token = ++renderToken;
        final int w = pageView.getWidth();
        final int h = pageView.getHeight();
        final int p = page;
        final float z = zoom;
        final PdfBook doc = pdf;
        updateInfo();
        new AsyncTask<Void, Void, Bitmap>() {
            @Override
            protected Bitmap doInBackground(Void... params) {
                try {
                    return token == renderToken ? doc.render(p, w, h, z) : null;
                } catch (OutOfMemoryError e) {
                    return null;
                }
            }

            @Override
            protected void onPostExecute(Bitmap bmp) {
                if (destroyed || token != renderToken) {
                    if (bmp != null) {
                        bmp.recycle();
                    }
                    return;
                }
                if (bmp != null) {
                    pageView.setBitmap(bmp);
                }
            }
        }.execute();
    }

    private int percent(int p) {
        return (int) ((p + 1) * 100L / Math.max(1, pdf.pageCount()));
    }

    private void updateInfo() {
        info.setText(getString(R.string.pdf_info, page + 1, pdf.pageCount(), percent(page)));
        seek.setProgress(page);
    }

    private void saveProgress() {
        if (pdf != null) {
            reading.saveProgress(book.id, page, 0, percent(page));
        }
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

    private void toggleBookmark() {
        Bookmark existing = reading.findBookmark(book.id, page, 0, 1);
        if (existing != null) {
            reading.deleteBookmark(existing.id);
            toast(R.string.reader_bookmark_removed);
        } else {
            reading.addBookmark(book.id, page, 0, getString(R.string.pdf_page, page + 1));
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
        final int notePage = page;
        b.setTitle(getString(R.string.reader_note_title) + " · " + getString(R.string.pdf_page, page + 1))
                .setView(input).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String t = input.getText().toString().trim();
                        if (t.length() > 0) {
                            reading.addNote(book.id, notePage, 0, getString(R.string.pdf_page, notePage + 1), t);
                            toast(R.string.reader_note_saved);
                        }
                    }
                }).show();
    }

    // ---- ciclo de vida ----

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_INDEX && resultCode == RESULT_OK && data != null && pdf != null) {
            gotoPage(data.getIntExtra(ReaderActivity.EXTRA_CHAPTER, page));
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (pdf != null && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            gotoPage(keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ? page + 1 : page - 1);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (pdf != null && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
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
        saveProgress();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        renderToken++;
        if (pdf != null) {
            pdf.close();
            pdf = null;
        }
        super.onDestroy();
    }
}
