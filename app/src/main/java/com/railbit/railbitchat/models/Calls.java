package com.railbit.railbitchat.models;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class Calls implements Serializable {

    @SerializedName("id")
    private Long id;

    @SerializedName("callerId")
    private Long callerId;

    @SerializedName("callerName")
    private String callerName;

    @SerializedName("callerProfilePicture")
    private String callerProfilePicture;

    @SerializedName("receiverId")
    private Long receiverId;

    @SerializedName("receiverName")
    private String receiverName;

    @SerializedName("receiverProfilePicture")
    private String receiverProfilePicture;

    @SerializedName("groupId")
    private Long groupId;

    @SerializedName("groupName")
    private String groupName;

    @SerializedName("callType")
    private CallType callType;

    @SerializedName("callStatus")
    private CallStatus callStatus;

    @SerializedName("startTime")
    private String startTime;

    @SerializedName("endTime")
    private String endTime;

    @SerializedName("duration")
    private Long duration;

    // Enums
    public enum CallType {
        AUDIO, VIDEO, GROUP_AUDIO, GROUP_VIDEO
    }

    public enum CallStatus {
        INITIATED, RINGING, ONGOING, COMPLETED, MISSED, DECLINED, FAILED
    }

    // Constructors
    public Calls() {}

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCallerId() { return callerId; }
    public void setCallerId(Long callerId) { this.callerId = callerId; }

    public String getCallerName() { return callerName; }
    public void setCallerName(String callerName) { this.callerName = callerName; }

    public String getCallerProfilePicture() { return callerProfilePicture; }
    public void setCallerProfilePicture(String callerProfilePicture) {
        this.callerProfilePicture = callerProfilePicture;
    }

    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getReceiverProfilePicture() { return receiverProfilePicture; }
    public void setReceiverProfilePicture(String receiverProfilePicture) {
        this.receiverProfilePicture = receiverProfilePicture;
    }

    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }

    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public CallType getCallType() { return callType; }
    public void setCallType(CallType callType) { this.callType = callType; }

    public CallStatus getCallStatus() { return callStatus; }
    public void setCallStatus(CallStatus callStatus) { this.callStatus = callStatus; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public Long getDuration() { return duration; }
    public void setDuration(Long duration) { this.duration = duration; }
}
