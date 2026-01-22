package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.Activity;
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
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.MessagesAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.models.Group;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.response.ApiResponse;
import com.railbit.railbitchat.response.UploadResponse;
import com.railbit.railbitchat.utils.FileUtils;
import com.railbit.railbitchat.utils.LongKeyEncryptionUtil;
import com.railbit.railbitchat.utils.PermissionUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.utils.MessageDiffCallback;
import com.railbit.railbitchat.utils.Constants;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import de.hdodenhof.circleimageview.CircleImageView;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GroupChatActivity extends AppCompatActivity implements com.railbit.railbitchat.group.SignalingClient.Listener{

    private Long groupId;
    private String groupName;
    private String groupIconUrl;

    private TextView tvGroupName;
    private ImageView ivSend, ivAttach, ivAddMember,ivEditGroup,ivCallGroup;
    private CircleImageView ivGroupIcon;
    private EditText etMessage;
    private RecyclerView recyclerView;
    private ProgressBar progressBar;

    private MessagesAdapter messagesAdapter;
    private List<Message> messageList;
    private ApiService apiService;

    private Activity activity;
    private Uri cameraImageUri;

    private Long userId;

    private NestedScrollView nestedscrl;

    private static final int PICK_DOCUMENT_REQUEST_CODE = 101;

    private static final int REQUEST_CAMERA = 201;
    private static final int REQUEST_GALLERY = 202;
    private static final int REQUEST_AUDIO = 203;
    private static final int REQUEST_VIDEO = 204;

    private static final String TAG = "GroupChatActivity";

    // Polling handler (same pattern as ChatActivity)
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable runnable = new Runnable() {
        @Override
        public void run() {
            if (groupId != null && groupId != -1) {
                isUserAdmin();
                loadGroupMessagesUpdate();
                markMessagesAsRead();
            }
            handler.postDelayed(this, 5000);
        }
    };

    private void startRepeatingTask() {
        runnable.run();
    }

    private void stopRepeatingTask() {
        handler.removeCallbacks(runnable);
    }

    private Long currentUserId;

    private com.railbit.railbitchat.group.SignalingClient signalingClient;
    private boolean isConnected = false;
    private String token;

    private String targetUserIds="";

    private List<User> allMembers =  new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_chat);

        activity = this;

        userId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();
        currentUserId = userId;
        if (getIntent() != null) {
            groupId = getIntent().getLongExtra("groupId", -1);
            groupName = getIntent().getStringExtra("groupName");
            groupIconUrl = getIntent().getStringExtra("groupIcon");
        }
        connect();
        initViews();
        setupRecyclerView();
        setupListeners();
        loadGroupMessages();
        isUserAdmin();
        subscribeToGroupMessages();
    }
    private void connect(){
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);
        token = prefsManager.getToken();
        signalingClient = com.railbit.railbitchat.group.SignalingClient.getInstance();
        signalingClient.setListener(this);
        currentUserId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();
        if (currentUserId != null && token != null) {
            signalingClient.init(String.valueOf(currentUserId), token);
        }

    }

    @Override
    public void onConnectionEstablished() {
        isConnected = true;
        runOnUiThread(() ->
                Toast.makeText(this, "Group Server Connected!", Toast.LENGTH_SHORT).show()
        );
    }

    @Override
    public void onMessageReceived(com.railbit.railbitchat.group.SignalingClient.SignalMessage msg) {
        runOnUiThread(() -> {
            if (msg == null) return;
            Log.d("Dashboard", "Msg: " + msg.type + " from " + msg.fromUserId);
            nestedscrl.post(() ->
                    nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
            );
            if ("CALL_INVITE".equals(msg.type)) {
                try {
                    String roomId = null;

                    // 1. Priority: Check top-level roomId (Used for Group Calls from Backend)
                    if (msg.roomId != null && !msg.roomId.isEmpty()) {
                        roomId = msg.roomId;
                    }

                    // 2. Fallback: Check payload (Used for legacy/direct calls)
                    if (roomId == null && msg.payload != null && !msg.payload.isEmpty()) {
                        try {
                            JSONObject json = new JSONObject(msg.payload);
                            roomId = json.optString("roomId");
                        } catch (Exception e) {
                            Log.w("Dashboard", "Payload was not JSON or empty: " + e.getMessage());
                        }
                    }

                    // 3. Final Check
                    if (roomId != null && !roomId.isEmpty()) {
                        Log.d("Dashboard", "Incoming Call from: " + msg.fromUserId + " Room: " + roomId);
                        Intent intent = new Intent(this, com.railbit.railbitchat.group.IncomingCallActivity.class);
                        intent.putExtra("roomId", roomId);
                        intent.putExtra("fromUserId", msg.fromUserId);
                        startActivity(intent);
                    } else {
                        Log.e("Dashboard", "ERROR: Invite received but RoomID is missing.");
                    }

                } catch (Exception e) {
                    Log.e("Dashboard", "Error processing invite: " + e.getMessage());
                    e.printStackTrace();
                }
            }
        });
    }


    private void initViews() {
        tvGroupName = findViewById(R.id.tvGroupName);
        ivGroupIcon = findViewById(R.id.ivGroupIcon);
        ivSend = findViewById(R.id.ivSend);
        ivAttach = findViewById(R.id.ivAttach);
        ivCallGroup = findViewById(R.id.ivCallGroup);
        ivAddMember = findViewById(R.id.ivAddMember);
        ivEditGroup = findViewById(R.id.ivEditGroup);
        nestedscrl = findViewById(R.id.nestedscrl);
        nestedscrl.post(() ->
                nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
        );
        etMessage = findViewById(R.id.etMessage);
        recyclerView = findViewById(R.id.recyclerView);
        progressBar = findViewById(R.id.progressBar);

        messageList = new ArrayList<>();
        apiService = ApiClient.getApiService(this);


        loadGroups();
    }

    private void setupRecyclerView() {
        messagesAdapter = new MessagesAdapter(
                this,
                messageList,
                () -> {
//                    loadGroupMessagesUpdate();
                }
        );

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);

        recyclerView.setLayoutManager(layoutManager);
        recyclerView.setItemAnimator(null);
        recyclerView.setHasFixedSize(true);
        recyclerView.setAdapter(messagesAdapter);
    }

    private void setupListeners() {
        ivSend.setOnClickListener(v -> sendTextMessage());
        ivAttach.setOnClickListener(v -> showAttachmentOptions());
        ivAddMember.setOnClickListener(v -> openAddMemberActivity());
        ivEditGroup.setOnClickListener(v -> openGroupManagementActivity());
        tvGroupName.setOnClickListener(v -> openAddMember());
        ivGroupIcon.setOnClickListener(v -> openAddMember());
        ivCallGroup.setOnClickListener(v -> groupCall());
    }

    private void groupCall() {
        String csv = targetUserIds.trim();
        if (csv.isEmpty()) {
            Toast.makeText(this, "Enter callee ID", Toast.LENGTH_SHORT).show();
            return;
        }

        // Generate the Room ID HERE so both sides match
        String tempRoomId = UUID.randomUUID().toString();

        Log.d("Dashboard", "Sending invite to: " + csv + " with RoomID: " + tempRoomId);

        // FIX: Send the invite using the generated RoomID
        signalingClient.sendInvite(csv, tempRoomId);

        Intent i = new Intent(this, com.railbit.railbitchat.group.VideoCallActivity.class);
        i.putExtra("roomId", tempRoomId);
        i.putExtra("isCaller", true);
        i.putExtra("calleeCsv", csv);
        i.putExtra("remoteUserId", csv); // This provides the "toUser" for the OFFER and ICE candidates

        startActivity(i);
    }

    private void openGroupManagementActivity() {
        Intent intent = new Intent(this, GroupManagementActivity.class);
        intent.putExtra("groupId", groupId);
        intent.putExtra("groupName",groupName);
        startActivity(intent);
    }

    /* ------------------ LOAD MESSAGES (INITIAL + UPDATE) ------------------ */

    private void loadGroupMessages() {
        if (groupId == null || groupId == -1) return;

        if (messageList.isEmpty()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        apiService.getGroupMessages(groupId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    List<Message> newMessages = response.body();

                    MessageDiffCallback diffCallback = new MessageDiffCallback(messageList, newMessages);
                    DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(diffCallback);

                    messageList.clear();
                    messageList.addAll(newMessages);

                    diffResult.dispatchUpdatesTo(messagesAdapter);

                    if (!messageList.isEmpty()) {
                        recyclerView.scrollToPosition(messageList.size() - 1);
                        nestedscrl.post(() ->
                                nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
                        );
                    }

                    markMessagesAsRead();
                }
            }

            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(GroupChatActivity.this, "Failed to load messages", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadGroupMessagesUpdate() {
        if (groupId == null || groupId == -1) return;

        apiService.getGroupMessages(groupId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Message> newMessages = response.body();

                    MessageDiffCallback diffCallback = new MessageDiffCallback(messageList, newMessages);
                    DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(diffCallback);

                    messageList.clear();
                    messageList.addAll(newMessages);
                    diffResult.dispatchUpdatesTo(messagesAdapter);
                }
            }

            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                // ignore, optional log
            }
        });
    }

    /* ------------------ WEBSOCKET SUBSCRIPTION ------------------ */

    private void subscribeToGroupMessages() {
        if (groupId == null || groupId == -1) return;

        WebSocketClient.getInstance().subscribeToGroup(groupId, message -> runOnUiThread(() -> {
            // Add new message from WebSocket and also optionally re-sync from server
            messageList.add(message);
            messagesAdapter.notifyItemInserted(messageList.size() - 1);
            recyclerView.scrollToPosition(messageList.size() - 1);
            nestedscrl.post(() ->
                    nestedscrl.scrollTo(0, nestedscrl.getChildAt(0).getHeight())
            );
            markMessagesAsRead();
            // optional: small delayed pull to sync status / server ordering
            Handler h = new Handler(Looper.getMainLooper());
            h.postDelayed(this::loadGroupMessagesUpdate, 3000);
        }));
    }

    /* ------------------ SEND TEXT MESSAGE ------------------ */

    private void sendTextMessage() {
        String msg = etMessage.getText().toString().trim();
        if (msg.isEmpty()) return;
        if (groupId == null || groupId == -1) return;

        
        Message message = new Message();
        message.setGroupId(groupId);
        message.setSenderId(SharedPrefsManager.getInstance(this).getUserId());
        Long key = groupId + message.getSenderId();
        message.setContent(LongKeyEncryptionUtil.encrypt(msg,key));
        message.setMessageType(Message.MessageType.TEXT);


        // send via WebSocket
        WebSocketClient.getInstance().sendMessage(message);
        etMessage.setText("");
        // let WebSocket/polling own the final list; if you want instant echo, you can uncomment:
        // messageList.add(message);
        // messagesAdapter.notifyItemInserted(messageList.size() - 1);
        // recyclerView.scrollToPosition(messageList.size() - 1);
    }

    /* ------------------ ATTACHMENTS UI ------------------ */

    private void showAttachmentOptions() {
        String[] options = {"Camera", "Gallery", "Document", "Audio", "Video"};

        androidx.appcompat.app.AlertDialog.Builder builder =
                new androidx.appcompat.app.AlertDialog.Builder(this);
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

        startActivityForResult(cameraIntent, REQUEST_CAMERA);
    }

    private void openGallery() {
        if (!PermissionUtils.checkStoragePermission(activity)) {
            PermissionUtils.requestStoragePermission(activity);
            return;
        }

        Intent galleryIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryIntent.setType("image/*");
        if (galleryIntent.resolveActivity(getPackageManager()) != null) {
            activity.startActivityForResult(galleryIntent, REQUEST_GALLERY);
        } else {
            Toast.makeText(this, "No gallery app found", Toast.LENGTH_SHORT).show();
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
        activity.startActivityForResult(intent, REQUEST_AUDIO);
    }

    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        activity.startActivityForResult(intent, REQUEST_VIDEO);
    }

    /* ------------------ MEDIA COMPRESS + UPLOAD (REUSABLE) ------------------ */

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
        } while (baos.size() > 2 * 1024 * 1024 && quality > 30);

        File compressed = new File(getCacheDir(), "compressed_" + originalFile.getName());
        FileOutputStream fos = new FileOutputStream(compressed);
        fos.write(baos.toByteArray());
        fos.close();

        return compressed;
    }

    private void uploadMedia(Uri fileUri, String type, Message.MessageType messageType) {
        progressBar.setVisibility(View.VISIBLE);

        File file = FileUtils.getFileFromUri(this, fileUri);
        if (file == null) {
            Toast.makeText(this, "Failed to get file", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.GONE);
            return;
        }

        long maxSize = 5 * 1024 * 1024; // 5 MB
        File finalFile = file;

        try {
            if (type.equalsIgnoreCase("images")) {
                finalFile = compressImage(file);
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to compress file", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.GONE);
            return;
        }

        if (finalFile.length() > maxSize) {
            Toast.makeText(this, "File too large even after compression (max 5 MB)", Toast.LENGTH_SHORT).show();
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
                } else {
                    Toast.makeText(GroupChatActivity.this, "Upload failed", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(GroupChatActivity.this, "Upload failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendMediaMessage(String mediaUrl, Message.MessageType messageType,
                                  String fileName, long fileSize) {
        if (groupId == null || groupId == -1) return;

        Message message = new Message();
        message.setGroupId(groupId);
        message.setMessageType(messageType);
        message.setMediaUrl(mediaUrl);
        message.setFileName(fileName);
        message.setMediaSize(fileSize);
        message.setSenderId(SharedPrefsManager.getInstance(this).getUserId());

        WebSocketClient.getInstance().sendMessage(message);

        // again, you can optionally echo locally:
        // messageList.add(message);
        // messagesAdapter.notifyItemInserted(messageList.size() - 1);
        // recyclerView.scrollToPosition(messageList.size() - 1);
    }

    /* ------------------ ACTIVITY RESULT ------------------ */

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CAMERA && resultCode == RESULT_OK) {
            uploadMedia(cameraImageUri, "images", Message.MessageType.IMAGE);
            return;
        }

        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri fileUri = data.getData();

            switch (requestCode) {
                case REQUEST_GALLERY:
                    uploadMedia(fileUri, "images", Message.MessageType.IMAGE);
                    break;
                case PICK_DOCUMENT_REQUEST_CODE:
                    uploadMedia(fileUri, "documents", Message.MessageType.DOCUMENT);
                    break;
                case REQUEST_AUDIO:
                    uploadMedia(fileUri, "audio", Message.MessageType.AUDIO);
                    break;
                case REQUEST_VIDEO:
                    uploadMedia(fileUri, "videos", Message.MessageType.VIDEO);
                    break;
            }
        }
    }

    /* ------------------ NAVIGATION / LIFECYCLE ------------------ */

    private void openAddMember() {
        Intent intent = new Intent(this, GroupMemberManagementActivity.class);
        intent.putExtra("groupId", groupId);
        intent.putExtra("groupName",groupName);
        startActivity(intent);
    }

    private void openAddMemberActivity() {
        Intent intent = new Intent(this, AddMemberActivity.class);
        intent.putExtra("groupId", groupId);
        intent.putExtra("groupName",groupName);
        startActivity(intent);
    }

    private void loadGroups() {
        if (userId == null || groupId==null) {
            Toast.makeText(getApplicationContext(),"Server error with group loading... ",Toast.LENGTH_SHORT).show();
            return;
        }

        apiService.getGroupById(groupId,userId).enqueue(new Callback<Group>() {
            @Override
            public void onResponse(Call<Group> call, Response<Group> response) {

                if (response.isSuccessful() && response.body() != null) {
                    Group group = response.body();
                    allMembers.clear();
                    allMembers.addAll(group.getMembers());
                    allMembers.addAll(group.getAdmins());

// 1. Remove current user from the list
                    for (int i = 0; i < allMembers.size(); i++) {
                        // Assuming User object has getId() or getUserId() method
                        if (allMembers.get(i).getId().equals(userId)) {
                            allMembers.remove(i);
                            i--; // Adjust index after removal
                        }
                    }

// 2. Generate comma-separated string of IDs (Handling duplicates)
                    StringBuilder sb = new StringBuilder();
                    Set<Long> uniqueIds = new HashSet<>();

                    for (User member : allMembers) {
                        Long mId = member.getId();
                        if (!uniqueIds.contains(mId)) {
                            if (sb.length() > 0) {
                                sb.append(",");
                            }
                            sb.append(mId);
                            uniqueIds.add(mId);
                        }
                    }

// This is the string you wanted: "2,3,4"
                    targetUserIds = sb.toString();
                    loadGroupData(group);
                } else {
                    Toast.makeText(getApplicationContext(), "Failed to load groups", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Group> call, Throwable t) {
                Log.d("Error", "Network error: " + t.getMessage());
                Toast.makeText(getApplicationContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
    private void loadGroupData(Group group){
        if (groupId == null || groupId == -1) return;
        tvGroupName.setText(group.getName());
        if (group.getGroupIcon() != null && !group.getGroupIcon().isEmpty()) {

            Glide.with(getApplicationContext())
                    .load(Constants.BASE_URL_ONE + group.getGroupIcon())
                    .placeholder(R.drawable.ic_whatsapp_logo)
                    .dontAnimate()                     // important with CircleImageView
                    .override(200, 200)                // or your desired size
                    .centerCrop()                      // keeps aspect ratio, fills 40dp circle
                    .format(DecodeFormat.PREFER_ARGB_8888) // better quality than RGB_565
                    .into(ivGroupIcon);

        }else{
            Glide.with(this)
                    .load(R.drawable.ic_whatsapp_logo)
                    .placeholder(R.drawable.ic_whatsapp_logo)
                    .circleCrop()
                    .into(ivGroupIcon);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRepeatingTask();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (signalingClient != null) {
            signalingClient.setListener(this);
        }

        startRepeatingTask();
        // If you need to re-subscribe or reconnect WebSocket, do it here similar to ChatActivity
        if (!WebSocketClient.getInstance().isConnected()) {
            WebSocketClient.getInstance().reconnect();
        }

        markMessagesAsRead();
        loadGroups();
    }

    private void markMessagesAsRead() {
        if (userId == null || groupId==null) {
            Toast.makeText(getApplicationContext(),"Server error with group loading... ",Toast.LENGTH_SHORT).show();
            return;
        }

        apiService.markGroupMessagesAsRead(groupId,userId).enqueue(new Callback<ApiResponse>() {
            @Override
            public void onResponse(Call<ApiResponse> call, Response<ApiResponse> response) {

                if (response.isSuccessful() && response.body() != null) {
                } else {
                    Toast.makeText(getApplicationContext(), "Failed to load groups", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse> call, Throwable t) {
                Log.d("Error", "Network error: " + t.getMessage());
                Toast.makeText(getApplicationContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void isUserAdmin(){
        if (groupId == null || userId == null) {
            Log.e("AdminCheck", "Null IDs!");
            return;
        }
        apiService.isMemberAdmin(groupId, userId)
                .enqueue(new Callback<Boolean>() {
                    @Override
                    public void onResponse(Call<Boolean> call, Response<Boolean> response) {
                        if (response.isSuccessful()) {
                            boolean isAdmin = response.body();
                            if(isAdmin){
                                ivAddMember.setVisibility(View.VISIBLE);
                                ivEditGroup.setVisibility(View.VISIBLE);
                            }else{
                                ivAddMember.setVisibility(View.GONE);
                                ivEditGroup.setVisibility(View.GONE);
                            }
                            Log.d("AdminCheck", "User is admin: " + isAdmin);
                        }else{
                            Log.d("AdminCheck", "User is admin: errot");
                        }
                    }

                    @Override
                    public void onFailure(Call<Boolean> call, Throwable t) {
                        Log.e("AdminCheck", "Error", t);
                    }
                });

    }

//    private void markMessagesAsRead() {
//        if (groupId == null || groupId == -1) return;
//
//        long userId = SharedPrefsManager.getInstance(this).getUserId();
////
////        apiService.markGroupChatMessagesRead(groupId, userId).enqueue(new Callback<Void>() {
////            @Override
////            public void onResponse(Call<Void> call, Response<Void> response) {
////                // Success: Messages marked as read on server
////                Toast.makeText(getApplicationContext(),"Read",Toast.LENGTH_SHORT).show();
////            }
////
////            @Override
////            public void onFailure(Call<Void> call, Throwable t) {
////                // Failure: Could not mark as read
////                Toast.makeText(getApplicationContext(),"Fail",Toast.LENGTH_SHORT).show();
////            }
////        });
//    }


    @Override
    protected void onPause() {
        super.onPause();
        stopRepeatingTask();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRepeatingTask();
    }
}
