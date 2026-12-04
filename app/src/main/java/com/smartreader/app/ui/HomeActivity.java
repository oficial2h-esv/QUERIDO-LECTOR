package com.smartreader.app.ui;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.smartreader.app.R;

/** Inicio: cuadricula adaptable (2 a 4 columnas) con acceso a las pantallas. */
public class HomeActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        setupHeader(R.string.app_name, false);
        buildGrid();
    }

    private void buildGrid() {
        GridLayout grid = (GridLayout) findViewById(R.id.home_grid);
        int columns = getResources().getInteger(R.integer.home_columns);
        grid.setColumnCount(columns);
        int margin = dp(6);
        for (final Screen screen : Screen.values()) {
            if (screen == Screen.SPLASH || screen == Screen.HOME
                    || screen == Screen.BOOK_DETAIL || screen == Screen.BOOK_EDITOR) {
                continue; // se abren desde un libro concreto de la biblioteca
            }
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setPadding(dp(14), dp(12), dp(14), dp(12));
            tile.setMinimumHeight(dp(96));
            tile.setBackgroundDrawable(tileBackground());
            tile.setClickable(true);

            TextView title = new TextView(this);
            title.setText(screen.titleRes);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            title.setTextColor(themeColor(R.attr.srTextPrimary));
            tile.addView(title);

            if (!screen.implemented) {
                TextView status = new TextView(this);
                status.setText(getString(R.string.status_pending, screen.phase));
                status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                status.setTextColor(themeColor(R.attr.srTextSecondary));
                tile.addView(status);
            }

            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(screen);
                }
            });

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.setMargins(margin, margin, margin, margin);
            grid.addView(tile, lp);
        }
    }

    private void open(Screen screen) {
        Intent intent;
        if (screen == Screen.SETTINGS) {
            intent = new Intent(this, SettingsActivity.class);
        } else if (screen == Screen.PERSONAL_LIBRARY) {
            intent = new Intent(this, PersonalLibraryActivity.class);
        } else if (screen == Screen.IMPORT_BOOK) {
            intent = new Intent(this, ImportActivity.class);
        } else {
            intent = new Intent(this, ScreenActivity.class);
            intent.putExtra(ScreenActivity.EXTRA_SCREEN, screen.name());
        }
        startActivity(intent);
    }

    private GradientDrawable tileBackground() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(themeColor(R.attr.srSurface));
        d.setCornerRadius(dp(12));
        d.setStroke(dp(1), themeColor(R.attr.srAccent));
        return d;
    }

}
