package com.railbit.railbitchat.group;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.MainActivity;
import com.railbit.railbitchat.databinding.ActivityVideoCall2Binding;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import org.json.JSONObject;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.RendererCommon;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceViewRenderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


public class VideoCallActivity extends AppCompatActivity implements SignalingClient.Listener {

    private ActivityVideoCall2Binding binding;


    private static final String TAG = "VideoCallActivity";

    // --- Audio & Features State ---
    private AudioManager audioManager;
    private boolean isSpeakerOn = true; // Default to speaker for video calls
    private Handler timeoutHandler = new Handler(Looper.getMainLooper());
    private static final int CALL_TIMEOUT_MS = 40000; // 40 Seconds

    // --- WebRTC State ---
    private EglBase rootEglBase;
    private final Map<String, SimpleWebRTCClient> peers = new HashMap<>(); // Logic connections
    private final Gson gson = new Gson();

    // --- UI State ---
    // Stores the renderers: Key = userId (or "local"), Value = the View
    private final Map<String, SurfaceViewRenderer> userRenderers = new HashMap<>();
    private SurfaceViewRenderer localRenderer;
    private PeerAdapter peerAdapter;
    private String pinnedUserId = null; // Who is currently big?

    // --- Call State ---
    private String roomId;
    private boolean isCaller;
    private String localUserId;
    private List<String> targetUsers = new ArrayList<>();

    private boolean micMuted = false;
    private boolean camMuted = false;

    // Permission Launcher
    private final ActivityResultLauncher<String[]> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean allGranted = true;
                for (Boolean granted : result.values()) {
                    if (!granted) allGranted = false;
                }
                if (allGranted) {
                    startCallLogic();
                } else {
                    Toast.makeText(this, "Camera/Mic permissions required", Toast.LENGTH_SHORT).show();
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityVideoCall2Binding.inflate(getLayoutInflater());

        setContentView(binding.getRoot());

        // 1. Keep Screen Alive
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // 2. Basic Setup
        rootEglBase = EglBase.create();
        localUserId = String.valueOf(SharedPrefsManager.getInstance(getApplicationContext()).getUserId());

        Intent intent = getIntent();
        roomId = intent.getStringExtra("roomId");
        isCaller = intent.getBooleanExtra("isCaller", false);

        // --- POPULATE TARGET USERS CORRECTLY ---
        targetUsers.clear();
        String csv = intent.getStringExtra("targetUserIds");
        Log.d("Incoming",csv+" --> "+roomId);// e.g., "2,3"
        if (csv != null && !csv.isEmpty()) {
            String[] ids = csv.split(",");
            for (String id : ids) {
                String cleanId = id.trim();
                // Add everyone except myself to the connection list
                if (!cleanId.isEmpty() && !cleanId.equals(localUserId) && !targetUsers.contains(cleanId)) {
                    targetUsers.add(cleanId);
                }
            }
        }

        // If I am a Receiver, I MUST also add the original Caller to my list
        if (!isCaller) {
            String callerId = intent.getStringExtra("callerId");
            if (callerId == null) callerId = intent.getStringExtra("fromUserId"); // Fallback

            if (callerId != null && !callerId.equals(localUserId) && !targetUsers.contains(callerId)) {
                targetUsers.add(callerId);
            }
        }

        Log.d(TAG, "onCreate: LocalUser=" + localUserId + ", Final Targets=" + targetUsers.toString());

        // 3. Setup Audio & Timeout
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        setupAudioOutput();
        startCallTimeout(); // Start counting 40s. If connected, we cancel this.

        // 4. Setup UI
        setupRecyclerView();
        binding.btnMic.setOnClickListener(v -> toggleMic());
        binding.btnCamera.setOnClickListener(v -> toggleCamera());
        binding.btnEnd.setOnClickListener(v -> disconnect());
        binding.btnParticipants.setOnClickListener(v -> showParticipantsList());

        // NEW: Flip Camera
        binding.btnSwitchCamera.setOnClickListener(v -> {
            if (!peers.isEmpty()) {
                // Use any active peer client to switch the shared capturer
                peers.values().iterator().next().switchCamera();
            } else if (!targetUsers.isEmpty()) {
                // If not connected yet, init peer to access static capturer
                getOrCreatePeer(targetUsers.get(0)).switchCamera();
            }
        });

        // NEW: Toggle Speaker
        binding.btnAudioOutput.setOnClickListener(v -> toggleSpeaker());

        // 5. Start Signaling
        SignalingClient.getInstance().setListener(this);
        checkPermissionsAndStart();
    }

