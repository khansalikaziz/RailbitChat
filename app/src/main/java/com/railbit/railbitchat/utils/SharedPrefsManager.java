package com.railbit.railbitchat.utils;


import android.content.Context;
import android.content.SharedPreferences;

import com.railbit.railbitchat.models.User;

public class SharedPrefsManager {

    private static SharedPrefsManager instance;
    private SharedPreferences sharedPreferences;
    private SharedPreferences.Editor editor;


    private SharedPrefsManager(Context context) {
        sharedPreferences = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
        editor = sharedPreferences.edit();
    }

    public static synchronized SharedPrefsManager getInstance(Context context) {
        if (instance == null) {
            instance = new SharedPrefsManager(context.getApplicationContext());
        }
        return instance;
    }

    // Token Management
    public void saveToken(String token, long expiryTimeMillis) {
        editor.putString(Constants.KEY_TOKEN, token);
        editor.putLong(Constants.KEY_TOKEN_EXPIRY, expiryTimeMillis); // Save expiry time as millis timestamp
        editor.apply();
    }


    public String getToken() {
        return sharedPreferences.getString(Constants.KEY_TOKEN, null);
    }

    public long getTokenExpiry() {
        return sharedPreferences.getLong(Constants.KEY_TOKEN_EXPIRY, 0L);
    }
    // User Data Management
    public void saveUserData(Long userId, String name, String phone, String email, String profile) {
        editor.putLong(Constants.KEY_USER_ID, userId);
        editor.putString(Constants.KEY_USER_NAME, name);
        editor.putString(Constants.KEY_USER_PHONE, phone);
        editor.putString(Constants.KEY_USER_EMAIL, email);
        editor.putString(Constants.KEY_USER_PROFILE, profile);
        editor.putBoolean(Constants.KEY_IS_LOGGED_IN, true);
        editor.apply();
    }

    public void saveUserDataUpdate(Long userId, String name, String phone, String email,String about, String profile) {
        editor.putLong(Constants.KEY_USER_ID, userId);
        editor.putString(Constants.KEY_USER_NAME, name);
        editor.putString(Constants.KEY_USER_PHONE, phone);
        editor.putString(Constants.KEY_USER_EMAIL, email);
        editor.putString(Constants.KEY_USER_ABOUT,about);
        editor.putString(Constants.KEY_USER_PROFILE, profile);
        editor.putBoolean(Constants.KEY_IS_LOGGED_IN, true);
        editor.apply();
    }

    public Long getUserId() {
        return sharedPreferences.getLong(Constants.KEY_USER_ID, -1);
    }

    public String getUserName() {
        return sharedPreferences.getString(Constants.KEY_USER_NAME, "");
    }

    public String getUserAbout() {
        return sharedPreferences.getString(Constants.KEY_USER_ABOUT, "");
    }

    public String getUserPhone() {
        return sharedPreferences.getString(Constants.KEY_USER_PHONE, "");
    }

    public String getUserEmail() {
        return sharedPreferences.getString(Constants.KEY_USER_EMAIL, "");
    }

    public String getUserProfile() {
        return sharedPreferences.getString(Constants.KEY_USER_PROFILE, "");
    }

    public boolean isLoggedIn() {
        return sharedPreferences.getBoolean(Constants.KEY_IS_LOGGED_IN, false);
    }

    // Clear all data
    public void clearData() {
        editor.clear();
        editor.apply();
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return sharedPreferences.getBoolean(key, defaultValue);
    }

    public void putBoolean(String key, boolean value) {
        editor.putBoolean(key, value);
        editor.apply();
    }

    public void clearAll() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.clear();
        editor.apply();
    }

    public User getUser() {
        Long userId = getUserId();
        if (userId == -1) {
            // No user stored
            return null;
        }
        User user = new User();
        user.setId(userId);
        user.setName(getUserName());
        user.setPhoneNumber(getUserPhone());
        user.setEmail(getUserEmail());
        user.setProfilePicture(getUserProfile());
        user.setAbout(getUserAbout());
        return user;
    }

}
