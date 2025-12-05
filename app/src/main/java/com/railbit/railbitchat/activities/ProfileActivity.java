package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.MenuItem;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DecodeFormat;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.utils.Utils;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import de.hdodenhof.circleimageview.CircleImageView;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private CircleImageView ivProfile;
    private TextView tvPhone;
    private EditText etName, etEmail, etAbout;
    private Button btnUpdate;

    private String profilePictureBase64 = "";
    private Uri profileImageUri;
    private ActivityResultLauncher<Intent> galleryPickerLauncher;
    private ActivityResultLauncher<Intent> cameraPickerLauncher;

    private ApiService apiService;

    private ProgressBar progressBar;

    private static final int PERMISSION_REQUEST_CODE = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        initViews();
        setupToolbar();
        setupActivityResultLaunchers();
        loadUserData();

        ivProfile.setOnClickListener(v -> selectProfileImage());

        btnUpdate.setOnClickListener(v -> updateProfile());
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        ivProfile = findViewById(R.id.ivProfile);
        tvPhone = findViewById(R.id.tvPhone);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etAbout = findViewById(R.id.etAbout);
        btnUpdate = findViewById(R.id.btnUpdate);
        progressBar = findViewById(R.id.progressBar);
        apiService = ApiClient.getApiService(this);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Profile");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void loadUserData() {
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);

        etName.setText(prefsManager.getUserName());
        tvPhone.setText(prefsManager.getUserPhone());
        etEmail.setText(prefsManager.getUserEmail());
        etAbout.setText(prefsManager.getUserAbout());

        String profilePic = prefsManager.getUserProfile();

        if (profilePic != null && !profilePic.isEmpty()) {
            Glide.with(this)
                    .load(Constants.BASE_URL_ONE + profilePic)
                    .placeholder(R.drawable.ic_default_profile)
                    .circleCrop()
                    .into(ivProfile);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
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
        Glide.with(this).load(uri).circleCrop().into(ivProfile);
    }


    private void updateProfile() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String about = etAbout.getText().toString().trim();

        if (name.isEmpty()) {
            Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show();
            return;
        }

        showLoading();

        SharedPrefsManager prefs = SharedPrefsManager.getInstance(this);
        Long userId = prefs.getUserId();

        User user = new User();
        user.setName(name);
        user.setAbout(about);
        user.setEmail(email);
        if(profileImageUri != null && !profilePictureBase64.isEmpty()){
            user.setProfilePicture(profilePictureBase64);
        }


        apiService.updateProfile(userId, user).enqueue(new Callback<User>() {
            @Override
            public void onResponse(Call<User> call, Response<User> response) {
                if (response.isSuccessful() && response.body() != null) {
                    User updatedUser = response.body();
                    onProfileUpdatedSuccess(updatedUser);
                    hideLoading();
                    Toast.makeText(ProfileActivity.this, "Profile uploaded successfully", Toast.LENGTH_SHORT).show();
                } else {
                    hideLoading();
                    Toast.makeText(ProfileActivity.this, "Failed to update profile", Toast.LENGTH_SHORT).show();
                }
            }
            @Override
            public void onFailure(Call<User> call, Throwable t) {
                hideLoading();
                Toast.makeText(ProfileActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }


    private void onProfileUpdatedSuccess(User updatedUser) {
        SharedPrefsManager prefs = SharedPrefsManager.getInstance(this);
        prefs.saveUserDataUpdate(
                updatedUser.getId(),
                updatedUser.getName(),
                updatedUser.getPhoneNumber(),
                updatedUser.getEmail(),
                updatedUser.getAbout(),
                updatedUser.getProfilePicture()
        );
        loadUserData();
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
