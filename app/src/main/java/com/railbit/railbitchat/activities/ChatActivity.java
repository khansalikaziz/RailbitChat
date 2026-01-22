package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import androidx.core.content.FileProvider;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.MessagesAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.models.Chat;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.notification.MyApplication;
import com.railbit.railbitchat.services.SignalingForegroundService;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.FileUtils;
import com.railbit.railbitchat.utils.LongKeyEncryptionUtil;
import com.railbit.railbitchat.utils.MessageDiffCallback;
import com.railbit.railbitchat.utils.PermissionUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.webrtc.SignalingClient;
import com.railbit.railbitchat.webrtc.WebRTCManager;

import de.hdodenhof.circleimageview.CircleImageView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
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

    private NestedScrollView nestedscrl;

    private static final int NOTIFICATION_PERMISSION_CODE = 100;

    private Long currentUserId;

    private Uri cameraImageUri;

    //handler
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable runnable = new Runnable() {
        @Override
        public void run() {
            // Call your method here
            loadMessagesUpdate();


            // Schedule next execution after 5 seconds (5000 ms)
            handler.postDelayed(this, 15000);
        }
    };

    // Start the repeating task
    public void startRepeatingTask() {
        runnable.run();
    }

    // Stop the repeating task when needed
    public void stopRepeatingTask() {
        handler.removeCallbacks(runnable);
    }
    //handler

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
            Log.d(TAG, "Started SignalingForegroundService");
        }

        checkNotificationPermission();
        observeSignalingState();
    }

    private void startVideoCall() {
        // Check Connection First
        if (!WebSocketClient.getInstance().isConnected()) {
            Toast.makeText(context, "Connecting to server... try again in a moment", Toast.LENGTH_SHORT).show();
            WebSocketClient.getInstance().reconnect();
            return;
        }

        VideoCallActivity.start(this, receiverId, receiverName, receiverProfile, "VIDEO", false);
    }

    private void startAudioCall() {
        // Check Connection First
        if (!WebSocketClient.getInstance().isConnected()) {
            Toast.makeText(context, "Connecting to server... try again in a moment", Toast.LENGTH_SHORT).show();
            WebSocketClient.getInstance().reconnect();
            return;
        }

        VideoCallActivity.start(this, receiverId, receiverName, receiverProfile, "AUDIO", false);
    }

    private void observeSignalingState() {
        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
        if (signalingClient != null) {
            boolean connected = signalingClient.isConnected();
            updateConnectionUI(connected);
        }
    }

    private void updateConnectionUI(boolean connected) {
//        Toast.makeText(
//                getApplicationContext(),
//                connected ? "Online" : "Offline",
//                Toast.LENGTH_SHORT
//        ).show();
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
            if (serviceClass.getName().equals(service.service.getClassName())) return true;
        }
        return false;
    }

    private void getIntentData() {
        chatId = activity.getIntent().getLongExtra("chatId", -1);
        receiverId = activity.getIntent().getLongExtra("userId", -1);
        receiverName = activity.getIntent().getStringExtra("userName");
        isOnline = activity.getIntent().getBooleanExtra("isOnline", false);
        lastSeen = activity.getIntent().getStringExtra("lastSeen");
        receiverProfile = activity.getIntent().getStringExtra("userProfile");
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
        nestedscrl = findViewById(R.id.nestedscrl);
        nestedscrl.post(() ->
                nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
        );
        apiService = ApiClient.getApiService(context);
        messageList = new ArrayList<>();
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false); // Use custom views
        }

        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        tvName.setText(receiverName);
        tvStatus.setText(DateTimeUtils.getLastSeenText(lastSeen, isOnline));

        // Add click listener to Status to force reconnect manually if stuck
        tvStatus.setOnClickListener(v -> {
            if(!WebSocketClient.getInstance().isConnected()){
                Toast.makeText(context, "Reconnecting...", Toast.LENGTH_SHORT).show();
                WebSocketClient.getInstance().reconnect();
            }
        });

        if (receiverProfile != null) {
            Glide.with(this)
                    .load(Constants.BASE_URL_ONE+receiverProfile)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .into(ivProfile);
        }
    }

    private void setupRecyclerView() {
        messagesAdapter = new MessagesAdapter(
                context,
                messageList,
                () -> {
//                    loadMessagesUpdate();
                }
        );


        LinearLayoutManager layoutManager = new LinearLayoutManager(context);
        layoutManager.setStackFromEnd(true);

        recyclerView.setLayoutManager(layoutManager);
        recyclerView.setItemAnimator(null);                       // ⭐ OPTIMIZATION
        recyclerView.setHasFixedSize(true);                       // ⭐ OPTIMIZATION
        recyclerView.setAdapter(messagesAdapter);
    }

    private void setupListeners() {
        ivSend.setOnClickListener(v -> sendTextMessage());
        ivAttach.setOnClickListener(v -> showAttachmentOptions());
    }

    private void loadMessages() {
        if (chatId == -1) {
            createChat();
            return;
        }

        // Only show progress bar on the very first load, not updates
        if (messageList.isEmpty()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        apiService.getChatMessages(chatId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    List<Message> newMessages = response.body();

                    // OPTIMIZATION: Use DiffUtil
                    MessageDiffCallback diffCallback = new MessageDiffCallback(messageList, newMessages);
                    DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(diffCallback);

                    messageList.clear();
                    messageList.addAll(newMessages);


                    // Dispatch updates instead of redrawing everything
                    diffResult.dispatchUpdatesTo(messagesAdapter);

                    // Only scroll to bottom if we are already near the bottom or it's first load
                    if (messageList.size() > 0) {
                        recyclerView.scrollToPosition(messageList.size() - 1);
                        nestedscrl.post(() ->
                                nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
                        );
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
            }
        });
    }


    private void loadMessagesUpdate() {
        apiService.getChatMessages(chatId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                // progressBar.setVisibility(View.GONE); // Usually hidden for updates

                if (response.isSuccessful() && response.body() != null) {
                    List<Message> newMessages = response.body();

                    // 1. Calculate the difference between the old list and the new list
                    // (Make sure you have created the MessageDiffCallback class first)
                    MessageDiffCallback diffCallback = new MessageDiffCallback(messageList, newMessages);
                    DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(diffCallback);

                    // 2. Update the data source
                    messageList.clear();
                    messageList.addAll(newMessages);

                    // 3. Dispatch specific updates to the adapter (Optimized UI update)
                    diffResult.dispatchUpdatesTo(messagesAdapter);

                    // 4. Optional: Scroll to bottom only if the user was already at the bottom
                    // or if a new message arrived.
                    if (messagesAdapter.getItemCount() > 0) {
                        // Simple logic: always scroll to bottom on update (can be refined)
                        // recyclerView.smoothScrollToPosition(messagesAdapter.getItemCount() - 1);
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                // progressBar.setVisibility(View.GONE);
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
            public void onFailure(Call<Chat> call, Throwable t) {}
        });
    }

    private void subscribeToChat() {
        if (chatId != -1) {
            WebSocketClient.getInstance().subscribeToChat(chatId, this);
        }
    }

    private void sendTextMessage() {
        String msg = etMessage.getText().toString().trim();
        if (msg.isEmpty()) return;
        String content = LongKeyEncryptionUtil.encrypt(msg,chatId);
        Message message = new Message();
        message.setSenderId(SharedPrefsManager.getInstance(context).getUserId());
        message.setChatId(chatId);
        message.setContent(content);
        message.setMessageType(Message.MessageType.TEXT);
        progressBar.setVisibility(View.VISIBLE);


        WebSocketClient.getInstance().sendMessage(message);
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


        if (!PermissionUtils.checkStoragePermission(activity)) {
            PermissionUtils.requestStoragePermission(activity);
            return;
        }

        if (!PermissionUtils.checkCameraPermission(activity) ||
                !PermissionUtils.checkStoragePermission(activity)) {
            PermissionUtils.requestCameraPermission(activity);
            PermissionUtils.requestStoragePermission(activity);
            return;
        }

        File imageFile = new File(getExternalFilesDir(null),
                "IMG_" + System.currentTimeMillis() + ".jpg");

        cameraImageUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".provider",
                imageFile
        );

        Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
        cameraIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivityForResult(cameraIntent, Constants.REQUEST_CAMERA);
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

        if (requestCode == Constants.REQUEST_CAMERA && resultCode == RESULT_OK) {
            uploadMedia(cameraImageUri, "images", Message.MessageType.IMAGE);
            return;
        }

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

    private File compressImage(File originalFile) throws IOException {

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(originalFile.getPath(), options);

        int actualWidth = options.outWidth;
        int actualHeight = options.outHeight;

        int maxWidth = 1280;
        int maxHeight = 1280;

        int scale = 1;
        while ((actualWidth / scale) > maxWidth || (actualHeight / scale) > maxHeight) {
            scale *= 2;
        }

        BitmapFactory.Options finalOptions = new BitmapFactory.Options();
        finalOptions.inSampleSize = scale;

        Bitmap bitmap = BitmapFactory.decodeFile(originalFile.getPath(), finalOptions);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int quality = 90;

        do {
            baos.reset();
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos);
            quality -= 5;
        } while (baos.size() > 2 * 1024 * 1024 && quality > 30);  // target ~2MB

        File compressed = new File(context.getCacheDir(), "compressed_" + originalFile.getName());
        FileOutputStream fos = new FileOutputStream(compressed);
        fos.write(baos.toByteArray());
        fos.close();

        return compressed;
    }


    private void uploadMedia(Uri fileUri, String type, Message.MessageType messageType) {
        progressBar.setVisibility(View.VISIBLE);

        File file = FileUtils.getFileFromUri(context, fileUri);
        if (file == null) {
            Toast.makeText(context, "Failed to get file", Toast.LENGTH_SHORT).show();
            return;
        }

        long maxSize = 5 * 1024 * 1024; // 15 MB
        File finalFile = file;

        try {
//            if (file.length() > maxSize) {
                if (type.equalsIgnoreCase("images")) {
                    finalFile = compressImage(file);
                }
//            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(context, "Failed to compress file", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.GONE);
            return;
        }

        if (finalFile.length() > maxSize) {
            Toast.makeText(context, "File too large even after compression (max 5 MB)", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.GONE);
            return;
        }

        RequestBody requestFile = RequestBody.create(
                MediaType.parse("*/*"),
                finalFile
        );

        MultipartBody.Part body = MultipartBody.Part.createFormData("file", finalFile.getName(), requestFile);

        File finalFile1 = finalFile;
        apiService.uploadMedia(body, type).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    String mediaUrl = response.body().get("url");
                    sendMediaMessage(mediaUrl, messageType, finalFile1.getName(), finalFile1.length());
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Log.e("Upload Error", t.getMessage());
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
        runOnUiThread(() -> {
            messageList.add(message);
            messagesAdapter.notifyItemInserted(messageList.size() - 1);
            recyclerView.scrollToPosition(messageList.size() - 1);
            nestedscrl.post(() ->
                    nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
            );
            progressBar.setVisibility(View.GONE);

        });
        Handler handler = new Handler(Looper.getMainLooper());
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                // Code to run after 2 seconds
                loadMessagesUpdate();
            }
        }, 5000);  // 2000 milliseconds = 2 seconds


        long currentUserId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();
        long senderId = message.getSenderId();

        Log.d("IDS", String.valueOf("Current User ID: " + currentUserId + " Sender ID: " + senderId + ",Reciever Id:"+receiverId));
        Activity currentActivity = MyApplication.getCurrentActivity();
        if (currentActivity != null) {
            String activityName = currentActivity.getClass().getSimpleName();
            // For example:
            if (activityName.equals("ChatActivity") && senderId!= currentUserId) {
                apiService.markChatMessagesRead(chatId, currentUserId)
                        .enqueue(new Callback<Void>() {
                            @Override
                            public void onResponse(Call<Void> call, Response<Void> response) {
                                // On success, update chat object's unreadCount to 0 and refresh UI
//                                notifyDataSetChanged();  // or update specific item


                            }

                            @Override
                            public void onFailure(Call<Void> call, Throwable t) {
                                // Handle failure, maybe log or show message

                                loadMessagesUpdate();
                            }
                        });
            }
        }
