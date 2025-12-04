package com.railbit.railbitchat.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.AddMemberAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.Group;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.response.GroupDto;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddMemberActivity extends AppCompatActivity {

    private Long userId,groupId;
    private List<User> userList = new ArrayList<>();
    private ApiService apiService;
    private AddMemberAdapter adapter;
    private RecyclerView rvUsers;
    private EditText etSearch;

    private TextView tvGroupName;

    private String groupName="Group";

    private Button btnAddMembers;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_member);

        apiService = ApiClient.getApiService(this);
        userId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();
        if (getIntent() != null) {
            groupId = getIntent().getLongExtra("groupId", -1);
            groupName = getIntent().getStringExtra("groupName");
        }
        tvGroupName = findViewById(R.id.tvGroupName);
        tvGroupName.setText(groupName);
        btnAddMembers = findViewById(R.id.btnAddMembers);
        rvUsers = findViewById(R.id.rvUsers);
        etSearch = findViewById(R.id.etSearch);

        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AddMemberAdapter(userList,getApplicationContext());
        rvUsers.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                getNonGroupMember(s.toString());
            }

            @Override public void afterTextChanged(Editable s) { }
        });


        getNonGroupMember("");

        btnAddMembers.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submitSelectedMembers();
            }
        });
    }

    private void getNonGroupMember(String query) {
        apiService.getNonGroupMember(groupId, userId, query)
                .enqueue(new Callback<List<User>>() {
                    @Override
                    public void onResponse(Call<List<User>> call, Response<List<User>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            userList = response.body();
                            adapter.updateData(userList);
                        } else {
                            Toast.makeText(getApplicationContext(),
                                    "Failed to load user",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<List<User>> call, Throwable t) {
                        Log.d("Error", "Network error: " + t.getMessage());
                        Toast.makeText(getApplicationContext(),
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }




    private void submitSelectedMembers() {
        List<User> selected = adapter.getSelectedUsers();
        if (selected.isEmpty()) {
            Toast.makeText(this, "Select at least one user", Toast.LENGTH_SHORT).show();
            return;
        }

        List<Long> userIds = selected.stream()
                .map(User::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Log.d("API_REQUEST", "Sending userIds: " + userIds);

        // ✅ Let Retrofit handle JSON serialization automatically
        apiService.addMembers(groupId, userIds)
                .enqueue(new Callback<Group>() {
                    @Override
                    public void onResponse(Call<Group> call, Response<Group> response) {
                        Log.d("API_RESPONSE", "Status: " + response.code());
                        Log.d("API_RESPONSE", "Body: " + response.body());

                        if (response.isSuccessful()) {
                            getNonGroupMember("");
                            etSearch.setText("");
                            Toast.makeText(AddMemberActivity.this,
                                    "Added " + selected.size() + " members successfully",
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        } else {
                            Toast.makeText(AddMemberActivity.this,
                                    "Failed: " + response.code(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Group> call, Throwable t) {
                        Log.e("AddMember", "Network error", t);
                        Toast.makeText(AddMemberActivity.this,
                                "Network error adding members",
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }


}