    // --- NEW FEATURE: TIMEOUT LOGIC ---
    private void startCallTimeout() {
        timeoutHandler.postDelayed(() -> {
            // If we are still strictly "connecting" (no active peer connections), end call
            // We check peers.isEmpty() because if we have peers, the call is active.
            if (peers.isEmpty()) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "No answer.", Toast.LENGTH_LONG).show();
//                    Intent intent = new Intent(VideoCallActivity.this, DashboardActivity.class);
//                    intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
//                    startActivity(intent);
                    disconnect();
                });
            }
        }, CALL_TIMEOUT_MS);
    }

    private void cancelTimeout() {
        if (timeoutHandler != null) {
            timeoutHandler.removeCallbacksAndMessages(null);
        }
    }

    // --- NEW FEATURE: SPEAKER/AUDIO ---
    private void setupAudioOutput() {
        // Force audio to speaker by default for video calls
        audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        audioManager.setSpeakerphoneOn(true);
        isSpeakerOn = true;
        updateSpeakerIcon();
    }

    private void toggleSpeaker() {
        isSpeakerOn = !isSpeakerOn;
        audioManager.setSpeakerphoneOn(isSpeakerOn);
        updateSpeakerIcon();
        Toast.makeText(this, isSpeakerOn ? "Speaker On" : "Earpiece", Toast.LENGTH_SHORT).show();
    }

    private void updateSpeakerIcon() {
        // Ensure you have these icons in drawable folder
        binding.btnAudioOutput.setImageResource(isSpeakerOn ? R.drawable.ic_volume_up : R.drawable.ic_phone_in_talk);
    }

    private void checkPermissionsAndStart() {
        String[] permissions = {Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO};
        requestPermissionLauncher.launch(permissions);
    }

    private void setupRecyclerView() {
        peerAdapter = new PeerAdapter();
        LinearLayoutManager layoutManager = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        binding.peersRecyclerView.setLayoutManager(layoutManager);
        binding.peersRecyclerView.setAdapter(peerAdapter);
    }

    private void startCallLogic() {
        // 1. Init Local Camera View
        createLocalRenderer();

        Log.d(TAG, "startCallLogic: Targets=" + targetUsers.toString());

        // 2. Loop through everyone we need to connect with
        if (!targetUsers.isEmpty()) {
            for (String target : targetUsers) {
                boolean iShouldOffer = false;

                if (isCaller) {
                    iShouldOffer = true;
                } else {
                    String originalCallerId = getIntent().getStringExtra("callerId");
                    if (originalCallerId == null) originalCallerId = getIntent().getStringExtra("fromUserId");

                    if (target.equals(originalCallerId)) {
                        iShouldOffer = false;
                    } else {
                        if (localUserId.compareTo(target) > 0) {
                            iShouldOffer = true;
                        }
                    }
                }

                if (iShouldOffer) {
                    Log.d(TAG, "Logic: I (" + localUserId + ") will OFFER to " + target);
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                        getOrCreatePeer(target).createOffer();
                    }, 2000);
                } else {
                    Log.d(TAG, "Logic: I (" + localUserId + ") will send READY to " + target);
                    SignalingClient.getInstance().sendSdpOrIce("READY", "{}", target, roomId);
                }
            }
        }
        updateVideoLayout();
    }

    private void createLocalRenderer() {
        localRenderer = new SurfaceViewRenderer(this);
        localRenderer.init(rootEglBase.getEglBaseContext(), null);
        localRenderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL);
        localRenderer.setMirror(true);
        localRenderer.setEnableHardwareScaler(true);

        userRenderers.put("local", localRenderer);
        pinnedUserId = "local";
        updateVideoLayout();
    }

    private void updateVideoLayout() {
        runOnUiThread(() -> {
            if (pinnedUserId == null || (!userRenderers.containsKey(pinnedUserId) && !pinnedUserId.equals("local"))) {
                if (!peers.isEmpty()) {
                    pinnedUserId = peers.keySet().iterator().next();
                } else {
                    pinnedUserId = "local";
                }
            }

            binding.mainVideoContainer.removeAllViews();

            Set<String> bottomStripUsers = new HashSet<>();
            bottomStripUsers.addAll(userRenderers.keySet());
            if (targetUsers != null) {
                bottomStripUsers.addAll(targetUsers);
            }
            bottomStripUsers.remove(pinnedUserId);

            if (userRenderers.containsKey(pinnedUserId)) {
                SurfaceViewRenderer renderer = userRenderers.get(pinnedUserId);
                if (renderer.getParent() != null) ((ViewGroup) renderer.getParent()).removeView(renderer);
                renderer.setZOrderMediaOverlay(false);
                binding.mainVideoContainer.addView(renderer, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else if (pinnedUserId.equals("local") && userRenderers.containsKey("local")) {
                SurfaceViewRenderer renderer = userRenderers.get("local");
                if (renderer.getParent() != null) ((ViewGroup) renderer.getParent()).removeView(renderer);
                renderer.setZOrderMediaOverlay(false);
                binding.mainVideoContainer.addView(renderer, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }

            peerAdapter.updateList(new ArrayList<>(bottomStripUsers));
        });
    }

    private void pinUser(String userId) {
        if (!userId.equals(pinnedUserId)) {
            pinnedUserId = userId;
            updateVideoLayout();
            Toast.makeText(this, "Pinned: " + (userId.equals("local") ? "You" : userId), Toast.LENGTH_SHORT).show();
        }
    }

    private SimpleWebRTCClient getOrCreatePeer(String remoteUserId) {
        if (peers.containsKey(remoteUserId)) return peers.get(remoteUserId);

        Log.d(TAG, "Creating new Peer for: " + remoteUserId);

        SurfaceViewRenderer remoteRenderer = new SurfaceViewRenderer(this);
        // NO init() call here.
        remoteRenderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL);
        remoteRenderer.setMirror(false);
        remoteRenderer.setEnableHardwareScaler(true);

        userRenderers.put(remoteUserId, remoteRenderer);

        if (pinnedUserId == null || pinnedUserId.equals("local")) {
            pinnedUserId = remoteUserId;
        }
        updateVideoLayout();

        SimpleWebRTCClient client = new SimpleWebRTCClient(this, new SimpleWebRTCClient.Listener() {
            @Override public void onLocalStreamReady() {
                Log.d(TAG, "Local Stream Ready callback for peer: " + remoteUserId);
            }

            @Override public void onRemoteStreamReady() {
                runOnUiThread(() -> {
                    // STOP TIMEOUT because connection is successful
                    cancelTimeout();

                    Toast.makeText(VideoCallActivity.this, "Connected: " + remoteUserId, Toast.LENGTH_SHORT).show();
                    updateVideoLayout();
                });
            }

            @Override public void onLocalSdp(SessionDescription sdp, boolean isOffer) {
                String type = isOffer ? "OFFER" : "ANSWER";
                SignalingClient.getInstance().sendSdpOrIce(type, gson.toJson(sdp), remoteUserId, roomId);
            }

            @Override public void onIceCandidate(IceCandidate candidate) {
                SignalingClient.getInstance().sendSdpOrIce("ICE", gson.toJson(candidate), remoteUserId, roomId);
            }
        });

        client.init(localRenderer, remoteRenderer, rootEglBase.getEglBaseContext());
        client.muteAudio(micMuted);
        client.muteVideo(camMuted);

        peers.put(remoteUserId, client);
        return client;
    }

    @Override
    public void onMessageReceived(SignalingClient.SignalMessage msg) {
        if (msg == null) return;
        if (msg.fromUserId.equals(localUserId)) return;

        if (msg.roomId != null) {
            if (this.roomId == null) {
                this.roomId = msg.roomId;
            } else if (!msg.roomId.equals(this.roomId)) {
                Log.w(TAG, "Room ID Mismatch! Local: " + this.roomId + " vs Msg: " + msg.roomId + ". Adopting msg ID.");
                this.roomId = msg.roomId;
            }
        }

        runOnUiThread(() -> {
            try {
                String senderId = msg.fromUserId;
                JSONObject json;
                if (msg.payload != null && !msg.payload.isEmpty() && !msg.payload.equals("{}")) {
                    try { json = new JSONObject(msg.payload); } catch (Exception e) { json = new JSONObject(); }
                } else {
                    json = new JSONObject();
                }

                switch (msg.type) {
                    case "END_CALL":
                        Toast.makeText(this, "Call ended by host", Toast.LENGTH_LONG).show();
                        // Force disconnect and go to Dashboard
                        Intent intent = new Intent(com.railbit.railbitchat.group.VideoCallActivity.this, MainActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        break;
                    case "READY":
                        getOrCreatePeer(senderId).createOffer();
                        break;
                    case "OFFER":
                        SimpleWebRTCClient peerToAnswer = getOrCreatePeer(senderId);
                        String sdpOffer = json.optString("description");
                        if(sdpOffer.isEmpty()) sdpOffer = json.optString("sdp");
                        if (!sdpOffer.isEmpty()) {
                            peerToAnswer.createAnswer(new SessionDescription(SessionDescription.Type.OFFER, sdpOffer));
                        }
                        break;
                    case "ANSWER":
                        SimpleWebRTCClient peerToSet = getOrCreatePeer(senderId);
                        String sdpAnswer = json.optString("description");
                        if(sdpAnswer.isEmpty()) sdpAnswer = json.optString("sdp");
                        if (!sdpAnswer.isEmpty()) {
                            peerToSet.setRemoteDescription(new SessionDescription(SessionDescription.Type.ANSWER, sdpAnswer));
                        }
                        break;
                    case "ICE":
                        SimpleWebRTCClient peerIce = getOrCreatePeer(senderId);
                        String cand = json.optString("candidate");
                        if(cand.isEmpty()) cand = json.optString("sdp");
                        if (!cand.isEmpty()) {
                            String sdpMid = json.optString("sdpMid");
                            if (sdpMid.isEmpty() || sdpMid.equals("null")) sdpMid = "0";
                            peerIce.addIceCandidate(new IceCandidate(sdpMid, json.optInt("sdpMLineIndex"), cand));
                        }
                        break;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    @Override public void onConnectionEstablished() { }

    private void showParticipantsList() {
        Set<String> allUsers = new HashSet<>();
        allUsers.add("local");
        allUsers.addAll(userRenderers.keySet());
        if (targetUsers != null) {
            allUsers.addAll(targetUsers);
        }

        List<String> sortedList = new ArrayList<>(allUsers);
        Collections.sort(sortedList);

        String[] displayNames = new String[sortedList.size()];
        for (int i = 0; i < sortedList.size(); i++) {
            String uid = sortedList.get(i);
            if (uid.equals("local")) {
                displayNames[i] = "Me (" + localUserId + ")";
            } else {
                boolean isConnected = userRenderers.containsKey(uid) && !uid.equals("local");
                displayNames[i] = "User " + uid + (isConnected ? " [Live]" : " [Connecting...]");
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Participants (" + sortedList.size() + ")")
                .setItems(displayNames, (dialog, which) -> {
                    String sel = sortedList.get(which);
                    if (userRenderers.containsKey(sel) || sel.equals("local")) pinUser(sel);
                    else Toast.makeText(this, "Wait for connection...", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Close", null)
                .show();
    }

    private class PeerAdapter extends RecyclerView.Adapter<PeerAdapter.PeerViewHolder> {
        private List<String> userIds = new ArrayList<>();

        void updateList(List<String> newUserIds) {
            this.userIds = newUserIds;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public PeerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            FrameLayout container = new FrameLayout(parent.getContext());
            container.setLayoutParams(new ViewGroup.LayoutParams(
                    (int) (120 * getResources().getDisplayMetrics().density),
                    ViewGroup.LayoutParams.MATCH_PARENT));
            container.setPadding(8, 8, 8, 8);
            container.setBackgroundColor(Color.DKGRAY);
            return new PeerViewHolder(container);
        }

        @Override
        public void onBindViewHolder(@NonNull PeerViewHolder holder, int position) {
            String userId = userIds.get(position);
            SurfaceViewRenderer renderer = userRenderers.get(userId);

            holder.container.removeAllViews();

            if (renderer != null) {
                if (renderer.getParent() != null) ((ViewGroup) renderer.getParent()).removeView(renderer);
                renderer.setZOrderMediaOverlay(true);
                renderer.setVisibility(View.VISIBLE);
                holder.container.addView(renderer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                TextView placeholder = new TextView(VideoCallActivity.this);
                placeholder.setText("Wait...");
                placeholder.setTextColor(Color.LTGRAY);
                placeholder.setGravity(Gravity.CENTER);
                holder.container.addView(placeholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }

            TextView label = new TextView(VideoCallActivity.this);
            label.setText(userId.equals("local") ? "Me" : userId);
            label.setTextColor(Color.WHITE);
            label.setBackgroundColor(Color.parseColor("#80000000"));
            label.setGravity(Gravity.CENTER);
            label.setTextSize(12);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.BOTTOM;
            holder.container.addView(label, params);

            holder.itemView.setOnClickListener(v -> {
                if(userRenderers.containsKey(userId)) pinUser(userId);
            });
        }

        @Override public int getItemCount() { return userIds.size(); }

        class PeerViewHolder extends RecyclerView.ViewHolder {
            FrameLayout container;
            PeerViewHolder(@NonNull View itemView) { super(itemView); container = (FrameLayout) itemView; }
        }
    }

    private void toggleMic() {
        micMuted = !micMuted;
        for (SimpleWebRTCClient client : peers.values()) client.muteAudio(micMuted);
        binding.btnMic.setAlpha(micMuted ? 0.5f : 1.0f);
        binding.btnMic.setBackgroundResource(micMuted ? R.drawable.circle_bg_red : R.drawable.circle_bg_gray);
    }

    private void toggleCamera() {
        camMuted = !camMuted;
        for (SimpleWebRTCClient client : peers.values()) client.muteVideo(camMuted);
        binding.btnCamera.setAlpha(camMuted ? 0.5f : 1.0f);
        binding.btnCamera.setBackgroundResource(camMuted ? R.drawable.circle_bg_red : R.drawable.circle_bg_gray);
    }

    private void disconnect() {
        cancelTimeout();
        if (isCaller && roomId != null) {
            // We send a special type "END_CALL" to everyone in the room
            // Note: You might need to adjust your Signaling logic if it only supports 1-to-1.
            // But usually, iterating through known peers or sending to specific targets works.

            // Option 1: Send to all connected peers
            for (String targetId : peers.keySet()) {
                SignalingClient.getInstance().sendSdpOrIce("END_CALL", "{}", targetId, roomId);
            }

            // Option 2: Also send to targets who haven't connected yet (if the list exists)
            for (String targetId : targetUsers) {
                if (!peers.containsKey(targetId)) {
                    SignalingClient.getInstance().sendSdpOrIce("END_CALL", "{}", targetId, roomId);
                }
            }
        }

        if (localRenderer != null) localRenderer.release();
        for (SimpleWebRTCClient client : peers.values()) client.release();
        if (rootEglBase != null) rootEglBase.release();

        SimpleWebRTCClient.releaseGlobalResources();

        if (audioManager != null) {
            audioManager.setSpeakerphoneOn(false);
            audioManager.setMode(AudioManager.MODE_NORMAL);
        }

        Intent intent = new Intent(com.railbit.railbitchat.group.VideoCallActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        cancelTimeout();
        SimpleWebRTCClient.releaseGlobalResources();
        super.onDestroy();
    }
}
