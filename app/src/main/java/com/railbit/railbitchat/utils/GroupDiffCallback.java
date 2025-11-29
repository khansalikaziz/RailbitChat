package com.railbit.railbitchat.utils;

import androidx.recyclerview.widget.DiffUtil;

import com.railbit.railbitchat.response.GroupDto;

import java.util.List;

public class GroupDiffCallback extends DiffUtil.Callback {
    private List<GroupDto> oldList;
    private List<GroupDto> newList;

    public GroupDiffCallback(List<GroupDto> oldList, List<GroupDto> newList) {
        this.oldList = oldList;
        this.newList = newList;
    }

    @Override
    public int getOldListSize() {
        return oldList.size();
    }

    @Override
    public int getNewListSize() {
        return newList.size();
    }

    @Override
    public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
        return oldList.get(oldItemPosition).id.equals(newList.get(newItemPosition).id);
    }

    @Override
    public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
        return oldList.get(oldItemPosition).equals(newList.get(newItemPosition));
    }
}

