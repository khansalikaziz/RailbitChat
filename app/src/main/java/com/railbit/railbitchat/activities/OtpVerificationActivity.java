package com.railbit.railbitchat.activities;


import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.response.OtpResponse;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OtpVerificationActivity extends AppCompatActivity {

    private EditText etOtp1, etOtp2, etOtp3, etOtp4, etOtp5, etOtp6;
    private Button btnVerify;
    private TextView tvResendOtp, tvPhoneNumber;
    private ProgressBar progressBar;
    private String phoneNumber,otp;
    private ApiService apiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_otp_verification);

        phoneNumber = getIntent().getStringExtra("phoneNumber");
        otp = getIntent().getStringExtra("otp");


        initViews();
        setupOtpInputs();
        setupListeners();
    }

    private void initViews() {
        etOtp1 = findViewById(R.id.etOtp1);
        etOtp2 = findViewById(R.id.etOtp2);
        etOtp3 = findViewById(R.id.etOtp3);
        etOtp4 = findViewById(R.id.etOtp4);
        etOtp5 = findViewById(R.id.etOtp5);
        etOtp6 = findViewById(R.id.etOtp6);
        btnVerify = findViewById(R.id.btnVerify);
        tvResendOtp = findViewById(R.id.tvResendOtp);
        tvPhoneNumber = findViewById(R.id.tvPhoneNumber);
        progressBar = findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(this);

        tvPhoneNumber.setText("We sent a code to " + phoneNumber+"\nOTP : "+otp);
    }

    private void setupOtpInputs() {
        EditText[] otpFields = {etOtp1, etOtp2, etOtp3, etOtp4, etOtp5, etOtp6};

        for (int i = 0; i < otpFields.length; i++) {
            final int index = i;
            otpFields[i].addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (s.length() == 1 && index < otpFields.length - 1) {
                        otpFields[index + 1].requestFocus();
                    } else if (s.length() == 0 && index > 0) {
                        otpFields[index - 1].requestFocus();
                    }
                }

                @Override
                public void afterTextChanged(Editable s) {
                    // Auto-verify when all fields are filled
                    if (index == otpFields.length - 1 && s.length() == 1) {
                        verifyOtp();
                    }
                }
            });
        }
    }

    private void setupListeners() {
        btnVerify.setOnClickListener(v -> verifyOtp());
        tvResendOtp.setOnClickListener(v -> resendOtp());
    }

    private void verifyOtp() {
        String otp = etOtp1.getText().toString() +
                etOtp2.getText().toString() +
                etOtp3.getText().toString() +
                etOtp4.getText().toString() +
                etOtp5.getText().toString() +
                etOtp6.getText().toString();

        if (otp.length() < 6) {
            Toast.makeText(this, "Please enter complete OTP", Toast.LENGTH_SHORT).show();
            return;
        }

        showLoading();

        Map<String, String> request = new HashMap<>();
        request.put("phoneNumber", phoneNumber);
        request.put("otp", otp);
        Log.d("OTP,PHone",String.valueOf(otp)+","+phoneNumber);

        apiService.verifyOtp(request).enqueue(new Callback<ApiService.AuthResponse>() {
            @Override
            public void onResponse(Call<ApiService.AuthResponse> call, Response<ApiService.AuthResponse> response) {
                hideLoading();
                if (response.isSuccessful() && response.body() != null) {
                    ApiService.AuthResponse authResponse = response.body();

                    // Save token and user data
                    SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(OtpVerificationActivity.this);
                    long expiryTime = System.currentTimeMillis() + 86400000;
//                    long expiryTime = System.currentTimeMillis() + 15000;

                    prefsManager.saveToken(authResponse.getToken(),expiryTime);

                    User user = authResponse.getUser();

                    // Check if profile is complete
                    if (user.getName() == null || user.getName().isEmpty()) {
                        // Go to profile setup
                        Intent intent = new Intent(OtpVerificationActivity.this, ProfileSetupActivity.class);
                        intent.putExtra("phoneNumber", phoneNumber);
                        startActivity(intent);
                    } else {
                        // Save user data and go to main activity
                        prefsManager.saveUserDataUpdate(
                                user.getId(),
                                user.getName(),
                                user.getPhoneNumber(),
                                user.getEmail(),
                                "Hey there! I am using RailChat.",
                                user.getProfilePicture()
                        );

                        Intent intent = new Intent(OtpVerificationActivity.this, MainActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                    }
                    finish();
                } else {
                    
                    Toast.makeText(OtpVerificationActivity.this, "Invalid OTP", Toast.LENGTH_SHORT).show();
                    clearOtpFields();
                }
            }

            @Override
            public void onFailure(Call<ApiService.AuthResponse> call, Throwable t) {
                hideLoading();
                Toast.makeText(OtpVerificationActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void resendOtp() {
        Map<String, String> request = new HashMap<>();
        request.put("phoneNumber", phoneNumber);

        apiService.sendOtp(request).enqueue(new Callback<OtpResponse>() {
            @Override
            public void onResponse(Call<OtpResponse> call, Response<OtpResponse> response) {   hideLoading();
                if (response.isSuccessful()) {
                    Toast.makeText(OtpVerificationActivity.this, "OTP resent successfully", Toast.LENGTH_SHORT).show();
                    otp = response.body().otp;
                    tvPhoneNumber.setText("We sent a code to " + phoneNumber+"\nOTP : "+otp);
                }
            }

            @Override
            public void onFailure(Call<OtpResponse> call, Throwable t) {
                Toast.makeText(OtpVerificationActivity.this, "Failed to resend OTP", Toast.LENGTH_SHORT).show();

            }

        });
    }

    private void clearOtpFields() {
        etOtp1.setText("");
        etOtp2.setText("");
        etOtp3.setText("");
        etOtp4.setText("");
        etOtp5.setText("");
        etOtp6.setText("");
        etOtp1.requestFocus();
    }

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        btnVerify.setEnabled(false);
    }

    private void hideLoading() {
        progressBar.setVisibility(View.GONE);
        btnVerify.setEnabled(true);
    }
}
