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
import android.provider.MediaStore;
import android.util.Log;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.RegisterRequest;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileSetupActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;

    private ImageView ivProfile;
    private EditText etName, etEmail;
    private Button btnComplete;
    private ProgressBar progressBar;

    private Uri profileImageUri;
    private String phoneNumber;
    private String profilePictureBase64 = "";

    private ApiService apiService;

    private ActivityResultLauncher<Intent> galleryPickerLauncher;
    private ActivityResultLauncher<Intent> cameraPickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile_setup);

        phoneNumber = getIntent().getStringExtra("phoneNumber");

        initViews();
        setupActivityResultLaunchers();
        setupListeners();
    }

    private void initViews() {
        ivProfile = findViewById(R.id.ivProfile);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        btnComplete = findViewById(R.id.btnComplete);
        progressBar = findViewById(R.id.progressBar);
        apiService = ApiClient.getApiService(this);
    }

    private void setupListeners() {
        ivProfile.setOnClickListener(v -> selectProfileImage());
        btnComplete.setOnClickListener(v -> completeProfile());
    }

    /** ---------------------------------
     * Image Picker + Camera Launchers
     * --------------------------------- */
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
                                throw new RuntimeException(e);
                            }
                        }
                    }
                });
    }

    /** ---------------------------------
     * Image Selection Flow
     * --------------------------------- */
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

    /** ---------------------------------
     * Permission Handling
     * --------------------------------- */
    private boolean checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+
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

    /** ---------------------------------
     * Image Conversion Helpers
     * --------------------------------- */
    private void convertImageToBase64(Uri uri) {
        try {
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            convertBitmapToBase64(bitmap);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void convertBitmapToBase64(Bitmap bitmap) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        byte[] imageBytes = baos.toByteArray();
        profilePictureBase64 = compressImageBase64(android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP));
    }

    private Uri getImageUri(Bitmap bitmap) {
        String path = MediaStore.Images.Media.insertImage(getContentResolver(), bitmap, "profile", null);
        return Uri.parse(path);
    }

    private void displayImage(Uri uri) {
        Glide.with(this).load(uri).circleCrop().into(ivProfile);
    }

    /** ---------------------------------
     * Register User Logic
     * --------------------------------- */
    private void completeProfile() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("Name is required");
            etName.requestFocus();
            return;
        }

        showLoading();
        registerUser(name, email, profilePictureBase64);
    }

    private void registerUser(String name, String email, String profilePicture) {
        RegisterRequest request = new RegisterRequest(phoneNumber, name, email, profilePicture);
        Log.d("ProfileSetup", "Registering: " + name + ", " + email + ", " + phoneNumber);

        apiService.register(request).enqueue(new Callback<ApiService.AuthResponse>() {
            @Override
            public void onResponse(Call<ApiService.AuthResponse> call, Response<ApiService.AuthResponse> response) {
                hideLoading();
                if (response.isSuccessful() && response.body() != null) {
                    ApiService.AuthResponse authResponse = response.body();
                    User user = authResponse.getUser();

                    SharedPrefsManager prefs = SharedPrefsManager.getInstance(ProfileSetupActivity.this);
                    long expiryTime = System.currentTimeMillis() + 86400000;
//                    long expiryTime = System.currentTimeMillis() + 12000;
                    prefs.saveToken(authResponse.getToken(),expiryTime);
                    prefs.saveUserDataUpdate(
                            user.getId(),
                            user.getName(),
                            user.getPhoneNumber(),
                            user.getEmail(),
                            "Hey there! I am using RailChat.",
                            user.getProfilePicture()
                    );

                    Toast.makeText(ProfileSetupActivity.this, "Profile created successfully!", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(ProfileSetupActivity.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                } else {
                    Toast.makeText(ProfileSetupActivity.this, "Failed to create profile", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiService.AuthResponse> call, Throwable t) {
                hideLoading();
                Toast.makeText(ProfileSetupActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** ---------------------------------
     * Loading Helpers
     * --------------------------------- */
    private void showLoading() {
        progressBar.setVisibility(android.view.View.VISIBLE);
        btnComplete.setEnabled(false);
    }

    private void hideLoading() {
        progressBar.setVisibility(android.view.View.GONE);
        btnComplete.setEnabled(true);
    }

    private String compressImageBase64(String base64Input) throws IOException {
        // Decode the input Base64 string to byte array
        byte[] decodedBytes = android.util.Base64.decode(base64Input, android.util.Base64.DEFAULT);

        // Decode byte array to Bitmap with bounds only, to get dimensions
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length, options);

        int actualWidth = options.outWidth;
        int actualHeight = options.outHeight;

        int maxWidth = 1280;
        int maxHeight = 1280;

        int scale = 1;
        while ((actualWidth / scale) > maxWidth || (actualHeight / scale) > maxHeight) {
            scale *= 2;
        }

        // Decode bitmap with sample size for compression
        BitmapFactory.Options finalOptions = new BitmapFactory.Options();
        finalOptions.inSampleSize = scale;

        Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length, finalOptions);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int quality = 90;

        do {
            baos.reset();
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos);
            quality -= 5;
        } while (baos.size() > 2 * 1024 * 1024 && quality > 30);  // target ~2MB

        // Convert compressed image to Base64 string
        byte[] compressedBytes = baos.toByteArray();
        String base64Output = android.util.Base64.encodeToString(compressedBytes, android.util.Base64.DEFAULT);

        return base64Output;
    }


}
