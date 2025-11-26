package com.railbit.railbitchat.activities;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.util.Log;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;
import com.railbit.railbitchat.models.SignalingMessage;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.services.IncomingCallNotificationService;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.webrtc.SignalingClient;

import retrofit2.Call;

public class IncomingCallActivity extends AppCompatActivity {

    private static final String TAG = "IncomingCallActivity";

    private TextView tvCallerName, tvCallType;
    private ImageView ivCallerAvatar;
    private FloatingActionButton btnAccept, btnReject;

    private Long userId;
    private Long callerId;
    private String callerName;
    private String callerPhoto;
    private String callType;

    private SignalingClient signalingClient;
    private Ringtone ringtone;
    private Vibrator vibrator;

    private Handler timeoutHandler = new Handler();
    private Runnable timeoutRunnable = () -> {
        rejectCall();
        navigateToMain();
    };

    public static void start(Context context, SignalingMessage message) {
        Intent intent = new Intent(context, IncomingCallActivity.class);
        intent.putExtra("CALLER_ID", message.getSenderId());
        intent.putExtra("CALLER_NAME", message.getSenderName());
        intent.putExtra("CALLER_PHOTO", message.getSenderPhoto());
        intent.putExtra("CALL_TYPE", message.getCallType());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        context.startActivity(intent);
    }

    public static void start(Context context, long callerId, String callerName,
                             String callerPhoto, String callType) {
        Intent intent = new Intent(context, IncomingCallActivity.class);
        intent.putExtra("CALLER_ID", callerId);
        intent.putExtra("CALLER_NAME", callerName);
        intent.putExtra("CALLER_PHOTO", callerPhoto);
        intent.putExtra("CALL_TYPE", callType);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);

        setContentView(R.layout.activity_incoming_call);

        SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
        userId = prefs.getLong("USER_ID", -1);

        callerId = getIntent().getLongExtra("CALLER_ID", -1);
        callerName = getIntent().getStringExtra("CALLER_NAME");
        callerPhoto = getIntent().getStringExtra("CALLER_PHOTO");
        callType = getIntent().getStringExtra("CALL_TYPE");

