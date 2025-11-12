package com.railbit.railbitchat.activities;


import android.Manifest;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.ViewPagerAdapter;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.services.SignalingForegroundService;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.webrtc.SignalingClient;
import com.railbit.railbitchat.webrtc.WebRTCManager;

public class MainActivity extends AppCompatActivity {

    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private Toolbar toolbar;
    private ViewPagerAdapter viewPagerAdapter;
    private static final int NOTIFICATION_PERMISSION_CODE = 100;

    private final String[] tabTitles = {"CHATS", "STATUS", "CALLS"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupToolbar();
        setupViewPager();

        Long currentUserId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();

        if (!isServiceRunning(SignalingForegroundService.class)) {
            Intent serviceIntent = new Intent(this, SignalingForegroundService.class);
            serviceIntent.putExtra("USER_ID", currentUserId);

            ContextCompat.startForegroundService(this, serviceIntent);
            Log.d("TAG", "✅ Started SignalingForegroundService");
        } else {
            Log.d("TAG", "✅ SignalingForegroundService already running");
        }

        checkNotificationPermission();
        observeSignalingState();
        connectWebSocket();
    }

    private void updateConnectionUI(boolean connected) {
        if (connected) {
            Toast.makeText(getApplicationContext(),"● Online (User )",Toast.LENGTH_LONG).show();
        } else {;
            Toast.makeText(getApplicationContext(),"● Offline (User )",Toast.LENGTH_LONG).show();
            SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
            if (signalingClient != null) {
                boolean isConnected = signalingClient.isConnected();
                Log.d("TAG", "Signaling state: " + (isConnected ? "Connected" : "Disconnected"));
                runOnUiThread(() -> updateConnectionUI(isConnected));
            } else {
                Log.w("TAG", "SignalingClient not ready yet");
//                updateConnectionUI(false);
            }

        }
    }
    private void observeSignalingState() {
        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
        if (signalingClient != null) {
            boolean isConnected = signalingClient.isConnected();
            Log.d("TAG", "Signaling state: " + (isConnected ? "Connected" : "Disconnected"));
            runOnUiThread(() -> updateConnectionUI(isConnected));
        } else {
            Log.w("TAG", "SignalingClient not ready yet");
            updateConnectionUI(false);
        }
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        NOTIFICATION_PERMISSION_CODE);
            }
        }
    }
    private boolean isServiceRunning(Class<?> serviceClass) {
        ActivityManager manager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;

        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (serviceClass.getName().equals(service.service.getClassName())) {
                return true;
            }
        }
        return false;
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tabLayout = findViewById(R.id.tabLayout);
        viewPager = findViewById(R.id.viewPager);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("WhatsApp");
        }
    }

    private void setupViewPager() {
        viewPagerAdapter = new ViewPagerAdapter(this);
        viewPager.setAdapter(viewPagerAdapter);

        new TabLayoutMediator(tabLayout, viewPager,
                (tab, position) -> tab.setText(tabTitles[position])
        ).attach();

        // Set default tab to Chats
        viewPager.setCurrentItem(0);
    }

    private void connectWebSocket() {
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);
        String token = prefsManager.getToken();

        if (token != null && !token.isEmpty()) {
            WebSocketClient.getInstance().connect(token);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_new_group) {
            startActivityForResult(new Intent(this, CreateGroupActivity.class), 100);

            return true;
        }else if (id == R.id.action_new_chat) {
            // Open contacts activity
            startActivity(new Intent(this, ContactsActivity.class));
            return true;
        } else if (id == R.id.action_settings) {
            // Open settings
            Toast.makeText(this, "Settings", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.action_profile) {
            // Open profile
            startActivity(new Intent(this, ProfileActivity.class));
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        WebSocketClient.getInstance().disconnect();
    }

}
