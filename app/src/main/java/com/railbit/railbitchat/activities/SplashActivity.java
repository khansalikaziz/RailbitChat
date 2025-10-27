package com.railbit.railbitchat.activities;


import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;

import com.railbit.railbitchat.R;
import com.railbit.railbitchat.utils.SharedPrefsManager;

public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY = 2000; // 2 seconds

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            checkUserSession();
        }, SPLASH_DELAY);
    }

    private void checkUserSession() {
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);

        if (prefsManager.isLoggedIn()) {
            // User is logged in, go to MainActivity
            startActivity(new Intent(this, MainActivity.class));
        } else {
            // User is not logged in, go to PhoneAuthActivity
            startActivity(new Intent(this, PhoneAuthActivity.class));
        }
        finish();
    }
}
