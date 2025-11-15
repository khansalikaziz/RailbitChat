package com.railbit.railbitchat.utils;

import androidx.recyclerview.widget.DiffUtil;

import com.railbit.railbitchat.models.Message;

import java.util.List;

public class MessageDiffCallback extends DiffUtil.Callback {
    private final List<Message> oldList;
    private final List<Message> newList;

    public MessageDiffCallback(List<Message> oldList, List<Message> newList) {
        this.oldList = oldList;
        this.newList = newList;
    }

    @Override
    public int getOldListSize() { return oldList.size(); }

    @Override
    public int getNewListSize() { return newList.size(); }

    @Override
    public boolean areItemsTheSame(int oldItemPos, int newItemPos) {
        return oldList.get(oldItemPos).getId()
                .equals(newList.get(newItemPos).getId());
    }

    @Override
    public boolean areContentsTheSame(int oldItemPos, int newItemPos) {
        return oldList.get(oldItemPos).equals(newList.get(newItemPos));
    }
}

