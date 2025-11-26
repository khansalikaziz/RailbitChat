package com.railbit.railbitchat.activities;

import android.os.Bundle;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import de.hdodenhof.circleimageview.CircleImageView;

public class ProfileActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private CircleImageView ivProfile;
    private TextView tvName, tvPhone, tvEmail, tvAbout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        initViews();
        setupToolbar();
        loadUserData();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        ivProfile = findViewById(R.id.ivProfile);
        tvName = findViewById(R.id.tvName);
        tvPhone = findViewById(R.id.tvPhone);
        tvEmail = findViewById(R.id.tvEmail);
        tvAbout = findViewById(R.id.tvAbout);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Profile");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void loadUserData() {
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);

        tvName.setText(prefsManager.getUserName());
        tvPhone.setText(prefsManager.getUserPhone());
        tvEmail.setText(prefsManager.getUserEmail());
        tvAbout.setText("Hey there! I am using WhatsApp.");

        String profilePic = prefsManager.getUserProfile();

        if (profilePic != null && !profilePic.isEmpty()) {
            Glide.with(this)
                    .load(Constants.BASE_URL_ONE+profilePic)
                    .placeholder(R.drawable.ic_default_profile)
                    .into(ivProfile);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
