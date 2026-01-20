package com.railbit.railbitchat.activities;

import android.Manifest;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.adapters.ViewPagerAdapter;
import com.railbit.railbitchat.api.WebSocketClient;
import com.railbit.railbitchat.services.IncomingCallNotificationService;
import com.railbit.railbitchat.services.SignalingForegroundService;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import com.railbit.railbitchat.webrtc.SignalingClient;
import com.railbit.railbitchat.webrtc.WebRTCManager;

import org.json.JSONObject;


public class MainActivity extends AppCompatActivity implements com.railbit.railbitchat.group.SignalingClient.Listener {

    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private Toolbar toolbar;
    private ViewPagerAdapter viewPagerAdapter;
    private static final int NOTIFICATION_PERMISSION_CODE = 100;

    private final String[] tabTitles = {"CHATS", "GROUPS", "CALLS"};

    // Add flag to prevent recursive calls

    private Handler mainHandler;

    private Long currentUserId;

    private com.railbit.railbitchat.group.SignalingClient signalingClient;
    private boolean isConnected = false;
    private String token;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);
        token = prefsManager.getToken();

        signalingClient = com.railbit.railbitchat.group.SignalingClient.getInstance();
        signalingClient.setListener(this);
        currentUserId = SharedPrefsManager.getInstance(getApplicationContext()).getUserId();
        if (currentUserId != null && token != null) {
            signalingClient.init(String.valueOf(currentUserId), token);
        }

        mainHandler = new Handler(Looper.getMainLooper());
        initViews();
        setupToolbar();
        setupViewPager();



        if (!isServiceRunning(SignalingForegroundService.class)) {
            Intent serviceIntent = new Intent(this, SignalingForegroundService.class);
            serviceIntent.putExtra("USER_ID", currentUserId);

            ContextCompat.startForegroundService(this, serviceIntent);
            Log.d("TAG", "✅ Started SignalingForegroundService");
        } else {
            Log.d("TAG", "✅ SignalingForegroundService already running");
//            Intent serviceIntent = new Intent(this, SignalingForegroundService.class);
//            serviceIntent.putExtra("USER_ID", currentUserId);
//
//            ContextCompat.startForegroundService(this, serviceIntent);
        }

        checkNotificationPermission();
        observeSignalingState();
        connectWebSocket();

        registerNetworkCallback();
    }
    @Override
    public void onConnectionEstablished() {
        isConnected = true;
        runOnUiThread(() ->
                Toast.makeText(this, "Group Server Connected!", Toast.LENGTH_SHORT).show()
        );
    }

    @Override
    public void onMessageReceived(com.railbit.railbitchat.group.SignalingClient.SignalMessage msg) {
        runOnUiThread(() -> {
            if (msg == null) return;
            Log.d("Dashboard", "Msg: " + msg.type + " from " + msg.fromUserId);

            if ("CALL_INVITE".equals(msg.type)) {
                try {
                    String roomId = null;

                    // 1. Priority: Check top-level roomId (Used for Group Calls from Backend)
                    if (msg.roomId != null && !msg.roomId.isEmpty()) {
                        roomId = msg.roomId;
                    }

                    // 2. Fallback: Check payload (Used for legacy/direct calls)
                    if (roomId == null && msg.payload != null && !msg.payload.isEmpty()) {
                        try {
                            JSONObject json = new JSONObject(msg.payload);
                            roomId = json.optString("roomId");
                        } catch (Exception e) {
                            Log.w("Dashboard", "Payload was not JSON or empty: " + e.getMessage());
                        }
                    }

                    // 3. Final Check
                    if (roomId != null && !roomId.isEmpty()) {
                        Log.d("Dashboard", "Incoming Call from: " + msg.fromUserId + " Room: " + roomId);
                        Intent intent = new Intent(this, com.railbit.railbitchat.group.IncomingCallActivity.class);
                        intent.putExtra("roomId", roomId);
                        intent.putExtra("fromUserId", msg.fromUserId);
                        startActivity(intent);
                    } else {
                        Log.e("Dashboard", "ERROR: Invite received but RoomID is missing.");
                    }

                } catch (Exception e) {
                    Log.e("Dashboard", "Error processing invite: " + e.getMessage());
                    e.printStackTrace();
                }
            }
        });
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        NOTIFICATION_PERMISSION_CODE);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("TAG", "Notification permission granted");
            } else {
                Log.w("TAG", "Notification permission denied");
                Toast.makeText(this, "Notification permission is required for chat features",
                        Toast.LENGTH_LONG).show();
                checkNotificationPermission();
            }
        }
    }

    private boolean isServiceRunning(Class<?> serviceClass) {
        ActivityManager manager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;

        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (serviceClass.getName().equals(service.service.getClassName())) {
                return true;
            }
        }
        return false;
    }

    private void observeSignalingState() {
        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
        if (signalingClient != null) {
            boolean isConnected = signalingClient.isConnected();
            Log.d("TAG", "Signaling state: " + (isConnected ? "Connected" : "Disconnected"));
            runOnUiThread(() -> updateConnectionUI(isConnected));
        } else {
            Log.w("TAG", "SignalingClient not ready yet");
            updateConnectionUI(false);
        }
    }

    private void updateConnectionUI(boolean connected) {

        if (connected) {
//            Toast.makeText(getApplicationContext(),"● Online",Toast.LENGTH_LONG).show();
        } else {
//            Toast.makeText(getApplicationContext(),"● Offline",Toast.LENGTH_LONG).show();
            if (!isServiceRunning(SignalingForegroundService.class)) {
                Intent serviceIntent = new Intent(this, SignalingForegroundService.class);
                serviceIntent.putExtra("USER_ID", currentUserId);

                ContextCompat.startForegroundService(this, serviceIntent);
                Log.d("TAG", "✅ Started SignalingForegroundService");
            } else {
                Log.d("TAG", "✅ SignalingForegroundService already running");
            }

        }
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tabLayout = findViewById(R.id.tabLayout);
        viewPager = findViewById(R.id.viewPager);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Business Chat");
        }
    }

    private void setupViewPager() {
        viewPagerAdapter = new ViewPagerAdapter(this);
        viewPager.setAdapter(viewPagerAdapter);

        new TabLayoutMediator(tabLayout, viewPager,
                (tab, position) -> tab.setText(tabTitles[position])
        ).attach();

        // Set default tab to Chats
        viewPager.setCurrentItem(0, false);
    }

    private void connectWebSocket() {
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);
        String token = prefsManager.getToken();

        if (token != null && !token.isEmpty()) {
            WebSocketClient.getInstance().connect(token);
            Log.d("TAG", "WebSocket connection initiated");
        } else {
            Log.w("TAG", "No token found, cannot connect WebSocket");
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_new_group) {
            startActivityForResult(new Intent(this, CreateGroupActivity.class), 100);
            return true;
        } else if (id == R.id.action_new_chat) {
            // Open contacts activity
            startActivity(new Intent(this, ContactsActivity.class));
            return true;
        } else if (id == R.id.action_settings) {
            // Open settings
            Toast.makeText(this, "Settings", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.action_profile) {
            // Open profile
            startActivity(new Intent(this, ProfileActivity.class));
            return true;
        } else if (id == R.id.action_reconnect) {
            Toast.makeText(getApplicationContext(),"● Reconnecting...",Toast.LENGTH_LONG).show();
            if (!isServiceRunning(SignalingForegroundService.class)) {
                Intent serviceIntent = new Intent(this, SignalingForegroundService.class);
                serviceIntent.putExtra("USER_ID", currentUserId);

                ContextCompat.startForegroundService(this, serviceIntent);
                Log.d("TAG", "✅ Started SignalingForegroundService");
                Toast.makeText(getApplicationContext(),"Reconnected",Toast.LENGTH_LONG).show();

            } else {
                Log.d("TAG", "✅ SignalingForegroundService already running");
                Toast.makeText(getApplicationContext(),"Already Running...",Toast.LENGTH_LONG).show();

            }
            return true;
        } else if (id==R.id.action_logout) {
            logout();
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (signalingClient != null) {
            signalingClient.setListener(this);
        }
        // Re-check signaling state when app resumes
        observeSignalingState();
        connectWebSocket();
        registerNetworkCallback();

        if (!WebSocketClient.getInstance().isConnected()) {
            Log.d("TAG", "MainActivity: WebSocket disconnected, reconnecting...");
            WebSocketClient.getInstance().reconnect();
            updateConnectionUI(false); // Show "Offline" temporarily
//            Toast.makeText(getApplicationContext(),"● Offline",Toast.LENGTH_LONG).show();
//                updateConnectionUI(false)
        } else {
//            Toast.makeText(getApplicationContext(),"● Online",Toast.LENGTH_LONG).show();
        }

        // 3. Re-verify Signaling Client for WebRTC
        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
        if (signalingClient != null && !signalingClient.isConnected()) {
            // If using a custom resubscribe method we added earlier
            signalingClient.resubscribe();
        }

    }

    @Override
    protected void onPause() {
        super.onPause();
        // Optional: Remove pending callbacks when pausing
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clean up WebSocket connection
        WebSocketClient.getInstance().disconnect();
        Log.d("TAG", "MainActivity destroyed, WebSocket disconnected");
    }

    // Method to manually trigger connection status update (call this from other components)
    public void updateConnectionStatus(boolean connected) {
        updateConnectionUI(connected);
    }


    private void registerNetworkCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);

                NetworkRequest.Builder builder = new NetworkRequest.Builder();

                connectivityManager.registerNetworkCallback(builder.build(), new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(Network network) {
                        // Network is now available (e.g., switched from Offline -> WiFi, or Data -> WiFi)
                        Log.d("NetworkCheck", "Network Available - Triggering Reconnect");

                        // Trigger the reconnect on the WebSocketClient
                        WebSocketClient.getInstance().reconnect();
                        if (!WebSocketClient.getInstance().isConnected()) {
                            Log.d("TAG", "MainActivity: WebSocket disconnected, reconnecting...");
                            WebSocketClient.getInstance().reconnect();
                            updateConnectionUI(false); // Show "Offline" temporarily
//                            Toast.makeText(getApplicationContext(),"● Offline",Toast.LENGTH_LONG).show();
//                updateConnectionUI(false)
                        } else {
//                            Toast.makeText(getApplicationContext(),"● Online",Toast.LENGTH_LONG).show();
                        }

                        // 3. Re-verify Signaling Client for WebRTC
                        SignalingClient signalingClient = WebRTCManager.getInstance().getSignalingClient();
                        if (signalingClient != null && !signalingClient.isConnected()) {
                            // If using a custom resubscribe method we added earlier
                            signalingClient.resubscribe();
                        }
                    }

                    @Override
                    public void onLost(Network network) {
                        Log.d("NetworkCheck", "Network Lost");
                        // Optional: Update UI to show "Connecting..."
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void logout() {
        Log.d("TAG", "Logging out... Cleaning up resources.");

        // 1. Stop Services
        Intent signalingServiceIntent = new Intent(this, SignalingForegroundService.class);
        stopService(signalingServiceIntent);

        Intent incomingCallServiceIntent = new Intent(this, IncomingCallNotificationService.class);
        stopService(incomingCallServiceIntent);

        // 2. CRITICAL: Disconnect and Reset Singletons
        // If we don't do this, the static instances keep the OLD token/user data
        if (WebSocketClient.getInstance().isConnected()) {
            WebSocketClient.getInstance().disconnect();
        }
        // You need to force the WebSocketClient to forget the token
        WebSocketClient.getInstance().reset();

        // Reset WebRTC Manager to clear old SignalingClient references
        WebRTCManager.getInstance().reset();

        // 3. Clear Shared Preferences
        SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(this);
        prefsManager.clearAll();

        // 4. Navigate to Splash
        Intent intent = new Intent(this, SplashActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }


}
