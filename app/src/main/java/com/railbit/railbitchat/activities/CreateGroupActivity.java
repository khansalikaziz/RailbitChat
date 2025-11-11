package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.GroupContactsAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.Group;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CreateGroupActivity extends AppCompatActivity implements GroupContactsAdapter.OnContactSelectListener {

    private static final int CONTACT_PERMISSION_REQUEST = 100;

    private EditText etGroupName;
    private Button btnCreateGroup;
    private RecyclerView rvContacts;
    private ProgressBar progressBar;

    private List<User> contacts;
    private List<User> selectedMembers;
    private GroupContactsAdapter contactsAdapter;
    private ApiService apiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        initViews();
        setupRecyclerView();
        checkContactsPermission();

        btnCreateGroup.setOnClickListener(v -> createGroup());
    }

    private void initViews() {
        etGroupName = findViewById(R.id.etGroupName);
        btnCreateGroup = findViewById(R.id.btnCreateGroup);
        rvContacts = findViewById(R.id.rvContacts);
        progressBar = findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(this);
        contacts = new ArrayList<>();
        selectedMembers = new ArrayList<>();
    }

    private void setupRecyclerView() {
        contactsAdapter = new GroupContactsAdapter(this, contacts, this);
        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        rvContacts.setAdapter(contactsAdapter);
    }

    private void checkContactsPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.READ_CONTACTS},
                    CONTACT_PERMISSION_REQUEST
            );
        } else {
            loadContactsFromDevice();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CONTACT_PERMISSION_REQUEST &&
                grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadContactsFromDevice();
        } else {
            Toast.makeText(this, "Permission required to show contacts", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadContactsFromDevice() {
        progressBar.setVisibility(View.VISIBLE);
        List<String> phoneNumbers = new ArrayList<>();

        Cursor cursor = getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                null, null, null, null
        );

        if (cursor != null) {
            while (cursor.moveToNext()) {
                int phoneIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
                if (phoneIndex != -1) {
                    String phone = cursor.getString(phoneIndex).replaceAll("[^0-9]", "");
                    if (phone.length() == 10) {
                        phone = "+91" + phone;
                    } else if (!phone.startsWith("+")) {
                        phone = "+" + phone;
                    }
                    if (!phoneNumbers.contains(phone)) {
                        phoneNumbers.add(phone);
                    }
                }
            }
            cursor.close();
        }

        if (phoneNumbers.isEmpty()) {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, "No contacts found on device", Toast.LENGTH_SHORT).show();
            return;
        }

        syncContactsWithServer(phoneNumbers);
    }

    private void syncContactsWithServer(List<String> phoneNumbers) {
        Long userId = SharedPrefsManager.getInstance(this).getUserId();

        apiService.syncContacts(userId, phoneNumbers).enqueue(new Callback<List<User>>() {
            @Override
            public void onResponse(Call<List<User>> call, Response<List<User>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    contacts.clear();
                    for (User user : response.body()) {
                        user.setSelected(false);
                        contacts.add(user);
                    }
                    contactsAdapter.notifyDataSetChanged();
                } else {
                    Toast.makeText(CreateGroupActivity.this, "No registered contacts found", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<User>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(CreateGroupActivity.this, "Failed to sync contacts", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void createGroup() {
        // ✅ Rebuild selected members before creating group
        selectedMembers.clear();
        for (User u : contacts) {
            if (u.getSelected() != null && u.getSelected()) {
                selectedMembers.add(u);
            }
        }

        String groupName = etGroupName.getText().toString().trim();
        if (groupName.isEmpty()) {
            etGroupName.setError("Please enter group name");
            etGroupName.requestFocus();
            return;
        }

        if (selectedMembers.isEmpty()) {
            Toast.makeText(this, "Please select at least one member", Toast.LENGTH_SHORT).show();
            return;
        }

        Group group = new Group();
        group.setName(groupName);
        group.setMembers(selectedMembers);

        Long creatorId = SharedPrefsManager.getInstance(this).getUserId();
        progressBar.setVisibility(View.VISIBLE);

        apiService.createGroup(group, creatorId).enqueue(new Callback<Group>() {
            @Override
            public void onResponse(Call<Group> call, Response<Group> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    Toast.makeText(CreateGroupActivity.this, "Group created successfully", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent();
                    intent.putExtra("groupId", response.body().getId());
                    setResult(Activity.RESULT_OK, intent);
                    finish();
                } else {
                    Toast.makeText(CreateGroupActivity.this, "Failed to create group", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Group> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(CreateGroupActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onContactSelected(User user, boolean isSelected) {
        if (isSelected) {
            if (!selectedMembers.contains(user)) selectedMembers.add(user);
        } else {
            selectedMembers.remove(user);
        }
    }
}
