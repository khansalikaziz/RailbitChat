package com.railbit.railbitchat.activities;

import android.os.Bundle;
import android.widget.Button;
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
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GroupMemberManagementActivity extends AppCompatActivity implements MembersManagementAdapter.OnMemberActionListener {

    private Long groupId;
    private RecyclerView recyclerView;
    private MembersManagementAdapter adapter;
    private List<User> members;

    private Button btnAddMembers;

    private ApiService apiService;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_member_management);

        groupId = getIntent().getLongExtra("groupId", -1);

        recyclerView = findViewById(R.id.recyclerView);
        btnAddMembers = findViewById(R.id.btnAddMembers);

        members = new ArrayList<>();
        adapter = new MembersManagementAdapter(this, members, this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        apiService = ApiClient.getApiService(this);

        loadGroupMembers();

        btnAddMembers.setOnClickListener(v -> {
            // Open ContactsActivity to add new members (handle intent result there)
            Toast.makeText(this, "Open contacts to add members", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadGroupMembers() {
        apiService.getGroupMembers(groupId).enqueue(new Callback<List<User>>() {
            @Override
            public void onResponse(Call<List<User>> call, Response<List<User>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    members.clear();
                    members.addAll(response.body());
                    adapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onFailure(Call<List<User>> call, Throwable t) {
                Toast.makeText(GroupMemberManagementActivity.this, "Failed to load members", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRemoveMember(User user) {
        apiService.removeMember(groupId, user.getId()).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(GroupMemberManagementActivity.this, "Member removed", Toast.LENGTH_SHORT).show();
                    loadGroupMembers();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onMakeAdmin(User user) {
        apiService.makeAdmin(groupId, user.getId()).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(GroupMemberManagementActivity.this, "Admin added", Toast.LENGTH_SHORT).show();
                    loadGroupMembers();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRemoveAdmin(User user) {
        apiService.removeAdmin(groupId, user.getId()).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(GroupMemberManagementActivity.this, "Admin removed", Toast.LENGTH_SHORT).show();
                    loadGroupMembers();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(GroupMemberManagementActivity.this, "Action failed", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
