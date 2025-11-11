package com.railbit.railbitchat.models;

import com.google.gson.annotations.SerializedName;

public class CallHistory {

    @SerializedName("id")
    private Long id;

    @SerializedName("callerId")
    private Long callerId;

    @SerializedName("callerName")
    private String callerName;

    @SerializedName("callerPhoto")
    private String callerPhoto;

    @SerializedName("receiverId")
    private Long receiverId;

    @SerializedName("receiverName")
    private String receiverName;

    @SerializedName("receiverPhoto")
    private String receiverPhoto;

    @SerializedName("callType")
    private String callType;

    @SerializedName("callStatus")
    private String callStatus;

    @SerializedName("callDuration")
    private Long callDuration;

    @SerializedName("startTime")
    private String startTime;

    @SerializedName("endTime")
    private String endTime;

    // Constructors, Getters and Setters
    public CallHistory() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCallerId() { return callerId; }
    public void setCallerId(Long callerId) { this.callerId = callerId; }

    public String getCallerName() { return callerName; }
    public void setCallerName(String callerName) { this.callerName = callerName; }

    public String getCallerPhoto() { return callerPhoto; }
    public void setCallerPhoto(String callerPhoto) { this.callerPhoto = callerPhoto; }

    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getReceiverPhoto() { return receiverPhoto; }
    public void setReceiverPhoto(String receiverPhoto) { this.receiverPhoto = receiverPhoto; }

    public String getCallType() { return callType; }
    public void setCallType(String callType) { this.callType = callType; }

    public String getCallStatus() { return callStatus; }
    public void setCallStatus(String callStatus) { this.callStatus = callStatus; }

    public Long getCallDuration() { return callDuration; }
    public void setCallDuration(Long callDuration) { this.callDuration = callDuration; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
}

