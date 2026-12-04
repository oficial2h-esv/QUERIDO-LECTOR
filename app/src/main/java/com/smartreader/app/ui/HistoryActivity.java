package com.smartreader.app.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.models.ReadingProgress;
import com.smartreader.app.repositories.ReadingRepository;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Historial de lectura: libros abiertos, del mas reciente al mas antiguo. */
public class HistoryActivity extends BaseActivity {
    private ReadingRepository reading;
    private ListRowAdapter adapter;
    private List<ReadingProgress> items = new ArrayList<ReadingProgress>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setupHeader(R.string.screen_history, true);
        reading = new ReadingRepository(this, LocalUser.ID);
        adapter = new ListRowAdapter(this);
        ListView list = (ListView) findViewById(R.id.list_items);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Intent i = new Intent(HistoryActivity.this, ReaderActivity.class);
                i.putExtra(BookDetailActivity.EXTRA_BOOK_ID, items.get(position).bookId);
                startActivity(i);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, final int position, long id) {
                new AlertDialog.Builder(HistoryActivity.this)
                        .setItems(new String[]{getString(R.string.history_remove)},
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int which) {
                                        reading.deleteProgress(items.get(position).bookId);
                                        reload();
                                    }
                                }).show();
                return true;
            }
        });
        TextView empty = (TextView) findViewById(R.id.list_empty);
        empty.setText(R.string.history_empty);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        items = reading.history();
        List<ListRowAdapter.Row> rows = new ArrayList<ListRowAdapter.Row>();
        for (ReadingProgress p : items) {
            String date = DateFormat.getMediumDateFormat(this).format(new Date(p.updatedAt));
            String info = getString(R.string.history_item, p.chapter + 1, p.percent, date);
            if (p.lastLine != null && p.lastLine.length() > 0) {
                info += "\n\u201c" + p.lastLine + "\u201d";
            }
            rows.add(new ListRowAdapter.Row(p.bookTitle, info, false));
        }
        adapter.setRows(rows);
        findViewById(R.id.list_empty).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
