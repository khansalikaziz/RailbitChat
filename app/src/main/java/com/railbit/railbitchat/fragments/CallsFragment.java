package com.railbit.railbitchat.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.VideoCallActivity;
import com.railbit.railbitchat.adapters.CallHistoryAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.CallHistory;
import com.railbit.railbitchat.models.Calls;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CallsFragment extends Fragment {

    private static final String TAG = "CallHistoryActivity";

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private View emptyView;

    private CallHistoryAdapter adapter;
    private List<CallHistory> callHistoryList;
    private ApiService apiService;
    private Long userId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_calls, container, false);
        userId = SharedPrefsManager.getInstance(getContext()).getUserId();



        initViews(view);
        setupRecyclerView();
        loadCallHistory();

        return view;
    }




    private void initViews(View view) {
        recyclerView = view.findViewById(R.id.recyclerView);
        progressBar = view.findViewById(R.id.progressBar);
        emptyView = view.findViewById(R.id.emptyView);
    }

    private void setupRecyclerView() {
        callHistoryList = new ArrayList<>();
        adapter = new CallHistoryAdapter(getContext(), callHistoryList, new CallHistoryAdapter.OnCallClickListener() {
            @Override
            public void onVideoCallClick(CallHistory callHistory) {
                Long otherUserId = callHistory.getCallerId().equals(userId) ?
                        callHistory.getReceiverId() : callHistory.getCallerId();
                String otherUserName = callHistory.getCallerId().equals(userId) ?
                        callHistory.getReceiverName() : callHistory.getCallerName();
                String otherUserPhoto = callHistory.getCallerId().equals(userId) ?
                        callHistory.getReceiverPhoto() : callHistory.getCallerPhoto();

                VideoCallActivity.start(getContext(), otherUserId,
                        otherUserName, otherUserPhoto, "VIDEO", false);
            }

            @Override
            public void onAudioCallClick(CallHistory callHistory) {
                Long otherUserId = callHistory.getCallerId().equals(userId) ?
                        callHistory.getReceiverId() : callHistory.getCallerId();
                String otherUserName = callHistory.getCallerId().equals(userId) ?
                        callHistory.getReceiverName() : callHistory.getCallerName();
                String otherUserPhoto = callHistory.getCallerId().equals(userId) ?
                        callHistory.getReceiverPhoto() : callHistory.getCallerPhoto();

                VideoCallActivity.start(getContext(), otherUserId,
                        otherUserName, otherUserPhoto, "AUDIO", false);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);
    }

    private void loadCallHistory() {
        progressBar.setVisibility(View.VISIBLE);

        apiService = ApiClient.getApiService(getContext());
        apiService.getCallHistory(userId).enqueue(new Callback<List<CallHistory>>() {
            @Override
            public void onResponse(Call<List<CallHistory>> call, Response<List<CallHistory>> response) {
                progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    callHistoryList.clear();
                    callHistoryList.addAll(response.body());
                    adapter.notifyDataSetChanged();

                    if (callHistoryList.isEmpty()) {
                        emptyView.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                    } else {
                        emptyView.setVisibility(View.GONE);
                        recyclerView.setVisibility(View.VISIBLE);
                    }
                } else {
                    Toast.makeText(getContext(), "Failed to load call history", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<CallHistory>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Log.e(TAG, "Error loading call history", t);
                Toast.makeText(getContext(), "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }


    @Override
    public void onResume() {
        super.onResume();
        loadCallHistory();
    }
}
