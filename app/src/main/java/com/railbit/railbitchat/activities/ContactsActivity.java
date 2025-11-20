package com.railbit.railbitchat.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.util.Log;
import android.view.MenuItem;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;

import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.ContactsAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.Chat;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.PermissionUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ContactsActivity extends AppCompatActivity implements ContactsAdapter.OnContactClickListener {

    private Toolbar toolbar;
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private ContactsAdapter contactsAdapter;
    private List<User> contactList;
    private ApiService apiService;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contacts);

        initViews();
        setupToolbar();
        setupRecyclerView();
        checkPermissionsAndLoadContacts();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        recyclerView = findViewById(R.id.recyclerView);
        progressBar = findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(this);
        contactList = new ArrayList<>();
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Select Contact");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupRecyclerView() {
        contactsAdapter = new ContactsAdapter(this, contactList, this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(contactsAdapter);
    }

    private void checkPermissionsAndLoadContacts() {
        if (!PermissionUtils.checkContactsPermission(this)) {
            PermissionUtils.requestContactsPermission(this);
        } else {
            syncContacts();
        }
    }

    private void syncContacts() {
        progressBar.setVisibility(android.view.View.VISIBLE);

        List<String> phoneNumbers = getDeviceContacts();
        Long userId = SharedPrefsManager.getInstance(this).getUserId();

        apiService.syncContacts(userId, phoneNumbers).enqueue(new Callback<List<User>>() {
            @Override
            public void onResponse(Call<List<User>> call, Response<List<User>> response) {
                progressBar.setVisibility(android.view.View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    contactList.clear();
                    contactList.addAll(response.body());
                    contactsAdapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onFailure(Call<List<User>> call, Throwable t) {
                progressBar.setVisibility(android.view.View.GONE);
                Toast.makeText(ContactsActivity.this, "Failed to sync contacts", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private List<String> getDeviceContacts() {
        List<String> phoneNumbers = new ArrayList<>();

        Cursor cursor = getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                null, null, null, null
        );

        if (cursor != null) {
            while (cursor.moveToNext()) {
                int phoneIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
                if (phoneIndex != -1) {
                    String phone = cursor.getString(phoneIndex)
                            .replaceAll("[^0-9]", ""); // keep only digits

                    // Ensure country code (assuming India +91)
                    if (phone.length() == 10) {
                        phone = "+91" + phone;
                    } else if (!phone.startsWith("+")) {
                        phone = "+" + phone;
                    }

                    if (!phoneNumbers.contains(phone)) { // Avoid duplicates
                        phoneNumbers.add(phone);
                    }
                }
            }
            Log.d("Data", "Normalized Phones: " + phoneNumbers);

            cursor.close();
        }

        return phoneNumbers;
    }

    @Override
    public void onContactClick(User user) {
        Long currentUserId = SharedPrefsManager.getInstance(this).getUserId();

        apiService.createOrGetChat(currentUserId, user.getId()).enqueue(new Callback<Chat>() {
            @Override
            public void onResponse(Call<Chat> call, Response<Chat> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Chat chat = response.body();

                    Intent intent = new Intent(ContactsActivity.this, ChatActivity.class);
                    intent.putExtra("chatId", chat.getId());
                    intent.putExtra("userId", user.getId());
                    intent.putExtra("userName", user.getName());
                    intent.putExtra("userProfile", user.getProfilePicture());
                    intent.putExtra("isOnline", user.isOnline());
                    intent.putExtra("lastSeen", user.getLastSeen());
                    startActivity(intent);
                    finish();
                }
            }

            @Override
            public void onFailure(Call<Chat> call, Throwable t) {
                Toast.makeText(ContactsActivity.this, "Failed to create chat", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PermissionUtils.PERMISSION_REQUEST_CODE) {
            for (int i = 0; i < permissions.length; i++) {
                if (permissions[i].equals(Manifest.permission.READ_CONTACTS)) {
                    if (grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                        // Permission granted, now call syncContacts()
                        syncContacts();
                    } else {
                        // Permission denied
                        Toast.makeText(this, "Contacts permission is required to sync contacts", Toast.LENGTH_SHORT).show();
                    }
                    break; // no need to check further if permission is found
                }
            }
        }
    }


}
