package com.railbit.railbitchat.utils;

import androidx.recyclerview.widget.DiffUtil;
import com.railbit.railbitchat.models.Chat;
import java.util.List;

public class ChatDiffCallback extends DiffUtil.Callback {

    private final List<Chat> oldList;
    private final List<Chat> newList;

    public ChatDiffCallback(List<Chat> oldList, List<Chat> newList) {
        this.oldList = oldList;
        this.newList = newList;
    }

    @Override
    public int getOldListSize() {
        return oldList != null ? oldList.size() : 0;
    }

    @Override
    public int getNewListSize() {
        return newList != null ? newList.size() : 0;
    }

    @Override
    public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
        // Compare unique chat ID
        return oldList.get(oldItemPosition).getId()
                .equals(newList.get(newItemPosition).getId());
    }

    @Override
    public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
        Chat oldChat = oldList.get(oldItemPosition);
        Chat newChat = newList.get(newItemPosition);

        // Compare all fields that matter for rendering
        return equals(oldChat.getUserName(), newChat.getUserName()) &&
                equals(oldChat.getUserProfilePicture(), newChat.getUserProfilePicture()) &&
                equals(oldChat.getLastMessage(), newChat.getLastMessage()) &&
                equals(oldChat.getLastMessageTime(), newChat.getLastMessageTime()) &&
                oldChat.getUnreadCount() == newChat.getUnreadCount() &&
                oldChat.isOnline() == newChat.isOnline() &&
                equals(oldChat.getLastSeen(), newChat.getLastSeen());
    }

    private boolean equals(Object a, Object b) {
        return (a == null && b == null) ||
                (a != null && a.equals(b));
    }
}

