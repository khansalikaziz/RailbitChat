package com.railbit.railbitchat.activities;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.gson.Gson;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.utils.PermissionUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.webrtc.WebRTCClient;

import de.hdodenhof.circleimageview.CircleImageView;

import org.webrtc.IceCandidate;
import org.webrtc.PeerConnection;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceViewRenderer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CallActivity extends AppCompatActivity  {

//    private SurfaceViewRenderer localVideoView;
//    private SurfaceViewRenderer remoteVideoView;
//    private CircleImageView ivProfile;
//    private TextView tvName, tvStatus;
//    private ImageView ivEndCall, ivMute, ivVideo, ivSwitchCamera;
//
//    private WebRTCClient webRTCClient;
//    private String callType;
//    private Long receiverId;
//    private String receiverName;
//    private String receiverProfile;
//    private boolean isOutgoing;
//    private Long callId;
//
//    private boolean isMuted = false;
//    private boolean isVideoEnabled = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
//        setContentView(R.layout.activity_call);
//        getIntentData();
//        checkPermissions();
//        initViews();
//        setupListeners();
//        initializeWebRTC();
//
//        if (isOutgoing) {
//            initiateCall();
//        }
    }
//
//    private void getIntentData() {
//        Intent intent = getIntent();
//        if (intent != null) {
//            callType = intent.getStringExtra("callType");
//            receiverId = intent.getLongExtra("receiverId", -1);
//            receiverName = intent.getStringExtra("receiverName");
//            receiverProfile = intent.getStringExtra("receiverProfile");
//            isOutgoing = intent.getBooleanExtra("isOutgoing", false);
//            callId = intent.getLongExtra("callId", -1);
//        }
//    }
//
//    private void checkPermissions() {
//        if (!PermissionUtils.checkCallPermissions(this)) {
//            PermissionUtils.requestCallPermissions(this);
//        }
//    }
//
//    private void initViews() {
//        localVideoView = findViewById(R.id.localVideoView);
//        remoteVideoView = findViewById(R.id.remoteVideoView);
//        ivProfile = findViewById(R.id.ivProfile);
//        tvName = findViewById(R.id.tvName);
//        tvStatus = findViewById(R.id.tvStatus);
//        ivEndCall = findViewById(R.id.ivEndCall);
//        ivMute = findViewById(R.id.ivMute);
//        ivVideo = findViewById(R.id.ivVideo);
//        ivSwitchCamera = findViewById(R.id.ivSwitchCamera);
//
//        tvName.setText(receiverName);
//        tvStatus.setText(isOutgoing ? "Calling..." : "Incoming call");
//
//        if (receiverProfile != null && !receiverProfile.isEmpty()) {
//            Glide.with(this)
//                    .load(receiverProfile)
//                    .placeholder(R.drawable.ic_default_profile)
//                    .into(ivProfile);
//        }
//
//        // Hide video views for audio call
//        if ("AUDIO".equals(callType)) {
//            localVideoView.setVisibility(View.GONE);
//            remoteVideoView.setVisibility(View.GONE);
//            ivVideo.setVisibility(View.GONE);
//            ivSwitchCamera.setVisibility(View.GONE);
//        }
//    }
//
//    private void setupListeners() {
//        ivEndCall.setOnClickListener(v -> endCall());
//        ivMute.setOnClickListener(v -> toggleMute());
//        ivVideo.setOnClickListener(v -> toggleVideo());
//        ivSwitchCamera.setOnClickListener(v -> switchCamera());
//    }
//
//    private void initializeWebRTC() {
//        webRTCClient = WebRTCClient.getInstance();
//        webRTCClient.initialize(this, this);
//
//        if ("VIDEO".equals(callType)) {
//            webRTCClient.initializeSurfaceViews(localVideoView, remoteVideoView);
//            webRTCClient.startLocalVideoCapture(this, true);
//        }
//
//        // Create peer connection with STUN servers
//        List<PeerConnection.IceServer> iceServers = new ArrayList<>();
//        iceServers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
//        iceServers.add(PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer());
//
//        webRTCClient.createPeerConnection(iceServers);
//    }
//
//    private void initiateCall() {
//        webRTCClient.createOffer(new SdpObserver() {
//            @Override
//            public void onCreateSuccess(SessionDescription sessionDescription) {
//                webRTCClient.setLocalDescription(sessionDescription);
//                sendCallSignal("OFFER", sessionDescription.description, null);
//            }
//
//            @Override
//            public void onSetSuccess() {}
//
//            @Override
//            public void onCreateFailure(String s) {
//                Toast.makeText(getApplicationContext(), "Failed to create offer", Toast.LENGTH_SHORT).show();
//            }
//
//            @Override
//            public void onSetFailure(String s) {}
//        });
//    }
//
//    private void sendCallSignal(String signalType, String sdp, String candidate) {
//        Map<String, Object> signal = new HashMap<>();
//        signal.put("callId", callId);
//        signal.put("callerId", SharedPrefsManager.getInstance(this).getUserId());
//        signal.put("receiverId", receiverId);
//        signal.put("callerName", SharedPrefsManager.getInstance(this).getUserName());
//        signal.put("callType", callType);
//        signal.put("signalType", signalType);
//
//        if (sdp != null) {
//            signal.put("sdp", sdp);
//        }
//
//        if (candidate != null) {
//            signal.put("candidate", candidate);
//        }
//
//        String signalJson = new Gson().toJson(signal);
//        WebSocketClient.getInstance().sendCallSignal(signalJson);
//    }
//
//    @Override
//    public void onIceCandidate(IceCandidate candidate) {
//        String candidateJson = new Gson().toJson(candidate);
//        sendCallSignal("ICE_CANDIDATE", null, candidateJson);
//    }
//
//    @Override
//    public void onConnectionStateChange(PeerConnection.PeerConnectionState state) {
//        runOnUiThread(() -> {
//            switch (state) {
//                case CONNECTED:
//                    tvStatus.setText("Connected");
//                    break;
//                case DISCONNECTED:
//                    tvStatus.setText("Disconnected");
//                    endCall();
//                    break;
//                case FAILED:
//                    tvStatus.setText("Connection failed");
//                    endCall();
//                    break;
//            }
//        });
//    }
//
//    private void toggleMute() {
//        isMuted = !isMuted;
//        webRTCClient.toggleAudio(!isMuted);
//        ivMute.setImageResource(isMuted ? R.drawable.ic_mic_off : R.drawable.ic_mic);
//    }
//
//    private void toggleVideo() {
//        if ("AUDIO".equals(callType)) return;
//
//        isVideoEnabled = !isVideoEnabled;
//        webRTCClient.toggleVideo(isVideoEnabled);
//        ivVideo.setImageResource(isVideoEnabled ? R.drawable.ic_videocam : R.drawable.ic_videocam_off);
//        localVideoView.setVisibility(isVideoEnabled ? View.VISIBLE : View.GONE);
//    }
//
//    private void switchCamera() {
//        webRTCClient.switchCamera();
//    }
//
//    private void endCall() {
//        webRTCClient.close();
//        finish();
//    }
//
//    @Override
//    protected void onDestroy() {
//        super.onDestroy();
//        webRTCClient.close();
//    }
}
