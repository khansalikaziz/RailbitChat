package com.railbit.railbitchat.activities;


import android.content.Intent;
import android.os.Bundle;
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
import com.railbit.railbitchat.response.OtpResponse;

import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PhoneAuthActivity extends AppCompatActivity {

    private EditText etCountryCode, etPhoneNumber;
    private Button btnSendOtp;
    private ProgressBar progressBar;
    private ApiService apiService;

    private TextView tvSubtitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_phone_auth);

        initViews();
        setupListeners();
    }

    private void initViews() {
        etCountryCode = findViewById(R.id.etCountryCode);
        etPhoneNumber = findViewById(R.id.etPhoneNumber);
        btnSendOtp = findViewById(R.id.btnSendOtp);
        progressBar = findViewById(R.id.progressBar);
        tvSubtitle = findViewById(R.id.tvSubtitle);

        apiService = ApiClient.getApiService(this);

        // Set default country code
        etCountryCode.setText("+91");
    }

    private void setupListeners() {
        btnSendOtp.setOnClickListener(v -> sendOtp());
    }

    private void sendOtp() {
        String countryCode = etCountryCode.getText().toString().trim();
        String phoneNumber = etPhoneNumber.getText().toString().trim();

        if (phoneNumber.isEmpty()) {
            etPhoneNumber.setError("Phone number is required");
            etPhoneNumber.requestFocus();
            return;
        }

        if (phoneNumber.length() < 10) {
            etPhoneNumber.setError("Enter valid phone number");
            etPhoneNumber.requestFocus();
            return;
        }

        String fullPhoneNumber = countryCode + phoneNumber;

        showLoading();

        Map<String, String> request = new HashMap<>();
        request.put("phoneNumber", fullPhoneNumber);

        apiService.sendOtp(request).enqueue(new Callback<OtpResponse>() {
            @Override
            public void onResponse(Call<OtpResponse> call, Response<OtpResponse> response) {   hideLoading();
                if (response.isSuccessful()) {
                    Toast.makeText(PhoneAuthActivity.this, "OTP sent successfully :"+response.body().otp, Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(PhoneAuthActivity.this, OtpVerificationActivity.class);
                    intent.putExtra("phoneNumber", fullPhoneNumber);
                    intent.putExtra("otp", response.body().otp);
                    startActivity(intent);
                } else {
                    Toast.makeText(PhoneAuthActivity.this, "Failed to send OTP", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<OtpResponse> call, Throwable t) {
                hideLoading();
                Log.e("Error : ",t.getMessage());
                Toast.makeText(PhoneAuthActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }


        });
    }

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        btnSendOtp.setEnabled(false);
    }

    private void hideLoading() {
        progressBar.setVisibility(View.GONE);
        btnSendOtp.setEnabled(true);
    }
}
