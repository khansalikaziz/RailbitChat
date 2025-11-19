package com.railbit.railbitchat.notification;

import android.app.Activity;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import com.railbit.railbitchat.activities.SplashActivity;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.api.ApiService;

import retrofit2.Call;
import retrofit2.Response;


public class MyApplication extends Application {

    public static final String CHANNEL_ID = "call_channel";
    private static Activity currentActivity = null;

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

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity activity) {
                currentActivity = activity;
            }

            @Override
            public void onActivityPaused(Activity activity) {
                if (currentActivity == activity) {
                    currentActivity = null;
                }
            }

            // Other lifecycle methods can be left empty
            @Override public void onActivityCreated(Activity activity, Bundle bundle) {}
            @Override public void onActivityStarted(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {}
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle bundle) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
    }
    public static Activity getCurrentActivity() {
        return currentActivity;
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


