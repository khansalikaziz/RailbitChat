package com.railbit.railbitchat.response;

import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.models.User;

import java.time.LocalDateTime;
import java.util.List;


public class GroupDto {
    public Long id;
    public String name;
    public String description;
    public String groupIcon;
    public Long createdById;
    public String createdByName;
    public List<User> members;
    public List<User> admins;
    public String lastMessage;
    public String lastMessageTime;
    public String type;
    public Long senderId;
    public int unreadCount;
    public String createdAt;
}
