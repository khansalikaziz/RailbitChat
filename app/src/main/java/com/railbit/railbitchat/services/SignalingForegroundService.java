package com.railbit.railbitchat.services;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.IncomingCallActivity;
import com.railbit.railbitchat.models.SignalingMessage;
import com.railbit.railbitchat.webrtc.SignalingClient;
import com.railbit.railbitchat.webrtc.WebRTCManager;

import org.webrtc.IceCandidate;
import org.webrtc.SessionDescription;

import java.util.List;

public class SignalingForegroundService extends Service {

    private static final String TAG = "SignalingForegroundSvc";
    public static final String CHANNEL_ID = "signaling_service_channel";
    private SignalingClient signalingClient;
    private long userId;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "🟢 Service onStartCommand() called - flags: " + flags + ", startId: " + startId);

        // Handle null intent (system restart)
        if (intent == null) {
            Log.w(TAG, "Intent is null - retrieving userId from SharedPreferences");
            SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
            userId = prefs.getLong("USER_ID", -1);
        } else {
            userId = intent.getLongExtra("USER_ID", -1);
        }

        // Validate userId
        if (userId == -1) {
            Log.e(TAG, "Invalid userId - stopping service");
            stopSelf();
            return START_NOT_STICKY;
        }

        Log.d(TAG, "Starting service for user: " + userId);

        createNotificationChannel();

        // Minimal foreground notification to keep service alive
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("App is running")
                .setContentText("Waiting for incoming calls...")
                .setSmallIcon(R.drawable.ic_call_made)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .build();

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                        this,
                        1000,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                );
                Log.d(TAG, "✅ Started foreground with DATA_SYNC type");
            } else {
                startForeground(1000, notification);
                Log.d(TAG, "✅ Started foreground (legacy)");
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to start foreground service", e);
            stopSelf();
            return START_NOT_STICKY;
        }

        // Only start signaling if not already connected
        if (signalingClient == null || !signalingClient.isConnected()) {
            startSignaling();
        } else {
            Log.d(TAG, "SignalingClient already connected");
        }

        return START_STICKY;
    }

    private void startSignaling() {
        Log.d(TAG, "Initializing SignalingClient for user: " + userId);

        // ✅ Service sets the PRIMARY callback - handles ALL incoming calls
        WebRTCManager.getInstance().initialize(userId, new SignalingClient.SignalingCallback() {
            @Override
            public void onCallRequest(SignalingMessage message) {
                Log.e(TAG, "🚨🚨🚨 Service.onCallRequest() CALLED 🚨🚨🚨"); // Use Log.e for visibility
                Log.e(TAG, "SenderId: " + message.getSenderId());
                Log.e(TAG, "CallType: " + message.getCallType());

                // ✅ Only validate senderId
                if (message.getSenderId() == null) {
                    Log.e(TAG, "❌ SenderId is NULL - cannot process call");
                    return;
                }

                String callType = message.getCallType();
                if (callType == null || callType.isEmpty()) {
                    callType = "VIDEO";
                    Log.w(TAG, "callType null - defaulting to VIDEO");
                }

                // ✅ Use fallback for callerName
                String callerName = message.getSenderName();
                Long callerId = message.getSenderId();
                if (callerName == null || callerName.isEmpty()) {
                    callerName = message.getSenderName();
                    Log.w(TAG, "No senderName - using fallback: " + callerName);
                }

                String callerPhoto = message.getSenderPhoto();

                // ✅ ALWAYS launch IncomingCallActivity (works in background with full-screen intent)
                // No foreground check needed - activity will show on lock screen if app is background
                Log.d(TAG, "Launching IncomingCallActivity for call from: " + callerName);
                Log.d(TAG, "pHOTO :"+callerPhoto);
                IncomingCallActivity.start(SignalingForegroundService.this, callerId, callerName, callerPhoto, callType);

                // ✅ Optional: Also show notification for redundancy
                showIncomingCallNotification(callerName, message.getSenderId(), callType, callerPhoto);
            }

            @Override
            public void onCallAccept(SignalingMessage message) {
                Log.d(TAG, "Call accepted by: " + message.getSenderId());
            }

            @Override
            public void onCallReject(SignalingMessage message) {
                Log.d(TAG, "Call rejected by: " + message.getSenderId());
            }

            @Override
            public void onCallEnd(SignalingMessage message) {
                Log.d(TAG, "Call ended by: " + message.getSenderId());
                // Cancel notification
                NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (manager != null) {
                    manager.cancel(1001);
                }
            }

            @Override
            public void onOfferReceived(SessionDescription sdp) {}

            @Override
            public void onAnswerReceived(SessionDescription sdp) {}

            @Override
            public void onIceCandidateReceived(IceCandidate iceCandidate) {}

            @Override
            public void onConnectionStateChange(boolean connected) {
                Log.d(TAG, "Signaling connection state: " + (connected ? "Connected" : "Disconnected"));
                // Notify MainActivity via broadcast if needed (for UI updates)
            }
        });

        // Get reference from WebRTCManager
        signalingClient = WebRTCManager.getInstance().getSignalingClient();
    }

    // ✅ New: Helper to show notification (fallback/redundancy)
    private void showIncomingCallNotification(String callerName, long callerId, String callType, String callerPhoto) {
        Intent serviceIntent = new Intent(this, IncomingCallNotificationService.class);
        serviceIntent.putExtra("callerName", callerName);
        serviceIntent.putExtra("callerId", callerId);
        serviceIntent.putExtra("callType", callType);
        serviceIntent.putExtra("callerPhoto", callerPhoto);

        try {
            ContextCompat.startForegroundService(this, serviceIntent);
            Log.d(TAG, "✅ Started IncomingCallNotificationService as fallback");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to start notification service", e);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "Service destroyed");
        if (signalingClient != null) {
            signalingClient.disconnect();
            signalingClient = null;
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Signaling Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Keeps connection alive for incoming calls");
            channel.setShowBadge(false);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
                Log.d(TAG, "✅ Notification channel created");
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "🟢 Service onCreate() called");
    }
}

