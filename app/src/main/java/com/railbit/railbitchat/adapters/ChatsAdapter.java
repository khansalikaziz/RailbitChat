package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.Chat;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.ChatDiffCallback;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.LongKeyEncryptionUtil;

import de.hdodenhof.circleimageview.CircleImageView;
import java.util.ArrayList;
import java.util.List;

public class ChatsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> implements Filterable {

    private Context context;
    private List<Object> chatList; // Now holds both Chat and User objects
    private List<Object> originalList; // For filtering
    private OnChatClickListener listener;
    private boolean isSearchMode = false;

    private static final int VIEW_TYPE_CHAT = 0;
    private static final int VIEW_TYPE_USER = 1;

    public interface OnChatClickListener {
        void onChatClick(Chat chat);
        void onUserClick(User user); // New method for search results
    }

    public ChatsAdapter(Context context, List<Chat> chatList, OnChatClickListener listener) {
        this.context = context;
        this.originalList = new ArrayList<>();
        this.chatList = new ArrayList<>();
        this.listener = listener;
        // Initialize with chats
        if (chatList != null) {
            this.originalList.addAll(chatList);
            this.chatList.addAll(chatList);
        }
    }

    public void setSearchMode(boolean searchMode) {
        this.isSearchMode = searchMode;
        if (!searchMode) {
            // When exiting search mode, restore original chat list
            chatList.clear();
            chatList.addAll(originalList);
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemViewType(int position) {
        Object item = chatList.get(position);
        return item instanceof Chat ? VIEW_TYPE_CHAT : VIEW_TYPE_USER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_chat, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = chatList.get(position);

        if (holder instanceof ChatViewHolder) {
            ChatViewHolder chatHolder = (ChatViewHolder) holder;

            if (item instanceof Chat) {
                bindChat(chatHolder, (Chat) item, false);
            } else if (item instanceof User) {
                bindUserForSearch(chatHolder, (User) item);
            }
        }
    }

    private void bindChat(ChatViewHolder holder, Chat chat, boolean isSearchResult) {
        // Bind chat data
        holder.tvName.setText(chat.getUserName());

        // For regular chats, show last message
        String lastMessage = chat.getLastMessage();
        if (lastMessage != null && !lastMessage.trim().isEmpty()) {
            if(chat.getType() == Message.MessageType.TEXT){
                holder.tvLastMessage.setText(LongKeyEncryptionUtil.decrypt(lastMessage,chat.getId()));
            }else{
                holder.tvLastMessage.setText(lastMessage);
            }

        } else {
            holder.tvLastMessage.setText("No messages yet");
            holder.tvLastMessage.setTextColor(context.getResources().getColor(R.color.text_secondary, context.getTheme()));
        }

        // Time
        holder.tvTime.setText(DateTimeUtils.formatTimestamp(chat.getLastMessageTime()));

        // Unread count
        if (chat.getUnreadCount() > 0) {
            holder.tvUnreadCount.setVisibility(View.VISIBLE);
            holder.tvUnreadCount.setText(String.valueOf(chat.getUnreadCount()));
        } else {
            holder.tvUnreadCount.setVisibility(View.GONE);
        }

        // Profile picture
        String profileUrl = chat.getUserProfilePicture();
        if (profileUrl != null && !profileUrl.trim().isEmpty()) {
            Glide.with(context)
                    .load(Constants.BASE_URL_ONE+profileUrl)
                    .placeholder(R.drawable.ic_default_profile)
                    .into(holder.ivProfile);
        } else {
            holder.ivProfile.setImageResource(R.drawable.ic_default_profile);
        }

        // Online indicator
        holder.viewOnlineIndicator.setVisibility(chat.isOnline() ? View.VISIBLE : View.GONE);

        // Click listener for chats
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onChatClick(chat);
            }
        });
    }

    private void bindUserForSearch(ChatViewHolder holder, User user) {
        // Special binding for search results (User objects displayed as potential chats)

        // Name
        holder.tvName.setText(user.getName());
        holder.tvName.setTypeface(null, Typeface.NORMAL);

        // Show phone number as last message for search results
        holder.tvLastMessage.setText(user.getPhoneNumber());
        holder.tvLastMessage.setTextColor(context.getResources().getColor(R.color.primary_green, context.getTheme()));

        // No time for search results
        holder.tvTime.setText("Start chat");
        holder.tvTime.setTextColor(context.getResources().getColor(R.color.primary_green, context.getTheme()));

        // Hide unread count for search results
        holder.tvUnreadCount.setVisibility(View.GONE);

        // Profile picture
        String profileUrl = user.getProfilePicture();
        if (profileUrl != null && !profileUrl.trim().isEmpty()) {
            Glide.with(context)
                    .load(profileUrl)
                    .placeholder(R.drawable.ic_default_profile)
                    .into(holder.ivProfile);
        } else {
            holder.ivProfile.setImageResource(R.drawable.ic_default_profile);
        }

        // Online indicator for users
        if (user.isOnline()) {
            holder.viewOnlineIndicator.setVisibility(View.VISIBLE);
        } else {
            holder.viewOnlineIndicator.setVisibility(View.GONE);
        }

        // Different background or styling for search results
        holder.itemView.setBackgroundColor(context.getResources().getColor(
                android.R.color.white, context.getTheme()));

        // Click listener for users (search results)
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onUserClick(user);
            }
        });
    }

    @Override
    public int getItemCount() {
        return chatList.size();
    }

    // Update chat list (for normal chats)
