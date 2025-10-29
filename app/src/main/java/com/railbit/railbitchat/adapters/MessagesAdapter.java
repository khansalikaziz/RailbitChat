package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import java.util.List;

public class MessagesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_SENT = 1;
    private static final int VIEW_TYPE_RECEIVED = 2;

    private Context context;
    private List<Message> messageList;
    private Long currentUserId;

    public MessagesAdapter(Context context, List<Message> messageList) {
        this.context = context;
        this.messageList = messageList;
        this.currentUserId = SharedPrefsManager.getInstance(context).getUserId();
    }

    @Override
    public int getItemViewType(int position) {
        Message message = messageList.get(position);
        if (message.getSenderId().equals(currentUserId)) {
            return VIEW_TYPE_SENT;
        } else {
            return VIEW_TYPE_RECEIVED;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == VIEW_TYPE_SENT) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_message_sent, parent, false);
            return new SentMessageViewHolder(view);
        } else {
            View view = LayoutInflater.from(context).inflate(R.layout.item_message_received, parent, false);
            return new ReceivedMessageViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message message = messageList.get(position);

        if (holder instanceof SentMessageViewHolder) {
            bindSentMessage((SentMessageViewHolder) holder, message);
        } else if (holder instanceof ReceivedMessageViewHolder) {
            bindReceivedMessage((ReceivedMessageViewHolder) holder, message);
        }
    }

    private void bindSentMessage(SentMessageViewHolder holder, Message message) {
        switch (message.getMessageType()) {
            case TEXT:
                holder.tvMessage.setVisibility(View.VISIBLE);
                holder.ivMedia.setVisibility(View.GONE);
                holder.layoutDocument.setVisibility(View.GONE);
                holder.tvMessage.setText(message.getContent());
                break;

            case IMAGE:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.VISIBLE);
                holder.layoutDocument.setVisibility(View.GONE);

                Glide.with(context).load(Constants.BASE_URL_ONE +message.getMediaUrl()).into(holder.ivMedia);
                break;

            case VIDEO:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.VISIBLE);
                holder.layoutDocument.setVisibility(View.GONE);
                if (message.getMediaUrl() != null) {
                    Glide.with(context).load(Constants.BASE_URL_ONE+message.getMediaUrl()).into(holder.ivMedia);
                }

                holder.ivPlayButton.setVisibility(View.VISIBLE);
                break;

            case DOCUMENT:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.GONE);
                holder.layoutDocument.setVisibility(View.VISIBLE);
                holder.tvFileName.setText(message.getFileName());
                break;

            case AUDIO:
            case VOICE:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.GONE);
                holder.layoutDocument.setVisibility(View.VISIBLE);
                holder.tvFileName.setText("Voice Message");
                break;
        }

        holder.tvTime.setText(DateTimeUtils.formatMessageTime(message.getTimestamp()));

        // Message status
        switch (message.getStatus()) {
            case SENT:
                holder.ivStatus.setImageResource(R.drawable.ic_check);
                break;
            case DELIVERED:
                holder.ivStatus.setImageResource(R.drawable.ic_double_check);
                break;
            case READ:
                holder.ivStatus.setImageResource(R.drawable.ic_double_check_blue);
                break;
        }
    }

    private void bindReceivedMessage(ReceivedMessageViewHolder holder, Message message) {
        switch (message.getMessageType()) {
            case TEXT:
                holder.tvMessage.setVisibility(View.VISIBLE);
                holder.ivMedia.setVisibility(View.GONE);
                holder.layoutDocument.setVisibility(View.GONE);
                holder.tvMessage.setText(message.getContent());
                break;

            case IMAGE:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.VISIBLE);
                holder.layoutDocument.setVisibility(View.GONE);
//                Glide.with(context).load(message.getMediaUrl()).into(holder.ivMedia);
                Glide.with(context).load(Constants.BASE_URL_ONE +message.getMediaUrl()).into(holder.ivMedia);

                break;

            case VIDEO:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.VISIBLE);
                holder.layoutDocument.setVisibility(View.GONE);
                if (message.getMediaUrl() != null) {
                    Glide.with(context).load(Constants.BASE_URL_ONE+message.getMediaUrl()).into(holder.ivMedia);
                }
                holder.ivPlayButton.setVisibility(View.VISIBLE);
                break;

            case DOCUMENT:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.GONE);
                holder.layoutDocument.setVisibility(View.VISIBLE);
                holder.tvFileName.setText(message.getFileName());
                break;

            case AUDIO:
            case VOICE:
                holder.tvMessage.setVisibility(View.GONE);
                holder.ivMedia.setVisibility(View.GONE);
                holder.layoutDocument.setVisibility(View.VISIBLE);
                holder.tvFileName.setText("Voice Message");
                break;
        }

        holder.tvTime.setText(DateTimeUtils.formatMessageTime(message.getTimestamp()));
    }

    @Override
    public int getItemCount() {
        return messageList.size();
    }

    static class SentMessageViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvTime, tvFileName;
        ImageView ivMedia, ivStatus, ivPlayButton;
        View layoutDocument;

        public SentMessageViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            ivMedia = itemView.findViewById(R.id.ivMedia);
            ivStatus = itemView.findViewById(R.id.ivStatus);
            ivPlayButton = itemView.findViewById(R.id.ivPlayButton);
            layoutDocument = itemView.findViewById(R.id.layoutDocument);
            tvFileName = itemView.findViewById(R.id.tvFileName);
        }
    }

    static class ReceivedMessageViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvTime, tvFileName;
        ImageView ivMedia, ivPlayButton;
        View layoutDocument;

        public ReceivedMessageViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            ivMedia = itemView.findViewById(R.id.ivMedia);
            ivPlayButton = itemView.findViewById(R.id.ivPlayButton);
            layoutDocument = itemView.findViewById(R.id.layoutDocument);
            tvFileName = itemView.findViewById(R.id.tvFileName);
        }
    }
}
