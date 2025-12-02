package com.railbit.railbitchat.activities;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.MembersManagementAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GroupMemberManagementActivity extends AppCompatActivity implements MembersManagementAdapter.OnMemberActionListener {

    private Long groupId;
    private String groupName;
    private RecyclerView recyclerView;
    private MembersManagementAdapter adapter;
    private List<User> members;

    private Button btnAddMembers;

    private TextView tvGroupName;

    private ApiService apiService;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_member_management);

        groupId = getIntent().getLongExtra("groupId", -1);
        groupName = getIntent().getStringExtra("groupName");

        recyclerView = findViewById(R.id.recyclerView);
        tvGroupName = findViewById(R.id.tvGroupName);
        btnAddMembers = findViewById(R.id.btnAddMembers);
        progressBar = findViewById(R.id.progressBar);

        long currentUserId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();

        tvGroupName.setText(groupName);
        members = new ArrayList<>();
        adapter = new MembersManagementAdapter(this, members, this,currentUserId);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        apiService = ApiClient.getApiService(this);

        loadGroupMembers();

        btnAddMembers.setOnClickListener(v -> {
            // Open ContactsActivity to add new members (handle intent result there)
            Toast.makeText(this, "Open contacts to add members", Toast.LENGTH_SHORT).show();
        });
    }
    private void showLoading(boolean isLoading) {
        progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
    }

    private void loadGroupMembers() {
        apiService.getGroupMembers(groupId).enqueue(new Callback<List<User>>() {
            @Override
            public void onResponse(Call<List<User>> call, Response<List<User>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    adapter.updateMembers(response.body());
                }
            }

            @Override
            public void onFailure(Call<List<User>> call, Throwable t) {
                Log.d("Management", t.getMessage());
                Toast.makeText(GroupMemberManagementActivity.this, "Failed to load members", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRemoveMember(User user) {
        showLoading(true);
        apiService.removeMember(groupId, user.getId()).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                showLoading(false);
                if (response.isSuccessful()) {
                    Toast.makeText(GroupMemberManagementActivity.this, "Member removed", Toast.LENGTH_SHORT).show();
                    loadGroupMembers();
                }else{
                    Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                showLoading(false);
                Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onMakeAdmin(User user) {
        showLoading(true);
        apiService.makeAdmin(groupId, user.getId()).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                showLoading(false);
                if (response.isSuccessful()) {
                    Toast.makeText(GroupMemberManagementActivity.this, "Admin added", Toast.LENGTH_SHORT).show();
                    loadGroupMembers();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                showLoading(false);
                Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRemoveAdmin(User user) {
        showLoading(true);
        apiService.removeAdmin(groupId, user.getId()).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                showLoading(false);
                if (response.isSuccessful()) {
                    Toast.makeText(GroupMemberManagementActivity.this, "Admin removed", Toast.LENGTH_SHORT).show();
                    loadGroupMembers();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                showLoading(false);
                Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