        if (callerId == -1) {
            Log.e(TAG, "❌ Missing callerId");
            Toast.makeText(this, "Error: Invalid call", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (callerName == null || callerName.isEmpty()) {
            callerName = "User " + callerId;
            Log.w(TAG, "No callerName - using fallback: " + callerName);
        }

        if (callType == null || callType.isEmpty()) {
            callType = "VIDEO";
            Log.w(TAG, "No callType - defaulting to VIDEO");
        }

        Log.d(TAG, "📞 Incoming call - callerId: " + callerId + ", name: " + callerName + ", type: " + callType);

        timeoutHandler.postDelayed(timeoutRunnable, 40_000);

        // ✅ Cancel notification AND stop service
        dismissNotificationAndService();

        initViews();
        setupCallerInfo();
        startRinging();
        initializeSignaling();
        loadData(callerId);
    }

    private void loadData(Long userId) {
        ApiService apiService = ApiClient.getApiService(getApplicationContext());

        Call<User> call = apiService.getUserById(userId);

        call.enqueue(new retrofit2.Callback<User>() {
            @Override
            public void onResponse(Call<User> call, retrofit2.Response<User> response) {
                if (response.isSuccessful() && response.body() != null) {
                    User user = response.body();

//                    Toast.makeText(getApplicationContext(), "User Details received :"+userId, Toast.LENGTH_SHORT).show();

                    // Example UI update (make sure these views are initialized)
                    tvCallerName.setText(user.getName());

                    String callerPhoto = user.getProfilePicture();
                    if (callerPhoto != null && !callerPhoto.isEmpty()) {
                        Glide.with(getApplicationContext())
                                .load(Constants.BASE_URL_ONE+callerPhoto)
                                .placeholder(R.drawable.ic_default_profile)
                                .circleCrop()
                                .into(ivCallerAvatar);
                    }

                } else {
                    // Show error message based on response code
                    int code = response.code();
                    String message = "Error: " + code;

                    if (code == 404) {
                        message = "User not found";
                    } else if (code >= 500) {
                        message = "Server error";
                    }
                    Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<User> call, Throwable t) {
                Toast.makeText(getApplicationContext(), "Failed to load user data: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }


    // ✅ New helper method to dismiss notification and stop service
    private void dismissNotificationAndService() {
        // Cancel notification
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(1001);
            Log.d(TAG, "✅ Notification cancelled");
        }

        // Stop IncomingCallNotificationService
        Intent serviceIntent = new Intent(this, IncomingCallNotificationService.class);
        stopService(serviceIntent);
        Log.d(TAG, "✅ IncomingCallNotificationService stopped");
    }

    private void initViews() {
        tvCallerName = findViewById(R.id.tvCallerName);
        tvCallType = findViewById(R.id.tvCallType);
        ivCallerAvatar = findViewById(R.id.ivCallerAvatar);
        btnAccept = findViewById(R.id.btnAccept);
        btnReject = findViewById(R.id.btnReject);

        btnAccept.setOnClickListener(v -> acceptCall());
        btnReject.setOnClickListener(v -> rejectCall());
    }

    private void setupCallerInfo() {
        tvCallerName.setText(callerName);
        tvCallType.setText("VIDEO".equals(callType) ? "Video Call" : "Voice Call");
//        Toast.makeText(getApplicationContext(),callerPhoto,Toast.LENGTH_SHORT).show();
        if (callerPhoto != null && !callerPhoto.isEmpty()) {
            Glide.with(this)
                    .load(Constants.BASE_URL_ONE+callerPhoto)
                    .placeholder(R.drawable.ic_default_profile)
                    .circleCrop()
                    .into(ivCallerAvatar);
        }
    }

    private void startRinging() {
        try {
            Uri notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(getApplicationContext(), notification);
            ringtone.play();
        } catch (Exception e) {
            e.printStackTrace();
        }

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        long[] pattern = {0, 1000, 1000};
        if (vibrator != null) {
            vibrator.vibrate(pattern, 0);
        }
    }

    private void stopRinging() {
        if (timeoutHandler != null) {
            timeoutHandler.removeCallbacks(timeoutRunnable);
        }

        if (ringtone != null && ringtone.isPlaying()) {
            ringtone.stop();
        }

        if (vibrator != null) {
            vibrator.cancel();
        }
    }

    private void navigateToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private void initializeSignaling() {
        signalingClient = new SignalingClient(userId, new SignalingClient.SignalingCallback() {
            @Override
            public void onCallRequest(SignalingMessage message) {}

            @Override
            public void onCallAccept(SignalingMessage message) {}

            @Override
            public void onCallReject(SignalingMessage message) {}

            @Override
            public void onCallEnd(SignalingMessage message) {
                runOnUiThread(() -> {
                    stopRinging();
                    dismissNotificationAndService(); // ✅ Use helper method

                    if (signalingClient != null) {
                        signalingClient.sendCallEnd(callerId);
                        signalingClient.endCallSession();
                    }

                    navigateToMain();
                });
            }

            @Override
            public void onOfferReceived(org.webrtc.SessionDescription sdp) {}

            @Override
            public void onAnswerReceived(org.webrtc.SessionDescription sdp) {}

            @Override
            public void onIceCandidateReceived(org.webrtc.IceCandidate iceCandidate) {}

            @Override
            public void onConnectionStateChange(boolean connected) {}
        });

        signalingClient.connect();
    }

    private void acceptCall() {
        stopRinging();
        dismissNotificationAndService(); // ✅ Use helper method

        // Start VideoCallActivity
        VideoCallActivity.start(this, callerId, callerName, callerPhoto, callType, true);
        finish();
    }

    private void rejectCall() {
        Log.d(TAG, "❌ Sending CALL_REJECT to: " + callerId);

        stopRinging();
        dismissNotificationAndService(); // ✅ Use helper method

        if (signalingClient != null) {
            signalingClient.sendCallReject(callerId);
        }

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (signalingClient != null) {
                signalingClient.endCallSession();
            }
            navigateToMain();
        }, 500);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRinging();

        // ✅ Ensure service is stopped when activity is destroyed
        dismissNotificationAndService();

        if (signalingClient != null) {
            signalingClient.endCallSession();
        }
    }

    @Override
    public void onBackPressed() {
        // Prevent back press during incoming call
    }
}
