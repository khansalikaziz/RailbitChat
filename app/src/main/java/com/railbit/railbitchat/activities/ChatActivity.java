package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.MessagesAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.models.Chat;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.services.SignalingForegroundService;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.FileUtils;
import com.railbit.railbitchat.utils.PermissionUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.webrtc.SignalingClient;
import com.railbit.railbitchat.webrtc.WebRTCManager;

import de.hdodenhof.circleimageview.CircleImageView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatActivity extends AppCompatActivity implements WebSocketClient.MessageListener {
    private Context context;
    private Toolbar toolbar;
    private CircleImageView ivProfile;
    private TextView tvName, tvStatus;
    private RecyclerView recyclerView;
    private EditText etMessage;
    private ImageView ivAttach, ivSend;
    private ProgressBar progressBar;

    private MessagesAdapter messagesAdapter;
    private List<Message> messageList;
    private ApiService apiService;

    private Long chatId;
    private Long receiverId;
    private String receiverName;
    private String receiverProfile;
    private boolean isOnline;
    private String lastSeen;
    private Activity activity;

    private static String TAG ="ChatActivity";

    private static final int NOTIFICATION_PERMISSION_CODE = 100;

    private Long currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        context = this;
        activity = this;

        getIntentData();
        initViews();
        setupToolbar();
        setupRecyclerView();
        setupListeners();
        loadMessages();
        subscribeToChat();

        currentUserId = SharedPrefsManager.getInstance(context).getUserId();

        if (!isServiceRunning(SignalingForegroundService.class)) {
            Intent serviceIntent = new Intent(this, SignalingForegroundService.class);
            serviceIntent.putExtra("USER_ID", currentUserId);

            ContextCompat.startForegroundService(this, serviceIntent);
            Log.d(TAG, "✅ Started SignalingForegroundService");
        } else {
            Log.d(TAG, "✅ SignalingForegroundService already running");
        }

        checkNotificationPermission();
        observeSignalingState();
    }
    private void startVideoCall() {
        VideoCallActivity.start(this, receiverId, receiverName, null, "VIDEO", false);
    }
    private void startAudioCall() {
        VideoCallActivity.start(this, receiverId, receiverName, null, "AUDIO", false);
    }
    private void openCallHistory() {
//        Intent intent = new Intent(this, CallHistoryActivity.class);
//        startActivity(intent);
    }

    private void observeSignalingState() {
        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
        if (signalingClient != null) {
            boolean isConnected = signalingClient.isConnected();
            Log.d(TAG, "Signaling state: " + (isConnected ? "Connected" : "Disconnected"));
            runOnUiThread(() -> updateConnectionUI(isConnected));
        } else {
            Log.w(TAG, "SignalingClient not ready yet");
            updateConnectionUI(false);
        }
    }
    private void updateConnectionUI(boolean connected) {
        if (connected) {
            Toast.makeText(getApplicationContext(),"● Online (User " + currentUserId + ")",Toast.LENGTH_LONG).show();
        } else {;
            Toast.makeText(getApplicationContext(),"● Offline (User " + currentUserId + ")",Toast.LENGTH_LONG).show();

        }
    }
    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        NOTIFICATION_PERMISSION_CODE);
            }
        }
    }
    private boolean isServiceRunning(Class<?> serviceClass) {
        ActivityManager manager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;

        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (serviceClass.getName().equals(service.service.getClassName())) {
                return true;
            }
        }
        return false;
    }
    private void getIntentData() {
        chatId = activity.getIntent().getLongExtra("chatId", -1);
        receiverId = activity.getIntent().getLongExtra("userId", -1);
        receiverName = activity.getIntent().getStringExtra("userName");
//        receiverProfile = activity.getIntent().getStringExtra("userProfile");
        isOnline = activity.getIntent().getBooleanExtra("isOnline", false);
        lastSeen = activity.getIntent().getStringExtra("lastSeen");
    }
    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        ivProfile = findViewById(R.id.ivProfile);
        tvName = findViewById(R.id.tvName);
        tvStatus = findViewById(R.id.tvStatus);
        recyclerView = findViewById(R.id.recyclerView);
        etMessage = findViewById(R.id.etMessage);
        ivAttach = findViewById(R.id.ivAttach);
        ivSend = findViewById(R.id.ivSend);
        progressBar = findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(context);
        messageList = new ArrayList<>();
    }
    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        tvName.setText(receiverName);
        tvStatus.setText(DateTimeUtils.getLastSeenText(lastSeen, isOnline));

        if (receiverProfile != null && !receiverProfile.isEmpty()) {
            Glide.with(this)
                    .load(receiverProfile)
                    .placeholder(R.drawable.ic_default_profile)
                    .into(ivProfile);
        }
    }
    private void setupRecyclerView() {
        messagesAdapter = new MessagesAdapter(context, messageList);
        LinearLayoutManager layoutManager = new LinearLayoutManager(context);
        layoutManager.setStackFromEnd(true);
        recyclerView.setLayoutManager(layoutManager);
        recyclerView.setAdapter(messagesAdapter);
    }
    private void setupListeners() {
        ivSend.setOnClickListener(v -> sendTextMessage());

        ivAttach.setOnClickListener(v -> showAttachmentOptions());

        ivProfile.setOnClickListener(v -> {
            // Open user profile
            Intent intent = new Intent(context, ProfileActivity.class);
            intent.putExtra("userId", receiverId);
            context.startActivity(intent);
        });
    }
    private void loadMessages() {
        if (chatId == -1) {
            createChat();
            return;
        }
        long apiStartTime = System.currentTimeMillis();  // Log API start
        Toast.makeText(getApplicationContext(), "Started", Toast.LENGTH_SHORT).show();
        progressBar.setVisibility(View.VISIBLE);

        apiService.getChatMessages(chatId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                long apiEndTime = System.currentTimeMillis();
                long apiDuration = apiEndTime - apiStartTime;
                Log.d(TAG, "API call took: " + apiDuration + "ms");  // Check network time

                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    long uiStartTime = System.currentTimeMillis();  // Log UI start
                    Toast.makeText(getApplicationContext(), "Ended", Toast.LENGTH_SHORT).show();

                    messageList.clear();
                    messageList.addAll(response.body());

                    long dataEndTime = System.currentTimeMillis();
                    Log.d(TAG, "Data population took: " + (dataEndTime - uiStartTime) + "ms");

                    messagesAdapter.notifyDataSetChanged();  // This likely blocks here with images
                    recyclerView.scrollToPosition(messageList.size() - 1);

                    long uiEndTime = System.currentTimeMillis();
                    Log.d(TAG, "Full UI update took: " + (uiEndTime - uiStartTime) + "ms");
                    Log.d(TAG, "Message count: " + response.body().size());  // Check if >50 items
                }
            }

            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                long apiEndTime = System.currentTimeMillis();
                Log.e(TAG, "API failure after: " + (apiEndTime - apiStartTime) + "ms", t);
                Toast.makeText(context, "Failed to load messages", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void createChat() {
        Long currentUserId = SharedPrefsManager.getInstance(context).getUserId();

        apiService.createOrGetChat(currentUserId, receiverId).enqueue(new Callback<Chat>() {
            @Override
            public void onResponse(Call<Chat> call, Response<Chat> response) {
                if (response.isSuccessful() && response.body() != null) {
                    chatId = response.body().getId();
                    loadMessages();
                }
            }

            @Override
            public void onFailure(Call<Chat> call, Throwable t) {
                Toast.makeText(context, "Failed to create chat", Toast.LENGTH_SHORT).show();
            }
        });
    }
    private void subscribeToChat() {
        if (chatId != -1) {
            WebSocketClient.getInstance().subscribeToChat(chatId, this);
        }
    }
    private void sendTextMessage() {
        String messageText = etMessage.getText().toString().trim();

        if (messageText.isEmpty()) {
            return;
        }

        Message message = new Message();
        message.setSenderId(SharedPrefsManager.getInstance(context).getUserId());
        message.setChatId(chatId);
        message.setContent(messageText);
        message.setMessageType(Message.MessageType.TEXT);
        message.setStatus(Message.MessageStatus.SENT);

        // Send via WebSocket
        WebSocketClient.getInstance().sendMessage(message);

        // Add to UI
//        messageList.add(message);
//        messagesAdapter.notifyItemInserted(messageList.size() - 1);
//        recyclerView.scrollToPosition(messageList.size() - 1);

        etMessage.setText("");
    }
    private void showAttachmentOptions() {
        String[] options = {"Camera", "Gallery", "Document", "Audio", "Video"};

        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(context);
        builder.setTitle("Choose Attachment")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            openCamera();
                            break;
                        case 1:
                            openGallery();
                            break;
                        case 2:
                            openDocumentPicker();
                            break;
                        case 3:
                            openAudioPicker();
                            break;
                        case 4:
                            openVideoPicker();
                            break;
                    }
                });
        builder.show();
    }
    private void openCamera() {
        if (!PermissionUtils.checkCameraPermission(activity)) {
            PermissionUtils.requestCameraPermission(activity);
            return;
        }

        Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (cameraIntent.resolveActivity(getPackageManager()) != null) {
            activity.startActivityForResult(cameraIntent, Constants.REQUEST_CAMERA);
        } else {
            Toast.makeText(context, "No camera app found", Toast.LENGTH_SHORT).show();
        }
    }
    private void openGallery() {
        if (!PermissionUtils.checkStoragePermission(activity)) {
            PermissionUtils.requestStoragePermission(activity);
            return;
        }

        Intent galleryIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryIntent.setType("image/*");
        if (galleryIntent.resolveActivity(getPackageManager()) != null) {
            activity.startActivityForResult(galleryIntent, Constants.REQUEST_GALLERY);
        } else {
            Toast.makeText(context, "No gallery app found", Toast.LENGTH_SHORT).show();
        }
    }
    private void openDocumentPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        activity.startActivityForResult(intent, Constants.REQUEST_DOCUMENT);
    }
    private void openAudioPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        activity.startActivityForResult(intent, Constants.REQUEST_AUDIO);
    }
    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        activity.startActivityForResult(intent, Constants.REQUEST_VIDEO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri fileUri = data.getData();

            switch (requestCode) {
                case Constants.REQUEST_CAMERA:

                case Constants.REQUEST_GALLERY:
                    uploadMedia(fileUri, "images", Message.MessageType.IMAGE);
                    break;
                case Constants.REQUEST_DOCUMENT:
                    uploadMedia(fileUri, "documents", Message.MessageType.DOCUMENT);
                    break;
                case Constants.REQUEST_AUDIO:
                    uploadMedia(fileUri, "audio", Message.MessageType.AUDIO);
                    break;
                case Constants.REQUEST_VIDEO:
                    uploadMedia(fileUri, "videos", Message.MessageType.VIDEO);
                    break;
            }
        }
    }

    private void uploadMedia(Uri fileUri, String type, Message.MessageType messageType) {
        progressBar.setVisibility(View.VISIBLE);

        File file = FileUtils.getFileFromUri(context, fileUri);
        if (file == null) {
            Toast.makeText(context, "Failed to get file", Toast.LENGTH_SHORT).show();
            return;
        }

        RequestBody requestFile = RequestBody.create(MediaType.parse("*/*"), file);
        MultipartBody.Part body = MultipartBody.Part.createFormData("file", file.getName(), requestFile);

        apiService.uploadMedia(body, type).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    String mediaUrl = response.body().get("url");
                    sendMediaMessage(mediaUrl, messageType, file.getName(), file.length());
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Log.e("Error : ",t.getMessage());
                Toast.makeText(context, "Upload failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendMediaMessage(String mediaUrl, Message.MessageType messageType,
                                  String fileName, long fileSize) {
        Message message = new Message();
        message.setSenderId(SharedPrefsManager.getInstance(context).getUserId());
        message.setChatId(chatId);
        message.setMessageType(messageType);
        message.setMediaUrl(mediaUrl);
        message.setFileName(fileName);
        message.setMediaSize(fileSize);
        message.setStatus(Message.MessageStatus.SENT);

        WebSocketClient.getInstance().sendMessage(message);

//        messageList.add(message);
//        messagesAdapter.notifyItemInserted(messageList.size() - 1);
//        recyclerView.scrollToPosition(messageList.size() - 1);
    }

    @Override
    public void onMessageReceived(Message message) {
        activity.runOnUiThread(() -> {
            messageList.add(message);
            messagesAdapter.notifyItemInserted(messageList.size() - 1);
            recyclerView.scrollToPosition(messageList.size() - 1);
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_chat, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == android.R.id.home) {
            activity.onBackPressed();
            return true;
        } else if (id == R.id.action_voice_call) {
//            startCall(Constants.CALL_AUDIO);
            startAudioCall();
            return true;
        } else if (id == R.id.action_video_call) {
//            startCall(Constants.CALL_VIDEO);
            startVideoCall();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void startCall(String callType) {
        Intent intent = new Intent(context, CallActivity.class);
        intent.putExtra("callType", callType);
        intent.putExtra("receiverId", receiverId);
        intent.putExtra("receiverName", receiverName);
        intent.putExtra("receiverProfile", receiverProfile);
        intent.putExtra("isOutgoing", true);
        activity.startActivity(intent);
    }

    private void checkServiceStatus() {
        boolean isRunning = isServiceRunning(SignalingForegroundService.class);
        Log.d(TAG, "SignalingForegroundService running: " + isRunning);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Don't disconnect - service keeps it alive
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkServiceStatus();
        observeSignalingState(); // ✅ Refresh state
    }
}
