package com.railbit.railbitchat.notification;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import android.util.Log;

import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;

import retrofit2.Call;
import retrofit2.Response;


public class MyApplication extends Application {

    public static final String CHANNEL_ID = "call_channel";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();


        new Thread(() -> {
            try {
                ApiService warmupService = ApiClient.getApiService(this);
                // HEAD request to base URL (fast, no body)
                Call<Void> warmupCall = warmupService.warmup();  // Add this endpoint to ApiService below
                Response<Void> response = warmupCall.execute();  // Synchronous for warmup
                Log.d("Warmup", "Connection warmed in: " + response.code());
            } catch (Exception e) {
                Log.w("Warmup", "Warmup failed (normal on first run): " + e.getMessage());
            }
        }).start();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Call Notifications",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Notifications for incoming calls");

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}


