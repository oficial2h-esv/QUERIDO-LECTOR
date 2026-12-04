package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.Category;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.CategoryRepository;

import java.util.Date;

/** Ficha del libro: todos los datos de la especificacion, con editar y eliminar. */
public class BookDetailActivity extends BaseActivity {
    public static final String EXTRA_BOOK_ID = "book_id";

    private BookRepository books;
    private String bookId;
    private LinearLayout container;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_form);
        setupHeader(R.string.screen_book_detail, true);
        books = new BookRepository(this, LocalUser.ID);
        bookId = getIntent().getStringExtra(EXTRA_BOOK_ID);
        container = (LinearLayout) findViewById(R.id.form_container);
    }

    @Override
    protected void onResume() {
        super.onResume();
        final Book b = bookId == null ? null : books.getById(bookId);
        if (b == null) {
            finish();
            return;
        }
        container.removeAllViews();
        ImageView cover = new ImageView(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(170), dp(240));
        clp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        clp.bottomMargin = dp(12);
        cover.setLayoutParams(clp);
        cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        container.addView(cover);
        CoverLoader.load(this, b, cover);
        addTitle(b.title);
        container.addView(wideButton(R.string.read_book, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(BookDetailActivity.this, ReaderActivity.class);
                i.putExtra(EXTRA_BOOK_ID, b.id);
                startActivity(i);
            }
        }));
        container.addView(wideButton(R.string.book_notes, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(BookDetailActivity.this, NotesBookmarksActivity.class);
                i.putExtra(EXTRA_BOOK_ID, b.id);
                startActivity(i);
            }
        }));
        addRow(R.string.field_subtitle, b.subtitle);
        addRow(R.string.field_author, b.author);
        addRow(R.string.field_author_bio, b.authorBio);
        addRow(R.string.field_description, b.description);
        addRow(R.string.field_synopsis, b.synopsis);
        addRow(R.string.field_category, categoryName(b.categoryId));
        addRow(R.string.field_year, b.year > 0 ? String.valueOf(b.year) : null);
        addRow(R.string.field_original_language, b.originalLanguage);
        addRow(R.string.field_available_languages, b.availableLanguages);
        addRow(R.string.field_pages, b.pageCount > 0 ? String.valueOf(b.pageCount) : null);
        addRow(R.string.field_chapters, b.chapterCount > 0 ? String.valueOf(b.chapterCount) : null);
        addRow(R.string.field_format, b.format);
        addRow(R.string.field_size, Formatter.formatFileSize(this, b.fileSize));
        addRow(R.string.field_status, getString(R.string.status_private));
        addRow(R.string.field_added_by, getString(R.string.added_by_local));
        addRow(R.string.field_created, DateFormat.getMediumDateFormat(this).format(new Date(b.createdAt)));

        LinearLayout buttons = (LinearLayout) findViewById(R.id.form_buttons);
        buttons.removeAllViews();
        buttons.addView(button(R.string.edit, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(BookDetailActivity.this, BookEditorActivity.class);
                i.putExtra(EXTRA_BOOK_ID, b.id);
                startActivity(i);
            }
        }));
        buttons.addView(button(R.string.delete, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(b);
            }
        }));
    }

    private String categoryName(String id) {
        if (id == null) {
            return null;
        }
        for (Category c : new CategoryRepository(this, LocalUser.ID).listOrdered()) {
            if (c.id.equals(id)) {
                return c.name;
            }
        }
        return null;
    }

    private void confirmDelete(final Book b) {
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.delete_confirm, b.title))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        books.delete(b);
                        finish();
                    }
                }).show();
    }

    private Button button(int textRes, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(textRes);
        btn.setTextSize(18);
        btn.setOnClickListener(l);
        btn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(60), 1f));
        return btn;
    }

    private Button wideButton(int textRes, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(textRes);
        btn.setTextSize(18);
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(60));
        lp.bottomMargin = dp(8);
        btn.setLayoutParams(lp);
        return btn;
    }

    private void addTitle(String title) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(24);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(themeColor(R.attr.srAccent));
        t.setPadding(0, 0, 0, dp(12));
        container.addView(t);
    }

    private void addRow(int labelRes, String value) {
        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(13);
        label.setTextColor(themeColor(R.attr.srTextSecondary));
        container.addView(label);
        TextView v = new TextView(this);
        v.setText(value == null || value.length() == 0 ? getString(R.string.unknown) : value);
        v.setTextSize(17);
        v.setTextColor(themeColor(R.attr.srTextPrimary));
        v.setPadding(0, 0, 0, dp(10));
        container.addView(v);
    }
}
