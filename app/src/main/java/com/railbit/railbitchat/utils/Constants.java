package com.railbit.railbitchat.utils;

public class Constants {

    // Base URLs - Replace with your actual server URL
     public static final String BASE_URL = "http://192.168.1.211:8080/";
     public static final String BASE_URL_ONE = "http://192.168.1.211:8080";
     public static final String WS_URL = "ws://192.168.1.211:8080/ws/websocket";

//   public static final String BASE_URL = "http://213.199.57.172:8796/";
//   public static final String BASE_URL_ONE = "http://213.199.57.172:8796";
//   public static final String WS_URL = "ws://213.199.57.172:8796/ws/websocket";
//    public static final String WS_URL = "ws://192.168.1.132:8080/ws/websocket";


    // API Endpoints
    public static final String API_AUTH = "api/auth/";
    public static final String API_USERS = "api/users/";
    public static final String API_CHATS = "api/chats/";
    public static final String API_MESSAGES = "api/messages/";
    public static final String API_GROUPS = "api/groups/";
    public static final String API_CALLS = "api/calls/";

    // WebSocket Topics
    public static final String TOPIC_CHAT = "/topic/chat.";
    public static final String TOPIC_GROUP = "/topic/group.";
    public static final String TOPIC_STATUS = "/topic/status.";
    public static final String QUEUE_CALL = "/user/queue/call";
    public static final String QUEUE_CALL_END = "/user/queue/call.end";

    // Shared Preferences
    public static final String PREF_NAME = "WhatsAppPrefs";
    public static final String KEY_TOKEN = "auth_token";
    public static final String KEY_TOKEN_EXPIRY = "expiry_time";
    public static final String KEY_USER_ID = "user_id";
    public static final String KEY_USER_NAME = "user_name";
    public static final String KEY_USER_PHONE = "user_phone";
    public static final String KEY_USER_EMAIL = "user_email";
    public static final String KEY_USER_ABOUT = "user_about";
    public static final String KEY_USER_PROFILE = "user_profile";
    public static final String KEY_IS_LOGGED_IN = "is_logged_in";

    // Request Codes
    public static final int REQUEST_CAMERA = 100;
    public static final int REQUEST_GALLERY = 101;
    public static final int REQUEST_DOCUMENT = 102;
    public static final int REQUEST_AUDIO = 103;
    public static final int REQUEST_VIDEO = 104;
    public static final int REQUEST_CONTACTS = 105;
    public static final int REQUEST_CALL_PERMISSIONS = 106;

    // Message Types
    public static final String TYPE_TEXT = "TEXT";
    public static final String TYPE_IMAGE = "IMAGE";
    public static final String TYPE_VIDEO = "VIDEO";
    public static final String TYPE_AUDIO = "AUDIO";
    public static final String TYPE_DOCUMENT = "DOCUMENT";
    public static final String TYPE_VOICE = "VOICE";

    // Call Types
    public static final String CALL_AUDIO = "AUDIO";
    public static final String CALL_VIDEO = "VIDEO";
    public static final String CALL_GROUP_AUDIO = "GROUP_AUDIO";
    public static final String CALL_GROUP_VIDEO = "GROUP_VIDEO";

    // Notification
    public static final String CHANNEL_ID = "whatsapp_channel";
    public static final String CHANNEL_NAME = "WhatsApp Notifications";
    public static final int NOTIFICATION_ID = 1001;
}
