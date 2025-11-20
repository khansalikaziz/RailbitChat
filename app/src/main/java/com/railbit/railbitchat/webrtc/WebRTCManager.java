package com.railbit.railbitchat.webrtc;

import android.util.Log;

import com.railbit.railbitchat.models.SignalingMessage;

import org.webrtc.IceCandidate;
import org.webrtc.SessionDescription;

public class WebRTCManager {

    private static WebRTCManager instance;
    private SignalingClient signalingClient;
    private SignalingClient.SignalingCallback currentCallback;
    private SignalingClient.SignalingCallback mainCallback; // ✅ Store main callback
    private SignalingClient.SignalingCallback activeCallback;

    private WebRTCManager() {}

    public static synchronized WebRTCManager getInstance() {
        if (instance == null) {
            instance = new WebRTCManager();
        }
        return instance;
    }

    public void initialize(Long userId, SignalingClient.SignalingCallback callback) {
        this.mainCallback = callback; // ✅ Store MainActivity callback
        this.activeCallback = callback;
        if (signalingClient == null) {
            // Create wrapper callback that forwards to currentCallback
            signalingClient = new SignalingClient(userId, new SignalingClient.SignalingCallback() {
                @Override
                public void onCallRequest(SignalingMessage message) {
                    if (currentCallback != null) {
                        currentCallback.onCallRequest(message);
                    }
                }

                @Override
                public void onCallAccept(SignalingMessage message) {
                    if (currentCallback != null) {
                        currentCallback.onCallAccept(message);
                    }
                }

                @Override
                public void onCallReject(SignalingMessage message) {
                    if (currentCallback != null) {
                        currentCallback.onCallReject(message);
                    }
                }

                @Override
                public void onCallEnd(SignalingMessage message) {
                    if (currentCallback != null) {
                        currentCallback.onCallEnd(message);
                    }
                }

                @Override
                public void onOfferReceived(SessionDescription sdp) {
                    if (currentCallback != null) {
                        currentCallback.onOfferReceived(sdp);
                    }
                }

                @Override
                public void onAnswerReceived(SessionDescription sdp) {
                    if (currentCallback != null) {
                        currentCallback.onAnswerReceived(sdp);
                    }
                }

                @Override
                public void onIceCandidateReceived(IceCandidate iceCandidate) {
                    if (currentCallback != null) {
                        currentCallback.onIceCandidateReceived(iceCandidate);
                    }
                }

                @Override
                public void onConnectionStateChange(boolean connected) {
                    if (currentCallback != null) {
                        currentCallback.onConnectionStateChange(connected);
                    }
                }
            });
            signalingClient.connect();
        }
        currentCallback = callback;
    }

    public void setCallback(SignalingClient.SignalingCallback callback) {
        Log.d("TAG", "Setting temporary callback");
        this.activeCallback = callback;

        // Forward to SignalingClient (you'll need to add this method)
        if (signalingClient != null) {
            signalingClient.updateCallback(callback);
        }
    }

    public void restoreMainCallback() {
        Log.d("TAG", "Restoring main callback");
        if (mainCallback != null && signalingClient != null) {
            this.activeCallback = mainCallback;
            signalingClient.updateCallback(mainCallback);
        }
    }

    public SignalingClient getSignalingClient() {
        return signalingClient;
    }

    public boolean isConnected() {
        return signalingClient != null && signalingClient.isConnected();
    }

    public void disconnect() {
        if (signalingClient != null) {
            signalingClient.disconnect();
            signalingClient = null;
        }
        currentCallback = null;
    }

    // Add this method to allow resetting the singleton
    public void reset() {
        if (signalingClient != null) {
            // Perform any cleanup inside signalingClient if needed
            signalingClient = null;
        }

        // If you have a PeerConnectionFactory, you might want to dispose of it
        // or keep it alive depending on your architecture.
        // Usually, nulling the instance is the safest way to ensure a fresh start.
        instance = null;
    }


}

