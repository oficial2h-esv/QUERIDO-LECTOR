package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.Formatter;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.Category;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.repositories.BookRepository;
import com.smartreader.app.repositories.CategoryRepository;

import java.util.ArrayList;
import java.util.List;

/** Biblioteca personal: lista de libros locales filtrable por categoria. */
public class PersonalLibraryActivity extends BaseActivity {
    private BookRepository books;
    private CategoryRepository categories;
    private Spinner spinner;
    private ListView list;
    private View empty;
    private View deleteCategory;
    private List<CategoryOption> options = new ArrayList<CategoryOption>();
    private String selectedFilter = BookRepository.FILTER_ALL;
    private boolean spinnerReady;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_library);
        setupHeader(R.string.screen_personal_library, true);
        books = new BookRepository(this, LocalUser.ID);
        categories = new CategoryRepository(this, LocalUser.ID);
        spinner = (Spinner) findViewById(R.id.library_category_spinner);
        list = (ListView) findViewById(R.id.library_list);
        empty = findViewById(R.id.library_empty);
        deleteCategory = findViewById(R.id.library_delete_category);

        findViewById(R.id.library_add).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(PersonalLibraryActivity.this, ImportActivity.class));
            }
        });
        findViewById(R.id.library_new_category).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showNewCategoryDialog();
            }
        });
        deleteCategory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDeleteCategory();
            }
        });
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!spinnerReady) {
                    return;
                }
                selectedFilter = options.get(position).id;
                refreshList();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Book b = (Book) parent.getItemAtPosition(position);
                Intent i = new Intent(PersonalLibraryActivity.this, BookDetailActivity.class);
                i.putExtra(BookDetailActivity.EXTRA_BOOK_ID, b.id);
                startActivity(i);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshSpinner();
        refreshList();
    }

    private void refreshSpinner() {
        spinnerReady = false;
        List<CategoryOption> leading = new ArrayList<CategoryOption>();
        leading.add(new CategoryOption(BookRepository.FILTER_ALL, getString(R.string.lib_all_categories)));
        leading.add(new CategoryOption(BookRepository.FILTER_UNCATEGORIZED, getString(R.string.lib_uncategorized)));
        options = CategoryOption.build(leading, categories.listOrdered());
        ArrayAdapter<CategoryOption> adapter = new ArrayAdapter<CategoryOption>(
                this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        int index = CategoryOption.indexOf(options, selectedFilter);
        if (index == 0 && selectedFilter != null) {
            selectedFilter = BookRepository.FILTER_ALL; // la categoria ya no existe
        }
        spinner.setSelection(index);
        spinnerReady = true;
        deleteCategory.setVisibility(selectedFilter != null && selectedFilter.length() > 0
                ? View.VISIBLE : View.GONE);
    }

    private void refreshList() {
        List<Book> items = books.list(selectedFilter);
        list.setAdapter(new BookAdapter(items));
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        deleteCategory.setVisibility(selectedFilter != null && selectedFilter.length() > 0
                ? View.VISIBLE : View.GONE);
    }

    private void showNewCategoryDialog() {
        final EditText name = new EditText(this);
        name.setHint(R.string.lib_category_name);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setSingleLine(true);

        final Spinner parent = new Spinner(this);
        List<CategoryOption> leading = new ArrayList<CategoryOption>();
        leading.add(new CategoryOption(null, getString(R.string.lib_no_parent)));
        final List<CategoryOption> parents = new ArrayList<CategoryOption>(leading);
        for (Category c : categories.listOrdered()) {
            if (c.parentId == null) {
                parents.add(new CategoryOption(c.id, c.name));
            }
        }
        parent.setAdapter(new ArrayAdapter<CategoryOption>(
                this, android.R.layout.simple_spinner_dropdown_item, parents));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(name);
        box.addView(parent);

        new AlertDialog.Builder(this)
                .setTitle(R.string.lib_new_category)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String n = name.getText().toString().trim();
                        if (n.length() == 0) {
                            return;
                        }
                        CategoryOption p = parents.get(parent.getSelectedItemPosition());
                        categories.create(n, p.id);
                        refreshSpinner();
                    }
                }).show();
    }

    private void confirmDeleteCategory() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.lib_delete_category_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        categories.delete(selectedFilter);
                        selectedFilter = BookRepository.FILTER_ALL;
                        refreshSpinner();
                        refreshList();
                    }
                }).show();
    }

    private final class BookAdapter extends ArrayAdapter<Book> {
        BookAdapter(List<Book> items) {
            super(PersonalLibraryActivity.this, 0, items);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Book b = getItem(position);
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(14), dp(10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(themeColor(R.attr.srSurface));
            bg.setCornerRadius(dp(12));
            bg.setStroke(dp(1), themeColor(R.attr.srAccent));
            row.setBackgroundDrawable(bg);

            ImageView cover = new ImageView(getContext());
            cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
            cover.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(90)));
            row.addView(cover);
            CoverLoader.load(getContext(), b, cover);

            LinearLayout texts = new LinearLayout(getContext());
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(12);
            texts.setLayoutParams(tlp);
            row.addView(texts);

            TextView title = new TextView(getContext());
            title.setText(b.title);
            title.setTextSize(18);
            title.setTypeface(null, Typeface.BOLD);
            title.setTextColor(themeColor(R.attr.srTextPrimary));
            texts.addView(title);

            String author = b.author == null ? getString(R.string.unknown) : b.author;
            TextView sub = new TextView(getContext());
            sub.setText(author + " · " + b.format + " · " + Formatter.formatFileSize(getContext(), b.fileSize));
            sub.setTextSize(14);
            sub.setTextColor(themeColor(R.attr.srTextSecondary));
            texts.addView(sub);
            return row;
        }
    }
}
