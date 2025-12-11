package com.railbit.railbitchat.group;


import android.content.Intent;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.MainActivity;

// 1. Implement Listener to handle "END_CALL"
public class IncomingCallActivity extends AppCompatActivity implements SignalingClient.Listener {

    private static final String TAG = "IncomingCallActivity";

    private MediaPlayer ringtonePlayer;
    private Handler timeoutHandler = new Handler(Looper.getMainLooper());
    private static final int CALL_TIMEOUT_MS = 40000; // 40 Seconds

    private String incomingRoomId;
    private String callerId;
    private String targetsPayload; // Store target list for mesh networking

    private TextView txt_caller;

    private ImageButton btnAccept,btnReject;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incoming_call2);

        // 2. Get Extras
        incomingRoomId = getIntent().getStringExtra("roomId");
        callerId = getIntent().getStringExtra("fromUserId");
        // FIX: Get payload to pass to VideoCallActivity so User 2 knows about User 3
        targetsPayload = getIntent().getStringExtra("payload");

        Log.d("Incoming",callerId+" --> "+incomingRoomId);

        txt_caller = findViewById(R.id.txt_caller);
        btnAccept = findViewById(R.id.btn_accept);
        btnReject = findViewById(R.id.btn_reject);


        txt_caller.setText("Incoming call from " + (callerId != null ? callerId : "Unknown"));

        // 3. Start Audio & Timer
        startRingtone();
        startCallTimeout();

        // 4. Register Listener for END_CALL signal
        SignalingClient.getInstance().setListener(this);

        btnAccept.setOnClickListener(v -> {
            cleanup(); // Stop ringtone immediately

            Intent intent = new Intent(com.railbit.railbitchat.group.IncomingCallActivity.this, com.railbit.railbitchat.group.VideoCallActivity.class);
            intent.putExtra("roomId", incomingRoomId);
            intent.putExtra("callerId", callerId);
            intent.putExtra("isCaller", false);
            // FIX: Pass the target list
            intent.putExtra("targetUserIds", targetsPayload);

            startActivity(intent);
            finish();
        });

        btnReject.setOnClickListener(v -> rejectCall());
    }

    // --- SIGNALING LISTENER FOR "END_CALL" ---
    @Override
    public void onMessageReceived(SignalingClient.SignalMessage msg) {
        if (msg == null) return;

        // If the caller sends END_CALL, stop ringing and close
        if ("END_CALL".equals(msg.type)) {
            // Optional: Check roomId match if needed
            if (msg.roomId != null && incomingRoomId != null && !msg.roomId.equals(incomingRoomId)) {
                return;
            }

            runOnUiThread(() -> {
                Toast.makeText(this, "Call cancelled by caller", Toast.LENGTH_SHORT).show();
                rejectCall();
            });
        }
    }

    @Override
    public void onConnectionEstablished() {
        // Not needed here
    }

    // --- TIMEOUT LOGIC ---
    private void startCallTimeout() {
        timeoutHandler.postDelayed(() -> {
            Log.d(TAG, "Call timed out. Rejecting.");
            runOnUiThread(() -> {
                Toast.makeText(this, "Missed Call", Toast.LENGTH_LONG).show();
                rejectCall();
            });
        }, CALL_TIMEOUT_MS);
    }

    // --- RINGTONE LOGIC ---
    private void startRingtone() {
        try {
            Uri notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtonePlayer = MediaPlayer.create(this, notification);
            if (ringtonePlayer != null) {
                ringtonePlayer.setLooping(true);
                ringtonePlayer.start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void cleanup() {
        // Stop Timer
        if (timeoutHandler != null) {
            timeoutHandler.removeCallbacksAndMessages(null);
        }

        // Stop Ringtone
        if (ringtonePlayer != null) {
            if (ringtonePlayer.isPlaying()) {
                ringtonePlayer.stop();
            }
            ringtonePlayer.release();
            ringtonePlayer = null;
        }
    }

    private void rejectCall() {
        cleanup();

        // Navigate back to Dashboard to ensure clean state
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);

        finish();
    }

    @Override
    protected void onDestroy() {
        cleanup(); // Ensure everything stops

        // IMPORTANT: Do NOT set SignalingClient listener to null here.
        // If we do, VideoCallActivity will lose connection immediately after starting.
        // SignalingClient.getInstance().setListener(null); <--- REMOVED

        super.onDestroy();
    }
}
