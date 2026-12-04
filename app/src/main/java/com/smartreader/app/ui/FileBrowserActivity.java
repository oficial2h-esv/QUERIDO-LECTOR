package com.smartreader.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.security.FileValidator;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Explorador de archivos minimo para Android 4.2 (sin selector del sistema). Devuelve la ruta elegida. */
public class FileBrowserActivity extends BaseActivity {
    public static final String EXTRA_PATH = "path";
    /** Muestra solo archivos de idioma de OCR (.traineddata) en lugar de libros. */
    public static final String EXTRA_TRAINEDDATA = "traineddata";

    private boolean trainedData;

    private File current;
    private TextView pathView;
    private ListView list;
    private List<File> entries = new ArrayList<File>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_file_browser);
        trainedData = getIntent().getBooleanExtra(EXTRA_TRAINEDDATA, false);
        setupHeader(trainedData ? R.string.ocr_languages : R.string.screen_import_book, true);
        pathView = (TextView) findViewById(R.id.browser_path);
        list = (ListView) findViewById(R.id.browser_list);
        findViewById(R.id.browser_up).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                File parent = current.getParentFile();
                if (parent != null) {
                    show(parent);
                }
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                File f = entries.get(position);
                if (f.isDirectory()) {
                    show(f);
                } else {
                    Intent result = new Intent();
                    result.putExtra(EXTRA_PATH, f.getAbsolutePath());
                    setResult(RESULT_OK, result);
                    finish();
                }
            }
        });
        show(Environment.getExternalStorageDirectory());
    }

    private void show(File dir) {
        current = dir;
        pathView.setText(dir.getAbsolutePath());
        File[] children = dir.listFiles();
        entries = new ArrayList<File>();
        if (children != null) {
            for (File f : children) {
                if (!f.getName().startsWith(".")
                        && (f.isDirectory() || (trainedData
                        ? f.getName().endsWith(".traineddata")
                        : FileValidator.formatFromName(f.getName()) != null))) {
                    entries.add(f);
                }
            }
        }
        Collections.sort(entries, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        String[] names = new String[entries.size()];
        for (int i = 0; i < names.length; i++) {
            File f = entries.get(i);
            names[i] = f.isDirectory() ? f.getName() + "/" : f.getName();
        }
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, Arrays.asList(names)));
        findViewById(R.id.browser_empty).setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
