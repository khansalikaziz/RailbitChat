package com.railbit.railbitchat.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.ChatActivity;
import com.railbit.railbitchat.activities.ContactsActivity;
import com.railbit.railbitchat.adapters.ChatsAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.Chat;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatsFragment extends Fragment {

    // Views
    private RecyclerView recyclerView, searchRecyclerView;
    private LinearLayout chatsContainer, searchResultsContainer;
    private ProgressBar progressBar;
    private FloatingActionButton fabNewChat;
    private SearchView searchView;
    private TextView tvEmptyChats, tvSearchTitle, tvEmptySearch;

    // Data and state
    private ChatsAdapter chatsAdapter;
    private List<Chat> chatList;
    private List<User> searchUserList;
    private ApiService apiService;
    private Long currentUserId;
    private boolean isSearching = false;
    private Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    private Runnable autoRefreshRunnable;
    private static final long REFRESH_INTERVAL = 4000L;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_chats, container, false);
        initViews(view);
        setupViews();
        setupAutoRefresh();
        loadChats();
        return view;
    }

    private void setupAutoRefresh() {
        autoRefreshRunnable = new Runnable() {
            @Override
            public void run() {
                if (isAdded() && !isDetached() && !isSearching) {
                    loadChats();
                    // schedule next run
                    autoRefreshHandler.postDelayed(this, REFRESH_INTERVAL);
                }
            }
        };
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupSearchView();
    }

    private void initViews(View view) {
        // Common views
        progressBar = view.findViewById(R.id.progressBar);
        fabNewChat = view.findViewById(R.id.fabNewChat);
        searchView = view.findViewById(R.id.searchView);

        // Chats container views
        chatsContainer = view.findViewById(R.id.chatsContainer);
        recyclerView = view.findViewById(R.id.recyclerView);

        // Search container views
        searchResultsContainer = view.findViewById(R.id.searchResultsContainer);
        searchRecyclerView = view.findViewById(R.id.searchRecyclerView);
        tvSearchTitle = view.findViewById(R.id.tvSearchTitle);
        tvEmptySearch = view.findViewById(R.id.tvEmptySearch);

        // Empty chats text view (add to chatsContainer)
        tvEmptyChats = new TextView(requireContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.gravity = android.view.Gravity.CENTER;
        tvEmptyChats.setLayoutParams(params);
        tvEmptyChats.setText(R.string.no_chats_yet);
        tvEmptyChats.setTextColor(getResources().getColor(R.color.text_secondary, null));
        tvEmptyChats.setTextSize(16);
        tvEmptyChats.setVisibility(View.GONE);
        chatsContainer.addView(tvEmptyChats);

        apiService = ApiClient.getApiService(requireContext());
        chatList = new ArrayList<>();
        searchUserList = new ArrayList<>();
        currentUserId = SharedPrefsManager.getInstance(requireContext()).getUserId();
    }

    private void setupViews() {
        // Setup single RecyclerView that handles both chats and search results
        chatsAdapter = new ChatsAdapter(requireContext(), chatList, new ChatsAdapter.OnChatClickListener() {
            @Override
            public void onChatClick(Chat chat) {
                // Handle chat click
                long chatId = chat.getId();
                long currentUserId = SharedPrefsManager.getInstance(getContext()).getUserId();

                apiService.markChatMessagesRead(chatId, currentUserId)
                        .enqueue(new Callback<Void>() {
                            @Override
                            public void onResponse(Call<Void> call, Response<Void> response) {
                                // On success, update chat object's unreadCount to 0 and refresh UI
                                chat.setUnreadCount(0);
//                                notifyDataSetChanged();  // or update specific item
                            }

                            @Override
                            public void onFailure(Call<Void> call, Throwable t) {
                                // Handle failure, maybe log or show message
                            }
                        });

                openChatActivity(chat, false);
            }

            @Override
            public void onUserClick(User user) {
                // Handle user click from search results
                createOrGetChat(user);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(chatsAdapter);
        recyclerView.setHasFixedSize(true);
        recyclerView.setItemViewCacheSize(20);
        recyclerView.setDrawingCacheEnabled(true);
        recyclerView.setDrawingCacheQuality(View.DRAWING_CACHE_QUALITY_HIGH);


        // Setup search recycler view (same adapter)
        searchRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        searchRecyclerView.setAdapter(chatsAdapter);

        // Setup FAB
        fabNewChat.setOnClickListener(v -> {
            if (isSearching) {
                clearSearch();
            } else {
                startActivity(new Intent(requireContext(), ContactsActivity.class));
            }
        });

        // Initially show chats container
        showChatsView();
    }

    private void setupSearchView() {
        if (searchView == null) return;

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                if (!query.trim().isEmpty()) {
                    performApiSearch(query);
                }
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                // Cancel previous search
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                // Debounce search - wait 300ms after user stops typing
                searchRunnable = () -> {
                    if (!newText.trim().isEmpty() && newText.length() >= 2) {
                        performApiSearch(newText);
                    } else if (newText.trim().isEmpty()) {
                        clearSearch();
                    }
                };
                searchHandler.postDelayed(searchRunnable, 300);

                return true;
            }
        });

        // Handle clear search
        searchView.setOnCloseListener(() -> {
            clearSearch();
            return false;
        });
    }

    private void performApiSearch(String query) {
        if (query == null || query.trim().isEmpty() || currentUserId == null) {
            clearSearch();
            return;
        }

        isSearching = true;
        showSearchView();
        progressBar.setVisibility(View.VISIBLE);
        tvEmptySearch.setVisibility(View.GONE);
        tvSearchTitle.setText("Searching...");

        apiService.searchUsers(query).enqueue(new Callback<List<User>>() {
            @Override
            public void onResponse(Call<List<User>> call, Response<List<User>> response) {
                progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    // Filter out current user
                    searchUserList.clear();
                    for (User user : response.body()) {
                        if (!user.getId().equals(currentUserId)) {
                            searchUserList.add(user);
                        }
                    }

                    // Update adapter with search results
                    chatsAdapter.updateSearchResults(searchUserList);
                    chatsAdapter.setSearchMode(true);

                    // Update search UI
                    if (searchUserList.isEmpty()) {
                        tvSearchTitle.setText("No results found");
                        tvEmptySearch.setVisibility(View.VISIBLE);
                        searchRecyclerView.setVisibility(View.GONE);
                    } else {
                        tvSearchTitle.setText("Search results: " + searchUserList.size());
                        tvEmptySearch.setVisibility(View.GONE);
                        searchRecyclerView.setVisibility(View.VISIBLE);
                    }

                } else {
                    searchUserList.clear();
                    chatsAdapter.updateSearchResults(searchUserList);
                    tvSearchTitle.setText("Search failed");
                    tvEmptySearch.setVisibility(View.VISIBLE);
                    searchRecyclerView.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), "Search failed", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<User>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                searchUserList.clear();
                chatsAdapter.updateSearchResults(searchUserList);
                tvSearchTitle.setText("Network error");
                tvEmptySearch.setVisibility(View.VISIBLE);
                searchRecyclerView.setVisibility(View.GONE);
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void createOrGetChat(User user) {
        if (currentUserId == null) {
            Toast.makeText(requireContext(), "User not authenticated", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        apiService.createOrGetChat(currentUserId, user.getId()).enqueue(new Callback<Chat>() {
            @Override
            public void onResponse(Call<Chat> call, Response<Chat> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    Chat chat = response.body();
                    openChatActivity(chat, true);
                } else {
                    Toast.makeText(requireContext(), "Failed to create chat", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Chat> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), "Failed to create chat: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openChatActivity(Chat chat, boolean isNewChat) {
        Intent intent = new Intent(requireContext(), ChatActivity.class);
        intent.putExtra("chatId", chat.getId());

        if (isNewChat) {
            // For new chats from search, use user data
            intent.putExtra("userId", chat.getUserId()); // Adjust based on your Chat model
            intent.putExtra("userName", chat.getUserName());
//            intent.putExtra("userProfile", chat.getUserProfilePicture());
        } else {
            // For existing chats
            intent.putExtra("userId", chat.getUserId());
            intent.putExtra("userName", chat.getUserName());
//            intent.putExtra("userProfile", chat.getUserProfilePicture());
        }

        intent.putExtra("isOnline", chat.isOnline());
        intent.putExtra("lastSeen", chat.getLastSeen());

        clearSearch();
        startActivity(intent);
    }

    private void showSearchView() {
        chatsContainer.setVisibility(View.GONE);
        searchResultsContainer.setVisibility(View.VISIBLE);
        fabNewChat.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        searchView.clearFocus();
    }

    private void showChatsView() {
        searchResultsContainer.setVisibility(View.GONE);
        chatsContainer.setVisibility(View.VISIBLE);
        fabNewChat.setImageResource(R.drawable.ic_chat);
        chatsAdapter.setSearchMode(false);
        progressBar.setVisibility(View.GONE);
    }

    private void clearSearch() {
        isSearching = false;
        searchHandler.removeCallbacks(searchRunnable);
        searchView.setQuery("", false);

        showChatsView();
        // Don't clear chatList here, just reload if needed
        recyclerView.setVisibility(View.VISIBLE);
        tvEmptySearch.setVisibility(View.GONE);

        // Reload chats when exiting search
        loadChats();
    }

    private void loadChats() {
        if (currentUserId == null) {
            showEmptyChats();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        showChatsView();

        apiService.getUserChats(currentUserId).enqueue(new Callback<List<Chat>>() {
            @Override
            public void onResponse(Call<List<Chat>> call, Response<List<Chat>> response) {
                progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    chatList.clear();
                    chatList.addAll(response.body());
                    chatsAdapter.updateChatList(chatList);

                    if (chatList.isEmpty()) {
                        showEmptyChats();
                    } else {
                        hideEmptyChats();

                    }

                } else {
                    chatList.clear();
                    chatsAdapter.updateChatList(chatList);
                    showEmptyChats();
                    Toast.makeText(requireContext(), "Failed to load chats", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Chat>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                chatList.clear();
                chatsAdapter.updateChatList(chatList);
                showEmptyChats();
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showEmptyChats() {
        tvEmptyChats.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
    }

    private void hideEmptyChats() {
        tvEmptyChats.setVisibility(View.GONE);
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
        // stop when fragment is no longer visible
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }


    @Override
    public void onResume() {
        super.onResume();
        if (!isSearching) {
            loadChats();
        }else{
            loadChats();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }
}
