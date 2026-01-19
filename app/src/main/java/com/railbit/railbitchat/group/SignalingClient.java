package com.railbit.railbitchat.group;


import android.util.Log;
import com.google.gson.Gson;
import com.railbit.railbitchat.utils.Constants;


import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;
import ua.naiksoftware.stomp.Stomp;
import ua.naiksoftware.stomp.StompClient;
import ua.naiksoftware.stomp.dto.StompHeader;

public class SignalingClient {
    private static SignalingClient instance;
    private StompClient stompClient;
    private final Gson gson = new Gson();
    private String currentUserId;
    private Listener listener;

    // Matches your Spring Boot SignalMessage class
    public static class SignalMessage {
        public String type;       // "CALL_INVITE", "OFFER", "ANSWER", "ICE"
        public String roomId;
        public String fromUserId;
        public String toUserId;
        public String payload;    // SDP string, or CSV of userIds for invites
    }

    public interface Listener {
        void onConnectionEstablished();
        void onMessageReceived(SignalMessage message);
    }

    public static SignalingClient getInstance() {
        if (instance == null) instance = new SignalingClient();
        return instance;
    }

    public void init(String userId, String token) {
        this.currentUserId = userId;

        // 1. Define URL (Use ws:// for standard WebSocket or wss:// for secure)
        // If your backend uses SockJS (registry.addEndpoint("/ws").withSockJS()),
        // the Android client usually needs the raw websocket URL: "ws://.../ws/websocket"
//        String url = "ws://192.168.1.211:8080/ws/websocket";

        // Point to the new standard endpoint
        String url = Constants.WS_URL;
        // 2. Setup Headers for Authentication
        List<StompHeader> headers = new ArrayList<>();
        // IMPORTANT: Add the "Bearer" prefix if your backend expects it (standard JWT)
        headers.add(new StompHeader("Authorization", "Bearer " + token));

        // 3. Create Client
        stompClient = Stomp.over(Stomp.ConnectionProvider.OKHTTP, url);

        // 4. CONNECT WITH HEADERS (This was missing or incorrect)
        stompClient.connect(headers);

        stompClient.lifecycle()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(lifecycleEvent -> {
                    switch (lifecycleEvent.getType()) {
                        case OPENED:
                            Log.d("Signaling", "Stomp connection opened");
                            if (listener != null) listener.onConnectionEstablished();
                            subscribeToMyQueue();
                            break;
                        case ERROR:
                            Log.e("Signaling", "Stomp error", lifecycleEvent.getException());
                            break;
                        case CLOSED:
                            Log.d("Signaling", "Stomp connection closed");
                            break;
                    }
                });
    }


    private void subscribeToMyQueue() {
        // Subscribe to Format A: Standard Spring User Destination
        String destA = "/user/" + currentUserId + "/queue/call";

        // Subscribe to Format B: Generic User Queue (Spring handles mapping)
        String destB = "/user/queue/call";

        Log.d("Signaling", "Subscribing to queues: " + destA + " AND " + destB);

        // Helper for subscription logic
        io.reactivex.functions.Consumer<ua.naiksoftware.stomp.dto.StompMessage> onNext = topicMessage -> {
            String json = topicMessage.getPayload();
            Log.d("Signaling", "RAW MESSAGE RECEIVED: " + json);
            try {
                SignalMessage msg = gson.fromJson(json, SignalMessage.class);
                if (listener != null) {
                    Log.d("Signaling", "Dispatching " + msg.type + " to Listener");
                    listener.onMessageReceived(msg);
                } else {
                    Log.e("Signaling", "Listener is NULL for " + msg.type);
                }
            } catch (Exception e) {
                Log.e("Signaling", "JSON Parse Error: " + e.getMessage());
            }
        };

        // Subscribe to BOTH
        stompClient.topic(destA).subscribe(onNext, throwable -> Log.e("Signaling", "Sub Error A", throwable));
        stompClient.topic(destB).subscribe(onNext, throwable -> Log.e("Signaling", "Sub Error B", throwable));
    }







    // ----------------------------------------------------
    // METHODS TO HIT YOUR BACKEND CONTROLLER
    // ----------------------------------------------------

    // Matches @MessageMapping("/call.invite")
    // OLD: public void sendInvite(String calleeCsv) { ... }

    // NEW: Accept roomId as the second parameter
    // Matches @MessageMapping("/call.invite")
    public void sendInvite(String calleeCsv, String roomId) {
        SignalMessage msg = new SignalMessage();
        msg.type = "CALL_INVITE";
        msg.fromUserId = currentUserId;
        msg.toUserId = calleeCsv;
        msg.roomId = roomId;

        // --- CRITICAL FIX: Send raw CSV string ("2,3") so backend can split it ---
        msg.payload = calleeCsv;
        // -----------------------------------------------------------------------

        Log.d("Signaling", "Sending CALL_INVITE to [" + calleeCsv + "] with RoomID: " + roomId);

        // --- FIX: Endpoint must match controller @MessageMapping("/call.invite") ---
        stompClient.send("/app/call.invite", gson.toJson(msg)).subscribe();
    }



    // Matches @MessageMapping("/call.answer")
    public void sendAnswerSignal(SignalMessage originalInvite) {
        SignalMessage msg = new SignalMessage();
        msg.type = "CALL_ANSWER";
        msg.roomId = originalInvite.roomId;
        msg.toUserId = originalInvite.fromUserId; // Reply to caller

        stompClient.send("/app/call.answer", gson.toJson(msg)).subscribe();
    }

    // Matches @MessageMapping("/call.signal")
    public void sendSdpOrIce(String type, String payload, String toUser, String roomId) {
        if (toUser == null || toUser.isEmpty()) {
            Log.e("Signaling", "Cannot send " + type + " because toUser is missing.");
            return;
        }

        SignalMessage msg = new SignalMessage();
        msg.type = type; // "OFFER", "ANSWER", or "ICE"
        msg.roomId = roomId;
        msg.fromUserId = currentUserId; // Set for clarity, though backend will set it from Principal
        msg.toUserId = toUser;
        msg.payload = payload;

        stompClient.send("/app/call.signal", gson.toJson(msg)).subscribe();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }
}

