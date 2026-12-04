package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.Bookmark;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.models.Note;
import com.smartreader.app.repositories.ReadingRepository;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Marcadores y notas de un libro (si se recibe book_id) o de toda la biblioteca personal. */
public class NotesBookmarksActivity extends BaseActivity {
    private ReadingRepository reading;
    private String bookId;
    private boolean showNotes;
    private ListRowAdapter adapter;
    private List<Bookmark> bookmarks = new ArrayList<Bookmark>();
    private List<Note> notes = new ArrayList<Note>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setupHeader(R.string.screen_notes_bookmarks, true);
        reading = new ReadingRepository(this, LocalUser.ID);
        bookId = getIntent().getStringExtra(BookDetailActivity.EXTRA_BOOK_ID);

        findViewById(R.id.list_tabs).setVisibility(View.VISIBLE);
        Button first = (Button) findViewById(R.id.list_tab_first);
        Button second = (Button) findViewById(R.id.list_tab_second);
        first.setText(R.string.nb_bookmarks);
        second.setText(R.string.nb_notes);
        first.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showNotes = false;
                reload();
            }
        });
        second.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showNotes = true;
                reload();
            }
        });

        adapter = new ListRowAdapter(this);
        ListView list = (ListView) findViewById(R.id.list_items);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (showNotes) {
                    open(notes.get(position).bookId, notes.get(position).chapter, notes.get(position).charOffset);
                } else {
                    open(bookmarks.get(position).bookId, bookmarks.get(position).chapter,
                            bookmarks.get(position).charOffset);
                }
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (showNotes) {
                    noteActions(notes.get(position));
                } else {
                    confirmDeleteBookmark(bookmarks.get(position));
                }
                return true;
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void open(String id, int chapter, int offset) {
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra(BookDetailActivity.EXTRA_BOOK_ID, id);
        i.putExtra(ReaderActivity.EXTRA_CHAPTER, chapter);
        i.putExtra(ReaderActivity.EXTRA_OFFSET, offset);
        startActivity(i);
    }

    private void reload() {
        bookmarks = reading.listBookmarks(bookId);
        notes = reading.listNotes(bookId);
        List<ListRowAdapter.Row> rows = new ArrayList<ListRowAdapter.Row>();
        if (showNotes) {
            for (Note n : notes) {
                rows.add(new ListRowAdapter.Row(n.text, detail(n.bookTitle, n.quote, n.updatedAt), false));
            }
        } else {
            for (Bookmark b : bookmarks) {
                rows.add(new ListRowAdapter.Row(b.label, detail(b.bookTitle, null, b.createdAt), false));
            }
        }
        adapter.setRows(rows);
        TextView empty = (TextView) findViewById(R.id.list_empty);
        empty.setText(showNotes ? R.string.nb_empty_notes : R.string.nb_empty_bookmarks);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String detail(String title, String quote, long time) {
        StringBuilder sb = new StringBuilder();
        if (bookId == null) {
            sb.append(title).append(" · ");
        }
        sb.append(DateFormat.getMediumDateFormat(this).format(new Date(time)));
        if (quote != null && quote.length() > 0) {
            sb.append("\n«").append(quote).append('»');
        }
        return sb.toString();
    }

    private void confirmDeleteBookmark(final Bookmark b) {
        new AlertDialog.Builder(this).setMessage(R.string.nb_delete_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        reading.deleteBookmark(b.id);
                        reload();
                    }
                }).show();
    }

    private void noteActions(final Note n) {
        new AlertDialog.Builder(this)
                .setItems(new String[]{getString(R.string.nb_edit), getString(R.string.delete)},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                if (which == 0) {
                                    editNote(n);
                                } else {
                                    reading.deleteNote(n.id);
                                    reload();
                                }
                            }
                        }).show();
    }

    private void editNote(final Note n) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        Context dc = b.getContext();
        final EditText input = new EditText(dc);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setText(n.text);
        b.setTitle(R.string.nb_edit).setView(input).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String t = input.getText().toString().trim();
                        if (t.length() > 0) {
                            reading.updateNoteText(n.id, t);
                            reload();
                        }
                    }
                }).show();
    }
}
