package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DecodeFormat;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.Group;
import com.railbit.railbitchat.response.GroupDto;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.io.IOException;
import java.util.List;

import de.hdodenhof.circleimageview.CircleImageView;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GroupManagementActivity extends AppCompatActivity {
    private Long userId;
    private ApiService apiService;
    private Long groupId;

    private CircleImageView ivProfile;
    private EditText etName;
    private Button btnUpdate;

    private Group group;

    private String profilePictureBase64 = "";
    private Uri profileImageUri;
    private static final int PERMISSION_REQUEST_CODE = 101;

    private ActivityResultLauncher<Intent> galleryPickerLauncher;
    private ActivityResultLauncher<Intent> cameraPickerLauncher;

    private ProgressBar progressBar;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_management);

        if (getIntent() != null) {
            groupId = getIntent().getLongExtra("groupId", -1);
        }

        apiService = ApiClient.getApiService(this);
        userId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();
        ivProfile = findViewById(R.id.ivProfile);
        etName = findViewById(R.id.etName);
        btnUpdate = findViewById(R.id.btnUpdate);
        progressBar = findViewById(R.id.progressBar);
        ivProfile.setOnClickListener(v -> selectProfileImage());
        btnUpdate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                updateGroup();
            }
        });

        setupActivityResultLaunchers();
        loadGroups();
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
                    group = response.body();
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
        etName.setText(group.getName());
        if (group.getGroupIcon() != null && !group.getGroupIcon().isEmpty()) {
            Glide.with(getApplicationContext())
                    .load(Constants.BASE_URL_ONE + group.getGroupIcon())
                    .placeholder(R.drawable.ic_whatsapp_logo)
                    .dontAnimate()                     // important with CircleImageView
                    .override(200, 200)                // or your desired size
                    .centerCrop()                      // keeps aspect ratio, fills 40dp circle
                    .format(DecodeFormat.PREFER_ARGB_8888) // better quality than RGB_565
                    .into(ivProfile);
        }else{
            Glide.with(this)
                    .load(R.drawable.ic_whatsapp_logo)
                    .placeholder(R.drawable.ic_whatsapp_logo)
                    .circleCrop()
                    .into(ivProfile);
        }
    }

    private void setupActivityResultLaunchers() {
        galleryPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        profileImageUri = result.getData().getData();
                        if (profileImageUri != null) {
                            displayImage(profileImageUri);
                            convertImageToBase64(profileImageUri);
                        }
                    }
                });

        cameraPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Bitmap bitmap = (Bitmap) result.getData().getExtras().get("data");
                        if (bitmap != null) {
                            profileImageUri = getImageUri(bitmap);
                            displayImage(profileImageUri);
                            try {
                                convertBitmapToBase64(bitmap);
                            } catch (IOException e) {
                                e.printStackTrace();
                            }
                        }
                    }
                });
    }

    private void selectProfileImage() {
        if (!checkAndRequestPermissions()) return;

        String[] options = {"Camera", "Gallery"};
        new AlertDialog.Builder(this)
                .setTitle("Select Image Source")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) openCamera();
                    else openGallery();
                })
                .show();
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        galleryPickerLauncher.launch(intent);
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        cameraPickerLauncher.launch(intent);
    }

    private boolean checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.CAMERA, Manifest.permission.READ_MEDIA_IMAGES},
                        PERMISSION_REQUEST_CODE);
                return false;
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.CAMERA,
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        PERMISSION_REQUEST_CODE);
                return false;
            }
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            boolean allGranted = true;
            for (int res : grantResults) {
                if (res != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (!allGranted) {
                Toast.makeText(this, "Permissions are required to continue", Toast.LENGTH_SHORT).show();
            } else {
                selectProfileImage();
            }
        }
    }

    private void convertImageToBase64(Uri uri) {
        try {
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            convertBitmapToBase64(bitmap);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void convertBitmapToBase64(Bitmap bitmap) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        byte[] imageBytes = baos.toByteArray();
        profilePictureBase64 = android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP);
    }

    private Uri getImageUri(Bitmap bitmap) {
        String path = MediaStore.Images.Media.insertImage(getContentResolver(), bitmap, "profile", null);
        return Uri.parse(path);
    }

    private void displayImage(Uri uri) {

        Glide.with(getApplicationContext())
                .load(uri)
                .placeholder(R.drawable.ic_whatsapp_logo)
                .dontAnimate()                     // important with CircleImageView
                .override(200, 200)                // or your desired size
                .centerCrop()                      // keeps aspect ratio, fills 40dp circle
                .format(DecodeFormat.PREFER_ARGB_8888) // better quality than RGB_565
                .into(ivProfile);
    }

    private void updateGroup(){
        if(groupId==null){
            Toast.makeText(getApplicationContext(),"Invalid Group ",Toast.LENGTH_SHORT).show();
            return;
        }
        Group group = new Group();
        String name = etName.getText().toString().trim();
        group.setName(name);
        if(profileImageUri != null && !profilePictureBase64.isEmpty()){
            group.setGroupIcon(profilePictureBase64);
        }

        showLoading();
        apiService.updateGroup(groupId,group).enqueue(new Callback<Group>() {
            @Override
            public void onResponse(Call<Group> call, Response<Group> response) {
                hideLoading();
                if (response.isSuccessful() && response.body() != null) {
                    Group group1 = response.body();
                    loadGroupData(group1);
                    Toast.makeText(getApplicationContext(),"Updated Successfully",Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getApplicationContext(), "Failed to load groups", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Group> call, Throwable t) {
                Log.d("Error", "Network error: " + t.getMessage());
                hideLoading();
                Toast.makeText(getApplicationContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

    }

    private void showLoading() {
        if (progressBar != null) {
            progressBar.setVisibility(android.view.View.VISIBLE);
        }
        if (btnUpdate != null) {
            btnUpdate.setEnabled(false);
        }
    }

    private void hideLoading() {
        if (progressBar != null) {
            progressBar.setVisibility(android.view.View.GONE);
        }
        if (btnUpdate != null) {
            btnUpdate.setEnabled(true);
        }
    }
}