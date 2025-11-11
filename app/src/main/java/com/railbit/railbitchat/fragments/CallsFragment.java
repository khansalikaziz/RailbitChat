package com.railbit.railbitchat.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.CallHistoryAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.Calls;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Callback;
import retrofit2.Response;

public class CallsFragment extends Fragment {

//    private RecyclerView recyclerView;
//    private ProgressBar progressBar;
//    private CallHistoryAdapter callHistoryAdapter;
//    private List<Calls> callList;
//    private ApiService apiService;
//
//    @Nullable
//    @Override
//    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
//                             @Nullable Bundle savedInstanceState) {
//        View view = inflater.inflate(R.layout.fragment_calls, container, false);
//
//        initViews(view);
//        setupRecyclerView();
//        loadCallHistory();
//
//        return view;
//    }
//
//    private void initViews(View view) {
//        recyclerView = view.findViewById(R.id.recyclerView);
//        progressBar = view.findViewById(R.id.progressBar);
//
//        apiService = ApiClient.getApiService(requireContext());
//        callList = new ArrayList<>();
//    }
//
//    private void setupRecyclerView() {
//        callHistoryAdapter = new CallHistoryAdapter(requireContext(), callList);
//        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
//        recyclerView.setAdapter(callHistoryAdapter);
//    }
//
//    private void loadCallHistory() {
//        progressBar.setVisibility(View.VISIBLE);
//
//        Long userId = SharedPrefsManager.getInstance(requireContext()).getUserId();
//
//        apiService.getCallHistory(userId).enqueue(new Callback<List<Calls>>() {
//            @Override
//            public void onResponse(retrofit2.Call<List<Calls>> call, Response<List<Calls>> response) {
//                progressBar.setVisibility(View.GONE);
//                if (response.isSuccessful() && response.body() != null) {
//                    callList.clear();
//                    callList.addAll(response.body());
//                    callHistoryAdapter.notifyDataSetChanged();
//                }
//            }
//
//            @Override
//            public void onFailure(retrofit2.Call<List<Calls>> call, Throwable t) {
//                progressBar.setVisibility(View.GONE);
//                Toast.makeText(requireContext(), "Failed to load call history", Toast.LENGTH_SHORT).show();
//            }
//        });
//    }
//
//    @Override
//    public void onResume() {
//        super.onResume();
//        loadCallHistory();
//    }
}
