package com.railbit.railbitchat.models;

import com.google.gson.annotations.SerializedName;

public class SignalingMessage {

    @SerializedName("type")
    private String type;

    @SerializedName("senderId")
    private Long senderId;

    @SerializedName("receiverId")
    private Long receiverId;

    @SerializedName("callType")
    private String callType;

    @SerializedName("data")
    private Object data;

    @SerializedName("senderName")
    private String senderName;

    @SerializedName("senderPhoto")
    private String senderPhoto;

    // Constructors
    public SignalingMessage() {}

    public SignalingMessage(String type, Long senderId, Long receiverId, String callType, Object data) {
        this.type = type;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.callType = callType;
        this.data = data;
    }

    // Getters and Setters
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }

    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }

    public String getCallType() { return callType; }
    public void setCallType(String callType) { this.callType = callType; }

    public Object getData() { return data; }
    public void setData(Object data) { this.data = data; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getSenderPhoto() { return senderPhoto; }
    public void setSenderPhoto(String senderPhoto) { this.senderPhoto = senderPhoto; }
}


