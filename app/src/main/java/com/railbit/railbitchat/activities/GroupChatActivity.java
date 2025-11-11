package com.railbit.railbitchat.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.gson.Gson;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.MessagesAdapter;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.models.Group;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.response.UploadResponse;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GroupChatActivity extends AppCompatActivity {

    private Long groupId;
    private String groupName;
    private String groupIconUrl;

    private TextView tvGroupName;
    private ImageView ivGroupIcon, ivSend, ivAttach, ivAddMember;
    private EditText etMessage;
    private RecyclerView recyclerView;

    private MessagesAdapter messagesAdapter;
    private List<Message> messageList;
    private ApiService apiService;

    private static final int PICK_DOCUMENT_REQUEST_CODE = 101;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_chat);

        if (getIntent() != null) {
            groupId = getIntent().getLongExtra("groupId", -1);
            groupName = getIntent().getStringExtra("groupName");
            groupIconUrl = getIntent().getStringExtra("groupIcon");
        }

        initViews();
        setupListeners();
        loadGroupMessages();
        subscribeToGroupMessages();
    }

    private void initViews() {
        tvGroupName = findViewById(R.id.tvGroupName);
        ivGroupIcon = findViewById(R.id.ivGroupIcon);
        ivSend = findViewById(R.id.ivSend);
        ivAttach = findViewById(R.id.ivAttach);
        ivAddMember = findViewById(R.id.ivAddMember);
        etMessage = findViewById(R.id.etMessage);
        recyclerView = findViewById(R.id.recyclerView);

        messageList = new ArrayList<>();
        messagesAdapter = new MessagesAdapter(this, messageList);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(messagesAdapter);

        tvGroupName.setText(groupName);
        Glide.with(this).load(groupIconUrl).placeholder(R.drawable.ic_whatsapp_logo).into(ivGroupIcon);

        apiService = ApiClient.getApiService(this);
    }

    private void setupListeners() {
        ivSend.setOnClickListener(v -> sendTextMessage());
        ivAttach.setOnClickListener(v -> pickDocument());
        ivAddMember.setOnClickListener(v -> openAddMember());
    }

    private void loadGroupMessages() {
        apiService.getGroupMessages(groupId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    messageList.clear();
                    messageList.addAll(response.body());
                    messagesAdapter.notifyDataSetChanged();
                    recyclerView.scrollToPosition(messageList.size() - 1);
                }
            }
            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                Toast.makeText(GroupChatActivity.this, "Failed to load messages", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void subscribeToGroupMessages() {
        WebSocketClient.getInstance().subscribeToGroup(groupId, message -> runOnUiThread(() -> {
            messageList.add(message);
            messagesAdapter.notifyItemInserted(messageList.size() - 1);
            recyclerView.scrollToPosition(messageList.size() - 1);
        }));
    }

    private void sendTextMessage() {
        String msg = etMessage.getText().toString().trim();
        if (msg.isEmpty()) return;

        Message message = new Message();
        message.setGroupId(groupId);
        message.setContent(msg);
        message.setMessageType(Message.MessageType.TEXT);
        message.setSenderId(SharedPrefsManager.getInstance(this).getUserId());

        WebSocketClient.getInstance().sendMessage(message);

        messageList.add(message);
        messagesAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
        etMessage.setText("");
    }

    private void pickDocument() {
        Intent intent = new Intent();
        intent.setType("*/*");
        intent.setAction(Intent.ACTION_GET_CONTENT);
        startActivityForResult(Intent.createChooser(intent,"Select document"), PICK_DOCUMENT_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_DOCUMENT_REQUEST_CODE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            uploadDocument(data.getData());
        }
    }

    private void uploadDocument(Uri uri) {
        try {
            // Convert Uri to File
            java.io.File file = com.railbit.railbitchat.utils.FileUtils.getFileFromUri(this, uri);
            RequestBody requestBody = RequestBody.create(MediaType.parse(getContentResolver().getType(uri)), file);
            MultipartBody.Part multipartBody = MultipartBody.Part.createFormData("file", file.getName(), requestBody);

            apiService.uploadDocument(multipartBody).enqueue(new Callback<UploadResponse>() {
                @Override
                public void onResponse(Call<UploadResponse> call, Response<UploadResponse> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        sendDocumentMessage(response.body().getUrl(), file.getName());
                    } else {
                        Toast.makeText(GroupChatActivity.this, "Upload failed", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<UploadResponse> call, Throwable t) {
                    Toast.makeText(GroupChatActivity.this, "Upload error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "File error", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendDocumentMessage(String url, String fileName) {
        Message message = new Message();
        message.setGroupId(groupId);
        message.setMessageType(Message.MessageType.DOCUMENT);
        message.setMediaUrl(url);
        message.setFileName(fileName);
        message.setSenderId(SharedPrefsManager.getInstance(this).getUserId());

        WebSocketClient.getInstance().sendMessage(message);
        messageList.add(message);
        messagesAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
    }

    private void openAddMember() {
        Intent intent = new Intent(this, GroupMemberManagementActivity.class);
        intent.putExtra("groupId", groupId);
        startActivity(intent);
    }
}
