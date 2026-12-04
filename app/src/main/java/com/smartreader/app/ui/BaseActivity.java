package com.smartreader.app.ui;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.smartreader.app.R;
import com.smartreader.app.settings.AppSettings;
import com.smartreader.app.utils.LocaleHelper;

/** Aplica tema e idioma elegidos antes de crear la vista. */
public abstract class BaseActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(AppSettings.get(this).getTheme().styleRes);
        super.onCreate(savedInstanceState);
    }

    protected int themeColor(int attr) {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    protected int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    protected void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_LONG).show();
    }

    /** Configura la cabecera comun (view_header). */
    protected void setupHeader(int titleRes, boolean showBack) {
        ((TextView) findViewById(R.id.header_title)).setText(titleRes);
        ((TextView) findViewById(R.id.header_version)).setText("v" + versionName());
        View back = findViewById(R.id.header_back);
        back.setVisibility(showBack ? View.VISIBLE : View.GONE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    /** Version instalada, para saber de un vistazo si la app se actualizo. */
    protected String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }
}
