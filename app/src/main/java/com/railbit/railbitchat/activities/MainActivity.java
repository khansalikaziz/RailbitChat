package com.railbit.railbitchat.activities;


import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.ViewPagerAdapter;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.utils.SharedPrefsManager;

public class MainActivity extends AppCompatActivity {

    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private Toolbar toolbar;
    private ViewPagerAdapter viewPagerAdapter;

    private final String[] tabTitles = {"CHATS", "STATUS", "CALLS"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupToolbar();
        setupViewPager();
        connectWebSocket();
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
            // Open new group activity
            Toast.makeText(this, "New Group", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.action_new_chat) {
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
