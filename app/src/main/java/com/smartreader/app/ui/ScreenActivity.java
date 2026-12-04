package com.smartreader.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import com.smartreader.app.R;

/** Marcador honesto para pantallas aun no implementadas: indica la fase prevista. */
public class ScreenActivity extends BaseActivity {
    public static final String EXTRA_SCREEN = "screen";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_screen);
        Screen screen;
        try {
            screen = Screen.valueOf(getIntent().getStringExtra(EXTRA_SCREEN));
        } catch (RuntimeException e) {
            finish();
            return;
        }
        setupHeader(screen.titleRes, true);
        ((TextView) findViewById(R.id.screen_status)).setText(getString(R.string.status_pending, screen.phase));
        ((TextView) findViewById(R.id.screen_message)).setText(getString(R.string.screen_pending_msg, screen.phase));
    }
}
