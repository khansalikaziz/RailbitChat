package com.railbit.railbitchat.api;

import android.util.Log;
import android.widget.Toast;

import com.google.gson.Gson;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.utils.Constants;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.CompositeDisposable;
import io.reactivex.schedulers.Schedulers;
import ua.naiksoftware.stomp.Stomp;
import ua.naiksoftware.stomp.StompClient;
import ua.naiksoftware.stomp.dto.StompHeader;
import java.util.ArrayList;
import java.util.List;



public class WebSocketClient {

    private static final String TAG = "WebSocketClient";
    private static WebSocketClient instance;
    private StompClient stompClient;
    private CompositeDisposable compositeDisposable;
    private Gson gson;
    private boolean isConnected = false;

    private String savedToken;

    private WebSocketClient() {
        compositeDisposable = new CompositeDisposable();
        gson = new Gson();
    }

    public static synchronized WebSocketClient getInstance() {
        if (instance == null) {
            instance = new WebSocketClient();
        }
        return instance;
    }

    public void connect(String token) {
        this.savedToken = token;
        if (stompClient != null && isConnected) {
            return;
        }

        List<StompHeader> headers = new ArrayList<>();
        headers.add(new StompHeader("Authorization", "Bearer " + token));

        stompClient = Stomp.over(Stomp.ConnectionProvider.OKHTTP, Constants.WS_URL);
        stompClient.withClientHeartbeat(10000).withServerHeartbeat(10000);

        compositeDisposable.add(stompClient.lifecycle()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(lifecycleEvent -> {
                    switch (lifecycleEvent.getType()) {
                        case OPENED:
                            Log.d(TAG, "WebSocket Connected");
                            isConnected = true;
                            break;
                        case ERROR:
                            Log.e(TAG, "WebSocket Error", lifecycleEvent.getException());
                            isConnected = false;
                            break;
                        case CLOSED:
                            Log.d(TAG, "WebSocket Closed");
                            isConnected = false;
                            break;
                        case FAILED_SERVER_HEARTBEAT:
                            Log.w(TAG, "Failed server heartbeat");
                            break;
                    }
                }));

        stompClient.connect(headers);
    }

    public void subscribeToChat(Long chatId, MessageListener listener) {
        if (stompClient != null && isConnected) {
            compositeDisposable.add(stompClient.topic(Constants.TOPIC_CHAT + chatId)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(stompMessage -> {
                        Message message = gson.fromJson(stompMessage.getPayload(), Message.class);
                        listener.onMessageReceived(message);
                    }, throwable -> {
                        Log.e(TAG, "Error subscribing to chat", throwable);
                    }));
        }
    }

    public void subscribeToGroup(Long groupId, MessageListener listener) {
        if (stompClient != null && isConnected) {
            compositeDisposable.add(stompClient.topic(Constants.TOPIC_GROUP + groupId)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(stompMessage -> {
                        Message message = gson.fromJson(stompMessage.getPayload(), Message.class);
                        listener.onMessageReceived(message);
                    }, throwable -> {
                        Log.e(TAG, "Error subscribing to group", throwable);
                    }));
        }
    }

    public void subscribeToCallQueue(Long userId, CallListener listener) {
        if (stompClient != null && isConnected) {
            compositeDisposable.add(stompClient.topic("/user/" + userId + "/queue/call")
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(stompMessage -> {
                        listener.onCallSignalReceived(stompMessage.getPayload());
                    }, throwable -> {
                        Log.e(TAG, "Error subscribing to call queue", throwable);
                    }));
        }
    }

    public void sendMessage(Message message) {
        if (stompClient != null && isConnected) {
            String messageJson = gson.toJson(message);
            compositeDisposable.add(stompClient.send("/app/chat.sendMessage", messageJson)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(() -> {
                        Log.d(TAG, "Message sent successfully");
                    }, throwable -> {
                        Log.e(TAG, "Error sending message", throwable);
                    }));
        }else{
            Log.e(TAG,"Not Connected");
        }
    }

    public void sendCallSignal(String signalJson) {
        if (stompClient != null && isConnected) {
            compositeDisposable.add(stompClient.send("/app/call.signal", signalJson)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(() -> {
                        Log.d(TAG, "Call signal sent");
                    }, throwable -> {
                        Log.e(TAG, "Error sending call signal", throwable);
                    }));
        }
    }

    public void disconnect() {
        if (stompClient != null) {
            stompClient.disconnect();
            stompClient = null;
        }
        if (compositeDisposable != null) {
            compositeDisposable.dispose();
            compositeDisposable = new CompositeDisposable();
        }
        isConnected = false;
    }

    public boolean isConnected() {
        return isConnected;
    }

    // Listeners
    public interface MessageListener {
        void onMessageReceived(Message message);
    }

    public interface CallListener {
        void onCallSignalReceived(String signal);
    }
    public void reconnect() {
        Log.d(TAG, "Attempting to reconnect...");
        // First, disconnect cleanly to ensure no "zombie" sockets remain
        disconnect();

        // Then connect again using the saved token
        if (savedToken != null) {
            connect(savedToken);
        } else {
            Log.e(TAG, "Cannot reconnect: Token is null");
        }
    }

    public void reset() {disconnect(); // Ensure socket is closed
        this.savedToken = null; // Forget the token
        // If you store the instance as a static variable, you might want to null it too,
        // OR just reset the internal state.
        // instance = null; // Optional: triggers full re-initialization next time
    }

}