//    public void updateChatList(List<Chat> chats) {
//        originalList.clear();
//        if (chats != null) {
//            originalList.addAll(chats);
//        }
//
//        if (!isSearchMode) {
//            chatList.clear();
//            chatList.addAll(originalList);
//        }
//        notifyDataSetChanged();
//    }

    private List<Chat> extractChats(List<Object> list) {
        List<Chat> chats = new ArrayList<>();
        for (Object obj : list) {
            if (obj instanceof Chat) {
                chats.add((Chat) obj);
            }
        }
        return chats;
    }


    public void updateChatList(List<Chat> newChatList) {
        if (newChatList != null) {
            java.util.Collections.sort(newChatList, (chat1, chat2) -> {
                // Get times
                String time1 = chat1.getLastMessageTime();
                String time2 = chat2.getLastMessageTime();

                // Handle nulls (put chats with no time at the bottom)
                if (time1 == null && time2 == null) return 0;
                if (time1 == null) return 1;
                if (time2 == null) return -1;

                // Sort Descending (Newest time first)
                return time2.compareTo(time1);
            });
        }
        if (!isSearchMode) {

            // Extract only chats from mixed Object list
            List<Chat> oldChatList = extractChats(this.chatList);

            DiffUtil.DiffResult diffResult =
                    DiffUtil.calculateDiff(new ChatDiffCallback(oldChatList, newChatList));

            // Update internal lists
            this.chatList.clear();
            this.chatList.addAll(newChatList);

            this.originalList.clear();
            this.originalList.addAll(newChatList);

            diffResult.dispatchUpdatesTo(this);
        } else {
            // If search mode, don't run diff
            chatList.clear();
            chatList.addAll(newChatList);
            notifyDataSetChanged();
        }
    }





    // Update search results (for User objects)
    public void updateSearchResults(List<User> users) {
        isSearchMode = true;
        chatList.clear();
        if (users != null) {
            chatList.addAll(users);
        }
        notifyDataSetChanged();
    }

    // Update items (generic method for backward compatibility)
    public void updateItems(List<?> items) {
        chatList.clear();
        if (items != null) {
            for (Object item : items) {
                if (item instanceof Chat || item instanceof User) {
                    chatList.add(item);
                }
            }
        }
        notifyDataSetChanged();
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                List<Object> filteredList = new ArrayList<>();

                if (constraint == null || constraint.length() == 0) {
                    filteredList.addAll(originalList);
                } else {
                    String filterPattern = constraint.toString().toLowerCase().trim();

                    for (Object item : originalList) {
                        if (item instanceof Chat) {
                            Chat chat = (Chat) item;
                            if (chat.getUserName() != null &&
                                    chat.getUserName().toLowerCase().contains(filterPattern)) {
                                filteredList.add(item);
                            }
                        }
                    }
                }

                FilterResults results = new FilterResults();
                results.values = filteredList;
                return results;
            }

            @SuppressWarnings("unchecked")
            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                chatList.clear();
                if (results.values != null) {
                    chatList.addAll((List<Object>) results.values);
                }
                notifyDataSetChanged();
            }
        };
    }

    // ViewHolder class
    static class ChatViewHolder extends RecyclerView.ViewHolder {
        CircleImageView ivProfile;
        TextView tvName, tvLastMessage, tvTime, tvUnreadCount;

        View viewOnlineIndicator;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvUnreadCount = itemView.findViewById(R.id.tvUnreadCount);
            viewOnlineIndicator = itemView.findViewById(R.id.viewOnlineIndicator);
        }
    }

    // Legacy interface for backward compatibility
    public interface LegacyOnChatClickListener {
        void onChatClick(Chat chat);
    }
}
