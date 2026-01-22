package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.media.AudioManager; // ✅ Add this import
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.Chronometer;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.SignalingMessage;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.webrtc.SignalingClient;
import com.railbit.railbitchat.webrtc.WebRTCClient;
import com.railbit.railbitchat.webrtc.WebRTCManager;

import org.webrtc.IceCandidate;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoTrack;

import java.util.List;

public class VideoCallActivity extends AppCompatActivity {

    private static final String TAG = "VideoCallActivity";
    private static final int PERMISSION_REQUEST_CODE = 1001;

    // Views
    private SurfaceViewRenderer localView, remoteView;
    private ImageButton btnMute, btnVideo, btnSpeaker, btnFlip, btnEndCall;
    private TextView tvUsername, tvCallStatus;
    private ImageView ivUserAvatar;
    private Chronometer chronometer;
    private View controlsLayout, connectingLayout;

    // WebRTC
    private WebRTCClient webRTCClient;
    private SignalingClient signalingClient;

    // ✅ Add AudioManager
    private AudioManager audioManager;

    // Call data
    private Long userId;
    private Long receiverId;
    private String receiverName;
    private String receiverPhoto;
    private String callType;
    private boolean isIncoming;
    private boolean isCallConnected = false;

    private CardView crdLocal;
    // State
    private boolean isMuted = false;
    private boolean isVideoEnabled = true;
    private boolean isSpeakerOn = true;

    // Add timeout handler for outgoing calls
    private Handler callTimeoutHandler = new Handler();
    private Runnable callTimeoutRunnable = () -> {
        Log.d(TAG, "⏰ Call timeout - no answer after 40 seconds");
        runOnUiThread(() -> {
            Toast.makeText(VideoCallActivity.this, "No answer", Toast.LENGTH_SHORT).show();
            navigateToMain();
        });
    };


    public static void start(Context context, Long receiverId, String receiverName,
                             String receiverPhoto, String callType, boolean isIncoming) {
        Intent intent = new Intent(context, VideoCallActivity.class);
        intent.putExtra("RECEIVER_ID", receiverId);
        intent.putExtra("RECEIVER_NAME", receiverName);
        intent.putExtra("RECEIVER_PHOTO", receiverPhoto);
        intent.putExtra("CALL_TYPE", callType);
        intent.putExtra("IS_INCOMING", isIncoming);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);

        setContentView(R.layout.activity_video_call);

        userId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();;

        receiverId = getIntent().getLongExtra("RECEIVER_ID", -1);
        receiverName = getIntent().getStringExtra("RECEIVER_NAME");
        receiverPhoto = getIntent().getStringExtra("RECEIVER_PHOTO");
        callType = getIntent().getStringExtra("CALL_TYPE");
        isIncoming = getIntent().getBooleanExtra("IS_INCOMING", false);

        Log.d("Call Data",String.valueOf(receiverId)+ " "+String.valueOf(receiverName)+" "+
                String.valueOf(callType)+" "+String.valueOf(isIncoming));

        // ✅ Initialize AudioManager
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        initViews();
        setupCallInfo();
        setupAudioRouting(); // ✅ Setup initial audio routing

