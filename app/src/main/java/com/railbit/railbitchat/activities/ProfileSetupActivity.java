package com.railbit.railbitchat.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.PermissionUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.utils.UriUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileSetupActivity extends AppCompatActivity {

    private ImageView ivProfile;
    private EditText etName, etEmail;
    private Button btnComplete;
    private ProgressBar progressBar;
    private String phoneNumber;
    private String profilePictureBase64 = "";
    private Uri profileImageUri;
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

    private void setupActivityResultLaunchers() {
        galleryPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        profileImageUri = result.getData().getData();
                        if (profileImageUri != null) {
                            Glide.with(this)
                                    .load(profileImageUri)
                                    .circleCrop()
                                    .into(ivProfile);
                            convertImageToBase64(profileImageUri);
                        }
                    }
                }
        );

        cameraPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Bitmap bitmap = (Bitmap) result.getData().getExtras().get("data");
                        if (bitmap != null) {
                            // Save bitmap to Uri
                            profileImageUri = UriUtils.getImageUri(this, bitmap); // You will need a helper function like this below
                            Glide.with(this)
                                    .load(profileImageUri)
                                    .circleCrop()
                                    .into(ivProfile);
                            convertImageToBase64(profileImageUri);
                        }
                    }
                }
        );
    }

    private void setupListeners() {
        ivProfile.setOnClickListener(v -> selectProfileImage());
        btnComplete.setOnClickListener(v -> completeProfile());
    }

    private void selectProfileImage() {
        if (!PermissionUtils.checkCameraPermission(this) ||
                !PermissionUtils.checkStoragePermission(this)) {
            PermissionUtils.requestCameraPermission(this);
            PermissionUtils.requestStoragePermission(this);
            return;
        }

        // Show simple chooser between camera and gallery
        String[] options = {"Camera", "Gallery"};
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Select Image Source")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) openCamera();
                    else openGallery();
                })
                .show();
    }

    private void openGallery() {
        Intent galleryIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryIntent.setType("image/*");
        galleryPickerLauncher.launch(galleryIntent);
    }

    private void openCamera() {
        Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        cameraPickerLauncher.launch(cameraIntent);
    }

    private void convertImageToBase64(Uri imageUri) {
        try {
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imageUri);
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            profilePictureBase64 = android.util.Base64.encodeToString(byteArray, android.util.Base64.DEFAULT);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void completeProfile() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("Name is required");
            etName.requestFocus();
            return;
        }

        showLoading();

        if (profileImageUri != null) {
            uploadProfilePicture(name, email);
        } else {
            registerUser(name, email, "");
        }
    }

    private void uploadProfilePicture(String name, String email) {
        try {
            File file = new File(profileImageUri.getPath());
            RequestBody requestFile = RequestBody.create(MediaType.parse("image/*"), file);
            MultipartBody.Part body = MultipartBody.Part.createFormData("file", file.getName(), requestFile);

            // Upload file logic here (depending on your backend)
            // For now, proceed with Base64 upload
            registerUser(name, email, profilePictureBase64);
        } catch (Exception e) {
            e.printStackTrace();
            registerUser(name, email, "");
        }
    }

    private void registerUser(String name, String email, String profilePicture) {
        Map<String, String> request = new HashMap<>();
        request.put("phoneNumber", phoneNumber);
        request.put("name", name);
        request.put("email", email);
        request.put("profilePicture", profilePicture);

        apiService.register(request).enqueue(new Callback<ApiService.AuthResponse>() {
            @Override
            public void onResponse(Call<ApiService.AuthResponse> call, Response<ApiService.AuthResponse> response) {
                hideLoading();
                if (response.isSuccessful() && response.body() != null) {
                    ApiService.AuthResponse authResponse = response.body();
                    User user = authResponse.getUser();

                    SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(ProfileSetupActivity.this);
                    prefsManager.saveToken(authResponse.getToken());
                    prefsManager.saveUserData(
                            user.getId(),
                            user.getName(),
                            user.getPhoneNumber(),
                            user.getEmail(),
                            user.getProfilePicture()
                    );

                    Toast.makeText(ProfileSetupActivity.this, "Profile created successfully", Toast.LENGTH_SHORT).show();

                    Intent intent = new Intent(ProfileSetupActivity.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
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

    private void showLoading() {
        progressBar.setVisibility(android.view.View.VISIBLE);
        btnComplete.setEnabled(false);
    }

    private void hideLoading() {
        progressBar.setVisibility(android.view.View.GONE);
        btnComplete.setEnabled(true);
    }
}
