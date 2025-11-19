package com.railbit.railbitchat.webrtc;

import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.railbit.railbitchat.models.SignalingMessage;
import com.railbit.railbitchat.utils.Constants;

import org.webrtc.IceCandidate;
import org.webrtc.SessionDescription;

import java.util.HashMap;
import java.util.Map;

import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.CompositeDisposable;
import io.reactivex.schedulers.Schedulers;
import ua.naiksoftware.stomp.Stomp;
import ua.naiksoftware.stomp.StompClient;
import ua.naiksoftware.stomp.dto.LifecycleEvent;

public class SignalingClient {

    private static final String TAG = "SignalingClient";
//    private static final String WS_URL = "ws://192.168.1.211:8080/ws/websocket";
private static final String WS_URL = Constants.WS_URL;

    private StompClient stompClient;
    private CompositeDisposable compositeDisposable;
    private Gson gson;
    private SignalingCallback callback;
    private Long userId;
    private boolean isConnected = false;

    public interface SignalingCallback {
        void onCallRequest(SignalingMessage message);
        void onCallAccept(SignalingMessage message);
        void onCallReject(SignalingMessage message);
        void onCallEnd(SignalingMessage message);
        void onOfferReceived(SessionDescription sdp);
        void onAnswerReceived(SessionDescription sdp);
        void onIceCandidateReceived(IceCandidate iceCandidate);
        void onConnectionStateChange(boolean connected);
    }

    public SignalingClient(Long userId, SignalingCallback callback) {
        this.userId = userId;
        this.callback = callback;
        this.gson = new Gson();
        this.compositeDisposable = new CompositeDisposable();
        Log.d(TAG, "🔧 SignalingClient created for User ID: " + userId);
    }

    public void connect() {
        Log.d(TAG, "🔌 Attempting to connect to: " + WS_URL);
        Log.d(TAG, "👤 User ID: " + userId);

        stompClient = Stomp.over(Stomp.ConnectionProvider.OKHTTP, WS_URL);
        stompClient.withClientHeartbeat(10000).withServerHeartbeat(10000);

        compositeDisposable.add(stompClient.lifecycle()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(lifecycleEvent -> {
                    switch (lifecycleEvent.getType()) {
                        case OPENED:
                            Log.d(TAG, "✅ STOMP connection OPENED");
                            isConnected = true;
                            callback.onConnectionStateChange(true);
                            subscribeToCallEvents();
                            break;

                        case ERROR:
                            Log.e(TAG, "❌ STOMP connection ERROR");
                            isConnected = false;
                            callback.onConnectionStateChange(false);

                            if (lifecycleEvent.getException() != null) {
                                Log.e(TAG, "Error details: " + lifecycleEvent.getException().getMessage());
                                lifecycleEvent.getException().printStackTrace();
                            }
                            break;

                        case CLOSED:
                            Log.d(TAG, "🔌 STOMP connection CLOSED");
                            isConnected = false;
                            callback.onConnectionStateChange(false);
                            break;

                        case FAILED_SERVER_HEARTBEAT:
                            Log.e(TAG, "💔 Server heartbeat FAILED");
                            break;
                    }
                }, throwable -> {
                    Log.e(TAG, "❌ Lifecycle subscription error", throwable);
                }));

        stompClient.connect();
    }

    private void subscribeToCallEvents() {
        // ✅ Subscribe to topic instead of queue
        String subscriptionPath = "/topic/user/" + userId + "/call";
        Log.d(TAG, "📡 SUBSCRIBING to: " + subscriptionPath);

        compositeDisposable.add(stompClient.topic(subscriptionPath)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(topicMessage -> {
                    Log.d(TAG, "📨 ✅ MESSAGE RECEIVED!");
                    Log.d(TAG, "📦 Payload: " + topicMessage.getPayload());
                    handleIncomingMessage(topicMessage.getPayload());
                }, throwable -> {
                    Log.e(TAG, "❌ SUBSCRIPTION ERROR", throwable);
                    Log.e(TAG, "Failed to subscribe to: " + subscriptionPath);
                }));

        Log.d(TAG, "🎯 Subscription request sent for: " + subscriptionPath);
    }