        if (checkPermissions()) {
            initializeCall();
        } else {
            requestPermissions();
        }
    }

    private void initViews() {
        localView = findViewById(R.id.localView);
        remoteView = findViewById(R.id.remoteView);
        btnMute = findViewById(R.id.btnMute);
        btnVideo = findViewById(R.id.btnVideo);
        btnSpeaker = findViewById(R.id.btnSpeaker);
        btnFlip = findViewById(R.id.btnFlip);
        btnEndCall = findViewById(R.id.btnEndCall);
        tvUsername = findViewById(R.id.tvUsername);
        tvCallStatus = findViewById(R.id.tvCallStatus);
        ivUserAvatar = findViewById(R.id.ivUserAvatar);
        chronometer = findViewById(R.id.chronometer);
        controlsLayout = findViewById(R.id.controlsLayout);
        connectingLayout = findViewById(R.id.connectingLayout);
        crdLocal = findViewById(R.id.crdLocal);

        setIconColor(btnMute, android.R.color.white);
        setIconColor(btnVideo, android.R.color.white);
        setIconColor(btnSpeaker, android.R.color.white);
        setIconColor(btnFlip, android.R.color.white);
        setIconColor(btnEndCall, android.R.color.white);

        setButtonBackgroundColor(btnMute, R.color.gray_700);
        setButtonBackgroundColor(btnVideo, R.color.gray_700);
        setButtonBackgroundColor(btnSpeaker, R.color.gray_700);
        setButtonBackgroundColor(btnFlip, R.color.gray_700);
        setButtonBackgroundColor(btnEndCall, R.color.red_500);

        btnMute.setOnClickListener(v -> toggleMute());
        btnVideo.setOnClickListener(v -> toggleVideo());
        btnSpeaker.setOnClickListener(v -> toggleSpeaker());
        btnFlip.setOnClickListener(v -> flipCamera());
        btnEndCall.setOnClickListener(v -> endCall());

        if ("AUDIO".equals(callType)) {
            btnVideo.setVisibility(View.GONE);
            btnFlip.setVisibility(View.GONE);
            localView.setVisibility(View.GONE);
            crdLocal.setVisibility(View.GONE);
        }
    }
    private void navigateToMain() {
        if (callTimeoutHandler != null) {
            callTimeoutHandler.removeCallbacks(callTimeoutRunnable);
        }

        cleanup();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }


    // ✅ Setup initial audio routing
    private void setupAudioRouting() {
        if (audioManager != null) {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);

            // For VIDEO calls, default to SPEAKER
            // For AUDIO calls, default to EARPIECE
            if ("VIDEO".equals(callType)) {
                isSpeakerOn = true;
                audioManager.setSpeakerphoneOn(true);
                updateSpeakerButtonUI();
            } else {
                isSpeakerOn = false;
                audioManager.setSpeakerphoneOn(false);
                updateSpeakerButtonUI();
            }

            Log.d(TAG, "🔊 Audio routing setup - Speaker: " + isSpeakerOn);
        }
    }

    private void setIconColor(ImageButton button, int colorResId) {
        Drawable icon = button.getDrawable();
        if (icon != null) {
            icon.setColorFilter(ContextCompat.getColor(this, colorResId), PorterDuff.Mode.SRC_IN);
        }
    }

    private void setButtonBackgroundColor(ImageButton button, int colorResId) {
        Drawable background = button.getBackground();
        if (background != null) {
            background.setColorFilter(ContextCompat.getColor(this, colorResId), PorterDuff.Mode.SRC_IN);
        }
    }

    private void setupCallInfo() {
        tvUsername.setText(receiverName);
        tvCallStatus.setText(isIncoming ? "Incoming call..." : "Calling...");

        if (receiverPhoto != null && !receiverPhoto.isEmpty()) {
            Glide.with(this)
                    .load(Constants.BASE_URL_ONE+receiverPhoto)
                    .placeholder(R.drawable.ic_default_profile)
                    .circleCrop()
                    .into(ivUserAvatar);
        }
    }

    private boolean checkPermissions() {
        String[] permissions = callType.equals("VIDEO") ?
                new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO} :
                new String[]{Manifest.permission.RECORD_AUDIO};

        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void requestPermissions() {
        String[] permissions = callType.equals("VIDEO") ?
                new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO} :
                new String[]{Manifest.permission.RECORD_AUDIO};

        ActivityCompat.requestPermissions(this, permissions, PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSION_REQUEST_CODE) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }

            if (allGranted) {
                initializeCall();
            } else {
                Toast.makeText(this, "Permissions required for call", Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }

    private void initializeCall() {
        Log.d(TAG, "🎬 initializeCall() started");
        Log.d(TAG, "   User ID: " + userId);
        Log.d(TAG, "   Receiver ID: " + receiverId);
        Log.d(TAG, "   Call Type: " + callType);
        Log.d(TAG, "   Is Incoming: " + isIncoming);

        // Initialize WebRTC
        webRTCClient = new WebRTCClient(this, new WebRTCClient.WebRTCCallbacks() {
            @Override
            public void onIceCandidate(IceCandidate iceCandidate) {
                Log.d(TAG, "🧊 ICE Candidate generated");
                if (signalingClient != null) {
                    signalingClient.sendIceCandidate(receiverId, iceCandidate);
                }
            }

            @Override
            public void onAddStream(MediaStream mediaStream) {
                Log.d(TAG, "📺 Remote stream added");
                runOnUiThread(() -> {
                    if (mediaStream.videoTracks.size() > 0) {
                        VideoTrack remoteVideoTrack = mediaStream.videoTracks.get(0);
                        remoteVideoTrack.addSink(remoteView);
                        remoteView.setVisibility(View.VISIBLE);
                    }

                    if (!isCallConnected) {
                        onCallConnected();
                    }
                });
            }

            @Override
            public void onRemoveStream(MediaStream mediaStream) {
                Log.d(TAG, "📺 Remote stream removed");
                runOnUiThread(() -> {
                    remoteView.setVisibility(View.GONE);
                });
            }

            @Override
            public void onConnectionChange(PeerConnection.PeerConnectionState state) {
                Log.d(TAG, "🔗 Connection state: " + state);
                runOnUiThread(() -> {
                    if (state == PeerConnection.PeerConnectionState.CONNECTED) {
                        if (!isCallConnected) {
                            onCallConnected();
                        }
                    } else if (state == PeerConnection.PeerConnectionState.DISCONNECTED ||
                            state == PeerConnection.PeerConnectionState.FAILED) {
                        endCall();
                    }
                });
            }
        });

        // Get SignalingClient
        signalingClient = WebRTCManager.getInstance().getSignalingClient();

        if (signalingClient == null || !signalingClient.isConnected()) {
            Log.e(TAG, "❌ SignalingClient not connected!");
            Toast.makeText(this, "Error: Not connected to server", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }


// ✅ Set callback IMMEDIATELY - BEFORE WebRTC initialization
        WebRTCManager.getInstance().setCallback(new SignalingClient.SignalingCallback() {
            @Override
            public void onCallRequest(SignalingMessage message) {
                // Handled in MainActivity
            }

            @Override
            public void onCallAccept(SignalingMessage message) {
                Log.d(TAG, "✅ CALL_ACCEPT received from: " + message.getSenderId());

                // Cancel timeout
                if (callTimeoutHandler != null) {
                    callTimeoutHandler.removeCallbacks(callTimeoutRunnable);
                }

                runOnUiThread(() -> {
                    tvCallStatus.setText("Connecting...");
                    startWebRTCConnection(true);
                });
            }

            @Override
            public void onCallReject(SignalingMessage message) {
                Log.d("Tag","Rejected");
                runOnUiThread(() -> {
                    // Receiver rejected the call
                    cleanup(); // stop WebRTC, timers, etc.
                    if (signalingClient != null) {
                        signalingClient.endCallSession();
                    }

//                    if (!isMainActivityInStack()) {
//                        Intent intent = new Intent(VideoCallActivity.this, MainActivity.class);
//                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
//                        startActivity(intent);
//                    }

                    finish();
                    // Navigate sender back to MainActivity
//                    Intent intent = new Intent(VideoCallActivity.this, MainActivity.class);
//                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
//                    startActivity(intent);
//                    finish();
                });
            }

            @Override
            public void onCallEnd(SignalingMessage message) {
                Log.d(TAG, "📴 CALL_END received from: " + message.getSenderId());

                // Cancel timeout
                if (callTimeoutHandler != null) {
                    callTimeoutHandler.removeCallbacks(callTimeoutRunnable);
                }

                runOnUiThread(() -> {
                    cleanup(); // ✅ Clean up resources

                    if (signalingClient != null) {
                        signalingClient.endCallSession();
                    }

                    Toast.makeText(VideoCallActivity.this, "Call ended", Toast.LENGTH_SHORT).show();

                    // ✅ Check if already in MainActivity before navigating
//                    if (!isMainActivityInStack()) {
//                        Intent intent = new Intent(VideoCallActivity.this, MainActivity.class);
//                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
//                        startActivity(intent);
//                    }

                    finish();
                });
            }
            private boolean isMainActivityInStack() {
                ActivityManager activityManager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                if (activityManager == null) return false;

                List<ActivityManager.RunningTaskInfo> tasks = activityManager.getRunningTasks(10);
                if (tasks == null || tasks.isEmpty()) return false;

                for (ActivityManager.RunningTaskInfo task : tasks) {
                    ComponentName topActivity = task.topActivity;
                    if (topActivity != null) {
                        String className = topActivity.getClassName();
                        Log.d(TAG, "Top activity: " + className);

                        // Check if MainActivity is the top activity
                        if (className.equals(MainActivity.class.getName())) {
                            Log.d(TAG, "✅ MainActivity already in stack");
                            return true;
                        }
                    }
                }

                Log.d(TAG, "❌ MainActivity not in stack");
                return false;
            }

            @Override
            public void onOfferReceived(SessionDescription sdp) {
                Log.d(TAG, "📤 OFFER received");
                if (webRTCClient != null) {
                    webRTCClient.setRemoteDescription(sdp);
                    webRTCClient.createAnswer(new WebRTCClient.OfferAnswerCallback() {
                        @Override
                        public void onSuccess(SessionDescription sessionDescription) {
                            Log.d(TAG, "📥 Sending ANSWER");
                            signalingClient.sendAnswer(receiverId, sessionDescription);
                        }

                        @Override
                        public void onFailure(String error) {
                            Log.e(TAG, "❌ Failed to create answer: " + error);
                        }
                    });
                }
            }

            @Override
            public void onAnswerReceived(SessionDescription sdp) {
                Log.d(TAG, "📥 ANSWER received");
                if (webRTCClient != null) {
                    webRTCClient.setRemoteDescription(sdp);
                }
            }

            @Override
            public void onIceCandidateReceived(IceCandidate iceCandidate) {
                Log.d(TAG, "🧊 ICE candidate received");
                if (webRTCClient != null) {
                    webRTCClient.addIceCandidate(iceCandidate);
                }
            }

            @Override
            public void onConnectionStateChange(boolean connected) {
                Log.d(TAG, "📡 Signaling: " + connected);
            }
        });

// ✅ NOW initialize WebRTC (after callback is set)
        Log.d(TAG, "🚀 Initializing WebRTC...");
        webRTCClient.createPeerConnection();


        remoteView.init(webRTCClient.getEglBaseContext(), null);
        remoteView.setMirror(false);
        remoteView.setEnableHardwareScaler(true);

        webRTCClient.startLocalVideoCapture(localView, callType.equals("VIDEO"));

        if (callType.equals("VIDEO")) {
            localView.setVisibility(View.VISIBLE);
        }

        // ✅ Then handle call flow
        // ✅ Then handle call flow
        if (!isIncoming) {
            // OUTGOING CALL
            Log.d(TAG, "📞 OUTGOING: Sending call request");
            tvCallStatus.setText("Calling...");
            signalingClient.sendCallRequest(receiverId, callType);

            // ✅ Start 40 second timeout for outgoing call
            callTimeoutHandler.postDelayed(callTimeoutRunnable, 40_000);

            // Wait for CALL_ACCEPT before creating offer
        } else {
            // INCOMING CALL
            Log.d(TAG, "📞 INCOMING: Sending accept");
            tvCallStatus.setText("Connecting...");
            signalingClient.sendCallAccept(receiverId, callType);
            // Wait for OFFER before creating answer
        }

    }


    private void startWebRTCConnection(boolean isInitiator) {
        Log.d(TAG, "🚀 startWebRTCConnection - isInitiator: " + isInitiator);

        if (isInitiator) {
            // Caller creates offer after short delay
            new Handler().postDelayed(() -> {
                Log.d(TAG, "📤 Creating OFFER");
                webRTCClient.createOffer(new WebRTCClient.OfferAnswerCallback() {
                    @Override
                    public void onSuccess(SessionDescription sessionDescription) {
                        Log.d(TAG, "✅ OFFER created, sending to receiver");
                        signalingClient.sendOffer(receiverId, sessionDescription);
                    }

                    @Override
                    public void onFailure(String error) {
                        Log.e(TAG, "❌ Failed to create offer: " + error);
                    }
                });
            }, 1000);
        }
    }

    private void onCallConnected() {
        isCallConnected = true;

        runOnUiThread(() -> {
            tvCallStatus.setText("Connected");
            connectingLayout.setVisibility(View.GONE);
            ivUserAvatar.setVisibility(View.GONE);

            chronometer.setBase(SystemClock.elapsedRealtime());
            chronometer.start();
            chronometer.setVisibility(View.VISIBLE);

            Log.d(TAG, "✅ Call connected!");
        });
    }

    private void toggleMute() {
        isMuted = !isMuted;
        webRTCClient.toggleAudio(!isMuted);
        btnMute.setImageResource(isMuted ? R.drawable.ic_mic_off : R.drawable.ic_mic_on);
        setIconColor(btnMute, android.R.color.white);
        setButtonBackgroundColor(btnMute, isMuted ? R.color.red_500 : R.color.gray_700);
    }

    private void toggleVideo() {
        if ("AUDIO".equals(callType)) return;

        isVideoEnabled = !isVideoEnabled;
        webRTCClient.toggleVideo(isVideoEnabled);
        btnVideo.setImageResource(isVideoEnabled ? R.drawable.ic_video_on : R.drawable.ic_video_off);
        setIconColor(btnVideo, android.R.color.white);
        setButtonBackgroundColor(btnVideo, isVideoEnabled ? R.color.gray_700 : R.color.red_500);
        localView.setVisibility(isVideoEnabled ? View.VISIBLE : View.GONE);
    }

    // ✅ FIXED: Proper speaker toggle implementation
    private void toggleSpeaker() {
        if (audioManager == null) {
            Log.e(TAG, "❌ AudioManager is null");
            return;
        }

        isSpeakerOn = !isSpeakerOn;

        try {
            audioManager.setSpeakerphoneOn(isSpeakerOn);
            updateSpeakerButtonUI();

            Log.d(TAG, "🔊 Speaker " + (isSpeakerOn ? "ON" : "OFF"));
            Toast.makeText(this,
                    isSpeakerOn ? "Speaker ON" : "Earpiece ON",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "❌ Error toggling speaker", e);
            Toast.makeText(this, "Error switching audio", Toast.LENGTH_SHORT).show();
        }
    }

    // ✅ Update speaker button UI
    private void updateSpeakerButtonUI() {
        if (btnSpeaker != null) {
            btnSpeaker.setImageResource(isSpeakerOn ? R.drawable.ic_volume_on : R.drawable.ic_volume_off);
            setIconColor(btnSpeaker, android.R.color.white);
            setButtonBackgroundColor(btnSpeaker, isSpeakerOn ? R.color.gray_700 : R.color.gray_700);
        }
    }

    private void flipCamera() {
        if ("AUDIO".equals(callType)) return;
        webRTCClient.switchCamera();
    }

    private void endCall() {
        if (signalingClient != null) {
            signalingClient.sendCallEnd(receiverId);
        }
        cleanup();
        finish();
    }

    private void cleanup() {
        if (callTimeoutHandler != null) {
            callTimeoutHandler.removeCallbacks(callTimeoutRunnable);
        }

        if (chronometer != null) {
            chronometer.stop();
        }


        // ✅ Reset audio mode
        if (audioManager != null) {
            try {
                audioManager.setSpeakerphoneOn(false);
                audioManager.setMode(AudioManager.MODE_NORMAL);
                Log.d(TAG, "🔊 Audio mode reset to NORMAL");
            } catch (Exception e) {
                Log.e(TAG, "Error resetting audio mode", e);
            }
        }

        if (webRTCClient != null) {
            try {
                webRTCClient.dispose();
                webRTCClient = null;
            } catch (Exception e) {
                Log.e(TAG, "Error during WebRTC cleanup", e);
            }
        }

        // ✅ IMPORTANT: Restore MainActivity's callback
        WebRTCManager.getInstance().restoreMainCallback();
        Log.d(TAG, "✅ Main callback restored - ready for next call");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cleanup();
    }

    @Override
    public void onBackPressed() {
        // Prevent back press during call
    }
}
