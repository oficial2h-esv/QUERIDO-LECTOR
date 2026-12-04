package com.smartreader.app.ui;

import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.reader.BookContent;
import com.smartreader.app.reader.ContentLoader;
import com.smartreader.app.reader.Labels;
import com.smartreader.app.reader.PdfBook;
import com.smartreader.app.repositories.BookRepository;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Indice interactivo de capitulos. Devuelve el capitulo elegido al lector o, si se abre solo, abre el lector. */
public class ChapterIndexActivity extends BaseActivity {
    public static final String EXTRA_CURRENT = "current";

    private Book book;
    private int current;
    private boolean destroyed;
    private TextView empty;
    private ListRowAdapter adapter;
    /** Pagina de destino de cada fila cuando el libro es un PDF. */
    private final List<Integer> pdfPages = new ArrayList<Integer>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setupHeader(R.string.screen_chapter_index, true);
        empty = (TextView) findViewById(R.id.list_empty);
        String id = getIntent().getStringExtra(BookDetailActivity.EXTRA_BOOK_ID);
        book = id == null ? null : new BookRepository(this, LocalUser.ID).getById(id);
        if (book == null) {
            finish();
            return;
        }
        current = getIntent().getIntExtra(EXTRA_CURRENT, -1);
        adapter = new ListRowAdapter(this);
        ListView list = (ListView) findViewById(R.id.list_items);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long itemId) {
                choose(position);
            }
        });
        empty.setVisibility(View.VISIBLE);
        empty.setText(R.string.reader_loading);
        if (Book.FORMAT_PDF.equals(book.format)) {
            new PdfLoadTask().execute();
        } else {
            new LoadTask().execute();
        }
    }

    private void choose(int row) {
        int chapter = Book.FORMAT_PDF.equals(book.format) ? pdfPages.get(row) : row;
        if (getCallingActivity() != null) {
            Intent result = new Intent();
            result.putExtra(ReaderActivity.EXTRA_CHAPTER, chapter);
            setResult(RESULT_OK, result);
        } else {
            Intent i = new Intent(this, ReaderActivity.class);
            i.putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id);
            i.putExtra(ReaderActivity.EXTRA_CHAPTER, chapter);
            i.putExtra(ReaderActivity.EXTRA_OFFSET, 0);
            startActivity(i);
        }
        finish();
    }

    /** Indice de un PDF: sus marcadores internos o, si no tiene, la lista de paginas. */
    private final class PdfLoadTask extends AsyncTask<Void, Void, Object> {
        @Override
        protected Object doInBackground(Void... params) {
            PdfBook pdf = null;
            try {
                pdf = PdfBook.open(ChapterIndexActivity.this, new File(book.filePath));
                List<ListRowAdapter.Row> rows = new ArrayList<ListRowAdapter.Row>();
                pdfPages.clear();
                for (PdfBook.OutlineEntry e : pdf.outline()) {
                    StringBuilder indent = new StringBuilder();
                    for (int i = 0; i < e.level; i++) {
                        indent.append("    ");
                    }
                    rows.add(new ListRowAdapter.Row(indent + e.title,
                            getString(R.string.pdf_page, e.page + 1), false));
                    pdfPages.add(e.page);
                }
                if (rows.isEmpty()) {
                    for (int p = 0; p < pdf.pageCount(); p++) {
                        rows.add(new ListRowAdapter.Row(getString(R.string.pdf_page, p + 1), null, p == current));
                        pdfPages.add(p);
                    }
                }
                return rows;
            } catch (Exception e) {
                return e;
            } finally {
                if (pdf != null) {
                    pdf.close();
                }
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void onPostExecute(Object result) {
            if (destroyed) {
                return;
            }
            if (result instanceof Exception) {
                empty.setText(getString(R.string.reader_error, ((Exception) result).getMessage()));
                return;
            }
            empty.setVisibility(View.GONE);
            adapter.setRows((List<ListRowAdapter.Row>) result);
            if (current >= 0 && pdfPages.size() == ((List<?>) result).size()) {
                int pos = pdfPages.indexOf(current);
                ((ListView) findViewById(R.id.list_items)).setSelection(Math.max(0, pos));
            }
        }
    }

    private final class LoadTask extends AsyncTask<Void, Void, Object> {
        @Override
        protected Object doInBackground(Void... params) {
            try {
                return ContentLoader.load(ChapterIndexActivity.this, book, new Labels(getString(R.string.reader_front),
                        getString(R.string.reader_part)));
            } catch (Exception e) {
                return e;
            }
        }

        @Override
        protected void onPostExecute(Object result) {
            if (destroyed) {
                return;
            }
            if (!(result instanceof BookContent)) {
                empty.setText(result instanceof ContentLoader.UnsupportedFormatException
                        ? getString(R.string.reader_unsupported, book.format)
                        : getString(R.string.reader_error, ((Exception) result).getMessage()));
                return;
            }
            BookContent content = (BookContent) result;
            empty.setVisibility(View.GONE);
            List<ListRowAdapter.Row> rows = new ArrayList<ListRowAdapter.Row>();
            for (int i = 0; i < content.chapters.size(); i++) {
                rows.add(new ListRowAdapter.Row((i + 1) + ". " + content.chapters.get(i).title,
                        i == current ? getString(R.string.chapters_current) : null, i == current));
            }
            adapter.setRows(rows);
            ((ListView) findViewById(R.id.list_items)).setSelection(Math.max(0, current));
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        super.onDestroy();
    }
}
