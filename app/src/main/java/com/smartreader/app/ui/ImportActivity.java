package com.smartreader.app.ui;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.TextView;

import com.smartreader.app.R;
import com.smartreader.app.library.BookImporter;
import com.smartreader.app.models.Book;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Importar libro. API 19+: selector del sistema (USB, tarjeta SD, descargas).
 * API 17-18: explorador de archivos propio (no existe el selector del sistema).
 */
public class ImportActivity extends BaseActivity {
    private static final int REQ_DOCUMENT = 1;
    private static final int REQ_FILE = 2;

    private TextView status;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_import);
        setupHeader(R.string.screen_import_book, true);
        status = (TextView) findViewById(R.id.import_status);
        findViewById(R.id.import_pick).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick();
            }
        });
    }

    private void pick() {
        if (busy) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 19) {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_DOCUMENT);
        } else {
            startActivityForResult(new Intent(this, FileBrowserActivity.class), REQ_FILE);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        if (requestCode == REQ_DOCUMENT && data.getData() != null) {
            startImport(data.getData(), null);
        } else if (requestCode == REQ_FILE && data.getStringExtra(FileBrowserActivity.EXTRA_PATH) != null) {
            startImport(null, new File(data.getStringExtra(FileBrowserActivity.EXTRA_PATH)));
        }
    }

    private void startImport(final Uri uri, final File file) {
        busy = true;
        status.setText(R.string.import_working);
        final BookImporter importer = new BookImporter(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                int errorRes = 0;
                Book imported = null;
                InputStream in = null;
                try {
                    String name;
                    long size;
                    if (uri != null) {
                        name = null;
                        size = -1;
                        Cursor c = getContentResolver().query(uri, null, null, null, null);
                        if (c != null) {
                            try {
                                if (c.moveToFirst()) {
                                    int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                                    int si = c.getColumnIndex(OpenableColumns.SIZE);
                                    name = ni >= 0 ? c.getString(ni) : null;
                                    size = si >= 0 && !c.isNull(si) ? c.getLong(si) : -1;
                                }
                            } finally {
                                c.close();
                            }
                        }
                        in = getContentResolver().openInputStream(uri);
                    } else {
                        name = file.getName();
                        size = file.length();
                        in = new FileInputStream(file);
                    }
                    if (in == null) {
                        throw new IOException("sin flujo de datos");
                    }
                    imported = importer.importBook(in, name, size);
                } catch (BookImporter.ImportException e) {
                    errorRes = e.messageRes;
                } catch (IOException e) {
                    errorRes = R.string.import_error;
                } catch (RuntimeException e) {
                    errorRes = R.string.import_error;
                } finally {
                    if (in != null) {
                        try {
                            in.close();
                        } catch (IOException ignored) {
                            // nada que hacer
                        }
                    }
                }
                final int err = errorRes;
                final Book ok = imported;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        if (isFinishing()) {
                            return;
                        }
                        if (ok != null) {
                            status.setText(getString(R.string.import_ok, ok.title));
                        } else {
                            status.setText(err);
                        }
                    }
                });
            }
        }).start();
    }
}
