package com.railbit.railbitchat.models;


import com.google.gson.annotations.SerializedName;

public class RegisterRequest {

    @SerializedName("phoneNumber")
    private String phoneNumber;

    @SerializedName("name")
    private String name;

    @SerializedName("email")
    private String email;

    @SerializedName("profilePicture")
    private String profilePicture;

    public RegisterRequest(String phoneNumber, String name, String email, String profilePicture) {
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.email = email;
        this.profilePicture = profilePicture;
    }

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getProfilePicture() { return profilePicture; }
    public void setProfilePicture(String profilePicture) { this.profilePicture = profilePicture; }
}