    private void handleIncomingMessage(String payload) {
        try {
            Log.d(TAG, "🔍 Parsing message...");
            SignalingMessage message = gson.fromJson(payload, SignalingMessage.class);
            Log.d(TAG, "📩 Message type: " + message.getType());
            Log.d(TAG, "📩 From: " + message.getSenderId() + " To: " + message.getReceiverId());

            switch (message.getType()) {
                case "CALL_REQUEST":
                    Log.d(TAG, "📞 CALL_REQUEST from: " + message.getSenderName());
                    callback.onCallRequest(message);
                    break;

                case "CALL_ACCEPT":
                    Log.d(TAG, "✅ CALL_ACCEPT received");
                    callback.onCallAccept(message);
                    break;

                case "CALL_REJECT":
                    Log.d(TAG, "❌ CALL_REJECT received");
                    callback.onCallReject(message);
                    break;

                case "CALL_END":
                    Log.d(TAG, "📴 CALL_END received");
                    callback.onCallEnd(message);
                    break;

                case "OFFER":
                    Log.d(TAG, "📤 OFFER received");
                    JsonObject dataObj = gson.fromJson(gson.toJson(message.getData()), JsonObject.class);
                    SessionDescription offer = new SessionDescription(
                            SessionDescription.Type.OFFER,
                            dataObj.get("sdp").getAsString()
                    );
                    callback.onOfferReceived(offer);
                    break;

                case "ANSWER":
                    Log.d(TAG, "📥 ANSWER received");
                    JsonObject answerObj = gson.fromJson(gson.toJson(message.getData()), JsonObject.class);
                    SessionDescription answer = new SessionDescription(
                            SessionDescription.Type.ANSWER,
                            answerObj.get("sdp").getAsString()
                    );
                    callback.onAnswerReceived(answer);
                    break;

                case "ICE_CANDIDATE":
                    Log.d(TAG, "🧊 ICE_CANDIDATE received");
                    JsonObject candidateObj = gson.fromJson(gson.toJson(message.getData()), JsonObject.class);
                    IceCandidate iceCandidate = new IceCandidate(
                            candidateObj.get("sdpMid").getAsString(),
                            candidateObj.get("sdpMLineIndex").getAsInt(),
                            candidateObj.get("candidate").getAsString()
                    );
                    callback.onIceCandidateReceived(iceCandidate);
                    break;

                default:
                    Log.w(TAG, "⚠️ Unknown message type: " + message.getType());
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ Error parsing message", e);
            e.printStackTrace();
        }
    }

    public void sendCallRequest(Long receiverId, String callType) {
        if (!isConnected) {
            Log.e(TAG, "❌ Cannot send - not connected");
            return;
        }

        Log.d(TAG, "📞 Sending CALL_REQUEST");
        Log.d(TAG, "   From: " + userId + " To: " + receiverId);
        Log.d(TAG, "   Type: " + callType);

        SignalingMessage message = new SignalingMessage(
                "CALL_REQUEST",
                userId,
                receiverId,
                callType,
                null
        );
        sendMessage("/app/call.request", message);
    }

    public void sendCallAccept(Long receiverId, String callType) {
        Log.d(TAG, "✅ Sending CALL_ACCEPT to: " + receiverId);
        SignalingMessage message = new SignalingMessage(
                "CALL_ACCEPT",
                userId,
                receiverId,
                callType,
                null
        );
        sendMessage("/app/call.accept", message);
    }

    public void sendCallReject(Long receiverId) {
        Log.d(TAG, "❌ Sending CALL_REJECT to: " + receiverId);
        SignalingMessage message = new SignalingMessage(
                "CALL_REJECT",
                userId,
                receiverId,
                null,
                null
        );
        sendMessage("/app/call.reject", message);
    }

    public void sendCallEnd(Long receiverId) {
        Log.d(TAG, "📴 Sending CALL_END to: " + receiverId);
        SignalingMessage message = new SignalingMessage(
                "CALL_END",
                userId,
                receiverId,
                null,
                null
        );
        sendMessage("/app/call.end", message);
    }

    public void sendOffer(Long receiverId, SessionDescription sdp) {
        Log.d(TAG, "📤 Sending OFFER to: " + receiverId);
        Map<String, String> data = new HashMap<>();
        data.put("type", sdp.type.canonicalForm());
        data.put("sdp", sdp.description);

        SignalingMessage message = new SignalingMessage(
                "OFFER",
                userId,
                receiverId,
                null,
                data
        );
        sendMessage("/app/offer", message);
    }

    public void sendAnswer(Long receiverId, SessionDescription sdp) {
        Log.d(TAG, "📥 Sending ANSWER to: " + receiverId);
        Map<String, String> data = new HashMap<>();
        data.put("type", sdp.type.canonicalForm());
        data.put("sdp", sdp.description);

        SignalingMessage message = new SignalingMessage(
                "ANSWER",
                userId,
                receiverId,
                null,
                data
        );
        sendMessage("/app/answer", message);
    }

    public void sendIceCandidate(Long receiverId, IceCandidate iceCandidate) {
        Log.d(TAG, "🧊 Sending ICE_CANDIDATE to: " + receiverId);
        Map<String, Object> data = new HashMap<>();
        data.put("sdpMid", iceCandidate.sdpMid);
        data.put("sdpMLineIndex", iceCandidate.sdpMLineIndex);
        data.put("candidate", iceCandidate.sdp);

        SignalingMessage message = new SignalingMessage(
                "ICE_CANDIDATE",
                userId,
                receiverId,
                null,
                data
        );
        sendMessage("/app/ice.candidate", message);
    }

    private void sendMessage(String destination, SignalingMessage message) {
        if (stompClient != null && stompClient.isConnected()) {
            String json = gson.toJson(message);
            Log.d(TAG, "📤 Sending to: " + destination);
            Log.d(TAG, "📦 Message: " + json);

            compositeDisposable.add(stompClient.send(destination, json)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(
                            () -> Log.d(TAG, "✅ Message sent successfully"),
                            throwable -> {
                                Log.e(TAG, "❌ Error sending message", throwable);
                                throwable.printStackTrace();
                            }
                    ));
        } else {
            Log.e(TAG, "❌ Cannot send - Stomp client not connected");
        }
    }

    public boolean isConnected() {
        return isConnected && stompClient != null && stompClient.isConnected();
    }

    public void disconnect() {
        Log.d(TAG, "🔌 Disconnecting...");

        if (stompClient != null) {
            stompClient.disconnect();
        }

        if (compositeDisposable != null && !compositeDisposable.isDisposed()) {
            compositeDisposable.dispose();
        }

        isConnected = false;
    }

    // ✅ Add this method to SignalingClient
    public void updateCallback(SignalingCallback newCallback) {
        Log.d(TAG, "📝 Updating callback");
        this.callback = newCallback;
    }

    // ✅ Gracefully end the call but keep STOMP connection alive
    public void endCallSession() {
        Log.d(TAG, "🚪 Ending call session (keeping STOMP alive)");

        // Dispose only topic subscriptions, not the main socket
        if (compositeDisposable != null && !compositeDisposable.isDisposed()) {
            compositeDisposable.clear(); // Unsubscribe from topics
        }

        // Re-subscribe to the user topic so incoming calls still work
        if (stompClient != null && stompClient.isConnected()) {
            subscribeToCallEvents();
        }
    }
    public void resubscribe() {
        Log.d(TAG, "🔄 Resubscribing to topics after network change...");

        // 1. Check if we have a client instance
        if (stompClient == null) {
            Log.e(TAG, "❌ Cannot resubscribe: StompClient is null");
            return;
        }

        // 2. If the client is not connected, we need to Connect again entirely.
        if (!stompClient.isConnected()) {
            Log.d(TAG, "⚠️ StompClient disconnected. Triggering full connect().");
            connect(); // This will handle connection + subscribing in the OPENED event
            return;
        }

        // 3. If we ARE connected, but just lost subscriptions (e.g. clear() was called),
        // we need to clear any dead disposables and subscribe again.
        if (compositeDisposable != null) {
            compositeDisposable.clear();
        } else {
            compositeDisposable = new CompositeDisposable();
        }

        // 4. Re-run the internal subscription logic
        subscribeToCallEvents();
    }


}

