package com.railbit.railbitchat.models;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class User implements Serializable {

    @SerializedName("id")
    private Long id;

    @SerializedName("phoneNumber")
    private String phoneNumber;

    @SerializedName("name")
    private String name;

    @SerializedName("email")
    private String email;

    @SerializedName("profilePicture")
    private String profilePicture;

    @SerializedName("about")
    private String about;

    @SerializedName("isOnline")
    private boolean isOnline;

    @SerializedName("lastSeen")
    private String lastSeen;

    // Constructors
    public User() {}

    public User(Long id, String phoneNumber, String name, String email,
                String profilePicture, String about, boolean isOnline, String lastSeen) {
        this.id = id;
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.email = email;
        this.profilePicture = profilePicture;
        this.about = about;
        this.isOnline = isOnline;
        this.lastSeen = lastSeen;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getProfilePicture() { return profilePicture; }
    public void setProfilePicture(String profilePicture) { this.profilePicture = profilePicture; }

    public String getAbout() { return about; }
    public void setAbout(String about) { this.about = about; }

    public boolean isOnline() { return isOnline; }
    public void setOnline(boolean online) { isOnline = online; }

    public String getLastSeen() { return lastSeen; }
    public void setLastSeen(String lastSeen) { this.lastSeen = lastSeen; }
}
