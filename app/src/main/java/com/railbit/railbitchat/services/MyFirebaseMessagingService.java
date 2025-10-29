package com.railbit.railbitchat.services;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import android.util.Log;

public class MyFirebaseMessagingService extends FirebaseMessagingService {
    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        // Handle FCM messages
        Log.d("FCM", "Message: " + remoteMessage.getNotification().getTitle());
        // Handle your notification here (show or process data)
    }

    @Override
    public void onNewToken(String token) {
        // Handle FCM token refresh
        Log.d("FCM", "Refreshed token: " + token);
    }
}

