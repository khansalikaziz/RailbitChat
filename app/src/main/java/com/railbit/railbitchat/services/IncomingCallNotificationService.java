package com.railbit.railbitchat.services;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import com.railbit.railbitchat.R;
import com.railbit.railbitchat.activities.IncomingCallActivity;


public class IncomingCallNotificationService extends Service {

    private static final String TAG = "IncomingCallNotifSvc";
    public static final String CHANNEL_ID = "incoming_call_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final long CALL_TIMEOUT_MS = 40_000;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }


    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "🔔 onStartCommand() called");

        // ✅ Create notification channel FIRST
        createNotificationChannel();

        // ✅ Start foreground IMMEDIATELY with placeholder
        Notification placeholderNotification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_call_made)
                .setContentTitle("Incoming Call")
                .setContentText("Processing...")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build();

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        placeholderNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                );
                Log.d(TAG, "✅ startForeground() called immediately");
            } else {
                startForeground(NOTIFICATION_ID, placeholderNotification);
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to start foreground", e);
            stopSelf();
            return START_NOT_STICKY;
        }

        // Process intent
        if (intent == null) {
            Log.e(TAG, "Intent is null - stopping service");
            stopSelf();
            return START_NOT_STICKY;
        }

        String callerName = intent.getStringExtra("callerName");
        long callerId = intent.getLongExtra("callerId", -1);
        String callType = intent.getStringExtra("callType");
        String callerPhoto = intent.getStringExtra("callerPhoto");

        Log.d("Call Data -: ", "Received - callerName: " + callerName + ", callerId: " + callerId + ", callType: " + callType);

        // ✅ ONLY validate callerId
        if (callerId == -1) {
            Log.e(TAG, "Missing callerId - stopping service");
            stopSelf();
            return START_NOT_STICKY;
        }

        // ✅ Use fallback for callerName if null
        if (callerName == null || callerName.isEmpty()) {
            callerName = "User " + callerId;
            Log.w(TAG, "No callerName - using fallback: " + callerName);
        }

        // ✅ Default callType to VIDEO if null
        if (callType == null || callType.isEmpty()) {
            callType = "VIDEO";
            Log.w(TAG, "No callType - defaulting to VIDEO");
        }

        Log.d(TAG, "✅ Processing call from " + callerName);

        // Update notification
        updateNotification(callerName, callerId, callType, callerPhoto);

        // Timeout
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Log.d(TAG, "⏰ Call timeout - stopping service");
            stopForeground(true);
            stopSelf();
        }, CALL_TIMEOUT_MS);

        return START_NOT_STICKY;
    }


    private void updateNotification(String callerName, long callerId, String callType, String callerPhoto) {
        Log.d(TAG, "Updating notification with caller info");

        // Create PendingIntent with ALL required data
        Intent activityIntent = new Intent(this, IncomingCallActivity.class);
        activityIntent.putExtra("CALLER_ID", callerId);
        activityIntent.putExtra("CALLER_NAME", callerName);
        activityIntent.putExtra("CALLER_PHOTO", callerPhoto);
        activityIntent.putExtra("CALL_TYPE", callType);
        activityIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                activityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Build updated notification
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_call_made)
                .setContentTitle("📞 Incoming Call")
                .setContentText("Call from " + callerName)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setFullScreenIntent(pendingIntent, true) // ✅ Add this for lock screen
                .build();

        // Update the existing foreground notification
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            notificationManager.notify(NOTIFICATION_ID, notification);
            Log.d(TAG, "✅ Notification updated with caller info");
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Incoming Calls";
            String description = "Notifications for incoming calls";
            int importance = NotificationManager.IMPORTANCE_HIGH;

            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.setSound(null, null);
            channel.enableVibration(false);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "Service destroyed");
    }
}
