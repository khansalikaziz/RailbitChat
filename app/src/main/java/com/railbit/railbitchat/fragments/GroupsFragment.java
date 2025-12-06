package com.railbit.railbitchat.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.CreateGroupActivity;
import com.railbit.railbitchat.activities.GroupChatActivity;
import com.railbit.railbitchat.adapters.GroupsAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.response.GroupDto;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GroupsFragment extends Fragment {

    // Views
    private RecyclerView recyclerView;
    private LinearLayout groupsContainer;
    private ProgressBar progressBar;
    private FloatingActionButton fabNewGroup;
    private TextView tvEmptyGroups;

    // Data and state
    private GroupsAdapter groupsAdapter;
    private List<GroupDto> groupList;
    private ApiService apiService;
    private Long currentUserId;

    private Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    private Runnable autoRefreshRunnable;
    private static final long REFRESH_INTERVAL = 4000L;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_groups, container, false);
        initViews(view);
        setupViews();
        setupAutoRefresh();
        loadGroups();
        return view;
    }

    private void initViews(View view) {
        progressBar = view.findViewById(R.id.progressBar);
        fabNewGroup = view.findViewById(R.id.fabNewGroup);

        groupsContainer = view.findViewById(R.id.groupsContainer);
        recyclerView = view.findViewById(R.id.recyclerView);

        // Empty groups text view
        tvEmptyGroups = new TextView(requireContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.gravity = android.view.Gravity.CENTER;
        tvEmptyGroups.setLayoutParams(params);
        tvEmptyGroups.setText("No Groups Yet");
        tvEmptyGroups.setTextColor(getResources().getColor(R.color.text_secondary, null));
        tvEmptyGroups.setTextSize(16);
        tvEmptyGroups.setVisibility(View.GONE);
        groupsContainer.addView(tvEmptyGroups);

        apiService = ApiClient.getApiService(requireContext());
        groupList = new ArrayList<>();
        currentUserId = SharedPrefsManager.getInstance(requireContext()).getUserId();
    }

    private void setupViews() {
        groupsAdapter = new GroupsAdapter(requireContext(), groupList, new GroupsAdapter.OnGroupClickListener() {
            @Override
            public void onGroupClick(GroupDto group) {
                // Mark messages as read
//                apiService.markGroupMessagesRead(group.getId(), currentUserId)
//                        .enqueue(new Callback<Void>() {
//                            @Override
//                            public void onResponse(Call<Void> call, Response<Void> response) {
//                                // On success, update group unreadCount to 0
//                                group.setUnreadCount(0);
//                            }
//
//                            @Override
//                            public void onFailure(Call<Void> call, Throwable t) {
//                                // Handle failure
//                            }
//                        });

                openGroupChatActivity(group);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(groupsAdapter);
        recyclerView.setHasFixedSize(true);
        recyclerView.setItemViewCacheSize(20);
        recyclerView.setDrawingCacheEnabled(true);
        recyclerView.setDrawingCacheQuality(View.DRAWING_CACHE_QUALITY_HIGH);

        // Setup FAB
        fabNewGroup.setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), CreateGroupActivity.class));
        });
    }

    private void setupAutoRefresh() {
        autoRefreshRunnable = new Runnable() {
            @Override
            public void run() {
                if (isAdded() && !isDetached()) {
                    loadGroups();
                    autoRefreshHandler.postDelayed(this, REFRESH_INTERVAL);
                }
            }
        };
    }

    private void loadGroups() {
        if (currentUserId == null) {
            showEmptyGroups();
            return;
        }

//        progressBar.setVisibility(View.VISIBLE);

        apiService.getUserGroups(currentUserId).enqueue(new Callback<List<GroupDto>>() {
            @Override
            public void onResponse(Call<List<GroupDto>> call, Response<List<GroupDto>> response) {
//                progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    groupList.clear();
                    groupList.addAll(response.body());
                    groupsAdapter.updateGroupList(groupList);

                    if (groupList.isEmpty()) {
                        showEmptyGroups();
                    } else {
                        hideEmptyGroups();
                    }
                } else {
                    groupList.clear();
                    groupsAdapter.updateGroupList(groupList);
                    showEmptyGroups();
                    Toast.makeText(requireContext(), "Failed to load groups", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<GroupDto>> call, Throwable t) {
//                progressBar.setVisibility(View.GONE);
                groupList.clear();
                groupsAdapter.updateGroupList(groupList);
                showEmptyGroups();
                Log.d("Error", "Network error: " + t.getMessage());
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }



    private void openGroupChatActivity(GroupDto group) {
        Intent intent = new Intent(requireContext(), GroupChatActivity.class);
        intent.putExtra("groupId", group.id);
        intent.putExtra("groupName", group.name);
        intent.putExtra("groupIcon", group.groupIcon);
        intent.putExtra("groupDescription", group.description);
        startActivity(intent);
    }

    private void showEmptyGroups() {
        tvEmptyGroups.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
    }

    private void hideEmptyGroups() {
        tvEmptyGroups.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);
    }

    @Override
    public void onStart() {
        super.onStart();
        autoRefreshHandler.postDelayed(autoRefreshRunnable, REFRESH_INTERVAL);
    }

    @Override
    public void onStop() {
        super.onStop();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadGroups();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }
}