//        final boolean finalIsOpen = isOpen1;
//        runOnUiThread(() -> {
////                    if(!finalIsOpen){
////                        message.setStatus(Message.MessageStatus.READ);
////                    }
//                    messageList.add(message);
//                    messagesAdapter.notifyItemInserted(messageList.size() - 1);
//                    recyclerView.scrollToPosition(messageList.size() - 1);
//                    progressBar.setVisibility(View.GONE);
//
//        });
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
            startAudioCall();
            return true;
        } else if (id == R.id.action_video_call) {
            startVideoCall();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRepeatingTask();
    }


    @Override
    protected void onResume() {
        super.onResume();

        // 1. Start polling for messages (existing logic)
        startRepeatingTask();

        // 2. CRITICAL FIX: Check WebSocket Connection
        // If we are offline, force a reconnect immediately so calls will work.
        if (!WebSocketClient.getInstance().isConnected()) {
            Log.d(TAG, "ChatActivity: WebSocket disconnected, reconnecting...");
            WebSocketClient.getInstance().reconnect();
            updateConnectionUI(false); // Show "Offline" temporarily
        } else {
            updateConnectionUI(true);  // Show "Online"
        }

        // 3. Re-verify Signaling Client for WebRTC
        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
        if (signalingClient != null && !signalingClient.isConnected()) {
            // If using a custom resubscribe method we added earlier
            signalingClient.resubscribe();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopRepeatingTask(); // Save battery/resources
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRepeatingTask();
    }


}
