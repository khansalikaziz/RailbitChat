package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.response.GroupDto;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.GroupDiffCallback;
import com.railbit.railbitchat.utils.LongKeyEncryptionUtil;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import de.hdodenhof.circleimageview.CircleImageView;

public class GroupsAdapter extends RecyclerView.Adapter<GroupsAdapter.GroupViewHolder> {

    private Context context;
    private List<GroupDto> groupList;
    private OnGroupClickListener listener;

    public interface OnGroupClickListener {
        void onGroupClick(GroupDto group);
    }

    public GroupsAdapter(Context context, List<GroupDto> groupList, OnGroupClickListener listener) {
        this.context = context;
        this.groupList = new ArrayList<>();
        this.listener = listener;
        if (groupList != null) {
            this.groupList.addAll(groupList);
        }
    }

    @NonNull
    @Override
    public GroupViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_chat, parent, false);
        return new GroupViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull GroupViewHolder holder, int position) {
        GroupDto group = groupList.get(position);

        // Bind group data
        holder.tvName.setText(group.name);

        // Show description or last message
        String lastMessage = group.lastMessage;
        if (lastMessage != null && !lastMessage.trim().isEmpty()) {
            if(group.senderId!=null && group.type.equals("TEXT")){
                holder.tvLastMessage.setText(LongKeyEncryptionUtil.decrypt(lastMessage,group.id+group.senderId));
            }else{
                holder.tvLastMessage.setText(lastMessage);
            }

        } else if (group.description != null && !group.description.trim().isEmpty()) {
            holder.tvLastMessage.setText(group.description);
        } else {
            holder.tvLastMessage.setText("No messages yet");
            holder.tvLastMessage.setTextColor(context.getResources().getColor(R.color.text_secondary, context.getTheme()));
        }

        // Time
//        if (group.lastMessageTime != null) {
//            holder.tvTime.setText(DateTimeUtils.formatTimestamp(group.lastMessageTime.toString()));
//        } else {
//            holder.tvTime.setText(DateTimeUtils.formatTimestamp(group.createdAt.toString()));
//        }

        // In onBindViewHolder method:
        if (group.lastMessageTime != null && !group.lastMessageTime.trim().isEmpty()) {
            holder.tvTime.setText(DateTimeUtils.formatTimestamp(group.lastMessageTime));
        } else if (group.createdAt != null && !group.createdAt.trim().isEmpty()) {
            holder.tvTime.setText(DateTimeUtils.formatTimestamp(group.createdAt));
        } else {
            holder.tvTime.setText("Recently");
        }


        // Unread count
        if (group.unreadCount > 0) {
            holder.tvUnreadCount.setVisibility(View.VISIBLE);
            holder.tvUnreadCount.setText(String.valueOf(group.unreadCount));
        } else {
            holder.tvUnreadCount.setVisibility(View.GONE);
        }

        // Group icon
        String groupIcon = group.groupIcon;
        if (groupIcon != null && !groupIcon.trim().isEmpty()) {
            Glide.with(context)
                    .load(Constants.BASE_URL_ONE + groupIcon)
                    .placeholder(R.drawable.ic_whatsapp_logo)
                    .into(holder.ivProfile);
        } else {
            holder.ivProfile.setImageResource(R.drawable.ic_whatsapp_logo);
        }

        // Hide online indicator for groups
        holder.viewOnlineIndicator.setVisibility(View.GONE);

        // Click listener
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onGroupClick(group);
            }
        });
    }

    @Override
    public int getItemCount() {
        return groupList.size();
    }

    public void updateGroupList(List<GroupDto> newGroupList) {
        if (newGroupList != null) {
            Collections.sort(newGroupList, (group1, group2) -> {
                String time1 = group1.lastMessageTime;
                String time2 = group2.lastMessageTime;

                if (time1 == null && time2 == null) return 0;
                if (time1 == null) return 1;
                if (time2 == null) return -1;

                // String comparison works perfectly for ISO timestamps (YYYY-MM-DDTHH:MM:SS)
                // "2025-11-29T11:30:00" > "2025-11-29T10:15:00" ✓
                return time2.compareTo(time1); // descending order (newest first)
            });
        }

        List<GroupDto> oldList = new ArrayList<>(this.groupList);
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new GroupDiffCallback(oldList, newGroupList));

        this.groupList.clear();
        if (newGroupList != null) {
            this.groupList.addAll(newGroupList);
        }
        diffResult.dispatchUpdatesTo(this);
    }



    static class GroupViewHolder extends RecyclerView.ViewHolder {
        CircleImageView ivProfile;
        TextView tvName, tvLastMessage, tvTime, tvUnreadCount;
        View viewOnlineIndicator;

        public GroupViewHolder(@NonNull View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvUnreadCount = itemView.findViewById(R.id.tvUnreadCount);
            viewOnlineIndicator = itemView.findViewById(R.id.viewOnlineIndicator);
        }
    }
}

