package com.smartreader.app.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.CategoryRepository;

import java.util.ArrayList;
import java.util.List;

/** Editor manual de la informacion del libro y de su categoria (mover libro). */
public class BookEditorActivity extends BaseActivity {
    private BookRepository books;
    private Book book;
    private EditText title, subtitle, author, authorBio, description, synopsis, year, language, languages,
            pages, chapters;
    private Spinner category;
    private List<CategoryOption> options;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_form);
        setupHeader(R.string.screen_book_editor, true);
        books = new BookRepository(this, LocalUser.ID);
        String id = getIntent().getStringExtra(BookDetailActivity.EXTRA_BOOK_ID);
        book = id == null ? null : books.getById(id);
        if (book == null) {
            finish();
            return;
        }
        LinearLayout form = (LinearLayout) findViewById(R.id.form_container);
        title = field(form, R.string.field_title, book.title, false, false);
        subtitle = field(form, R.string.field_subtitle, book.subtitle, false, false);
        author = field(form, R.string.field_author, book.author, false, false);
        authorBio = field(form, R.string.field_author_bio, book.authorBio, true, false);
        description = field(form, R.string.field_description, book.description, true, false);
        synopsis = field(form, R.string.field_synopsis, book.synopsis, true, false);

        addLabel(form, R.string.field_category);
        category = new Spinner(this);
        List<CategoryOption> leading = new ArrayList<CategoryOption>();
        leading.add(new CategoryOption(null, getString(R.string.lib_uncategorized)));
        options = CategoryOption.build(leading, new CategoryRepository(this, LocalUser.ID).listOrdered());
        ArrayAdapter<CategoryOption> adapter = new ArrayAdapter<CategoryOption>(
                this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        category.setAdapter(adapter);
        category.setSelection(CategoryOption.indexOf(options, book.categoryId));
        form.addView(category);

        year = field(form, R.string.field_year, book.year > 0 ? String.valueOf(book.year) : null, false, true);
        language = field(form, R.string.field_original_language, book.originalLanguage, false, false);
        languages = field(form, R.string.field_available_languages, book.availableLanguages, false, false);
        pages = field(form, R.string.field_pages, book.pageCount > 0 ? String.valueOf(book.pageCount) : null,
                false, true);
        chapters = field(form, R.string.field_chapters,
                book.chapterCount > 0 ? String.valueOf(book.chapterCount) : null, false, true);

        LinearLayout buttons = (LinearLayout) findViewById(R.id.form_buttons);
        Button save = new Button(this);
        save.setText(R.string.save);
        save.setTextSize(18);
        save.setLayoutParams(new LinearLayout.LayoutParams(0, dp(60), 1f));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        buttons.addView(save);
    }

    private void save() {
        String t = title.getText().toString().trim();
        if (t.length() == 0) {
            title.setError(getString(R.string.title_required));
            return;
        }
        book.title = t;
        book.subtitle = textOrNull(subtitle);
        book.author = textOrNull(author);
        book.authorBio = textOrNull(authorBio);
        book.description = textOrNull(description);
        book.synopsis = textOrNull(synopsis);
        book.categoryId = options.get(category.getSelectedItemPosition()).id;
        book.year = intOf(year, 9999);
        book.originalLanguage = textOrNull(language);
        book.availableLanguages = textOrNull(languages);
        book.pageCount = intOf(pages, 1000000);
        book.chapterCount = intOf(chapters, 100000);
        books.update(book);
        toast(R.string.saved);
        finish();
    }

    private static String textOrNull(EditText e) {
        String s = e.getText().toString().trim();
        return s.length() == 0 ? null : s;
    }

    private static int intOf(EditText e, int max) {
        try {
            int v = Integer.parseInt(e.getText().toString().trim());
            return v < 0 || v > max ? 0 : v;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void addLabel(LinearLayout form, int labelRes) {
        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(13);
        label.setTextColor(themeColor(R.attr.srTextSecondary));
        form.addView(label);
    }

    private EditText field(LinearLayout form, int labelRes, String value, boolean multiline, boolean number) {
        addLabel(form, labelRes);
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextSize(17);
        if (number) {
            e.setInputType(InputType.TYPE_CLASS_NUMBER);
        } else if (multiline) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(3);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setSingleLine(true);
        }
        form.addView(e);
        return e;
    }
}
