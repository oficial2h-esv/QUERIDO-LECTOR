package com.smartreader.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;

import com.smartreader.app.R;
import com.smartreader.app.utils.LocaleHelper;

/** Splash local: no consulta red ni exige autenticacion. */
public class SplashActivity extends Activity {
    private static final long DELAY_MS = 1200;
    private final Handler handler = new Handler();
    private final Runnable goHome = new Runnable() {
        @Override
        public void run() {
            startActivity(new Intent(SplashActivity.this, HomeActivity.class));
            finish();
        }
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
    }

    @Override
    protected void onStart() {
        super.onStart();
        handler.postDelayed(goHome, DELAY_MS);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(goHome);
        super.onStop();
    }
}
