package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.util.List;

public class MessagesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_SENT = 1;
    private static final int VIEW_RECEIVED = 2;

    private Context context;
    private List<Message> messages;
    private long currentUserId;

    public MessagesAdapter(Context context, List<Message> messages) {
        this.context = context;
        this.messages = messages;

        this.currentUserId =
                SharedPrefsManager.getInstance(context).getUserId();

        setHasStableIds(true);        // ⭐ OPTIMIZATION
    }

    @Override
    public long getItemId(int position) {
        return messages.get(position).getId() != null
                ? messages.get(position).getId()
                : position;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).getSenderId().equals(currentUserId)
                ? VIEW_SENT
                : VIEW_RECEIVED;
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        if (viewType == VIEW_SENT) {
            return new SentHolder(
                    LayoutInflater.from(context).inflate(
                            R.layout.item_message_sent,
                            parent,
                            false
                    )
            );
        } else {
            return new ReceivedHolder(
                    LayoutInflater.from(context).inflate(
                            R.layout.item_message_received,
                            parent,
                            false
                    )
            );
        }
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position
    ) {
        Message msg = messages.get(position);

        if (holder instanceof SentHolder)
            bindSent((SentHolder) holder, msg);
        else
            bindReceived((ReceivedHolder) holder, msg);
    }

    private void bindSent(SentHolder h, Message m) {

        switch (m.getMessageType()) {

            case TEXT:
                h.ivMedia.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.VISIBLE);
                h.tvMessage.setText(m.getContent());
                break;

            case IMAGE:
//                h.tvMessage.setVisibility(View.GONE);
//                h.layoutDoc.setVisibility(View.GONE);
//                h.ivMedia.setVisibility(View.VISIBLE);
//
//                Glide.with(context)
//                        .load(Constants.BASE_URL_ONE + m.getMediaUrl())
//                        .diskCacheStrategy(DiskCacheStrategy.ALL)   // ⭐ OPTIMIZATION
//                        .into(h.ivMedia);

                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());

                break;

            case VIDEO:
//                h.tvMessage.setVisibility(View.GONE);
//                h.layoutDoc.setVisibility(View.GONE);
//                h.ivMedia.setVisibility(View.VISIBLE);
//                h.ivPlay.setVisibility(View.VISIBLE);
//
//                Glide.with(context)
//                        .load(Constants.BASE_URL_ONE + m.getMediaUrl())
//                        .diskCacheStrategy(DiskCacheStrategy.ALL)
//                        .into(h.ivMedia);

                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());
                break;

            case DOCUMENT:
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());
                break;

            case AUDIO:
            case VOICE:
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText("Voice Message");
                break;
        }

        h.tvTime.setText(DateTimeUtils.formatMessageTime(m.getTimestamp()));
    }

    private void bindReceived(ReceivedHolder h, Message m) {

        switch (m.getMessageType()) {

            case TEXT:
                h.ivMedia.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.VISIBLE);
                h.tvMessage.setText(m.getContent());
                break;

            case IMAGE:
//                h.tvMessage.setVisibility(View.GONE);
//                h.layoutDoc.setVisibility(View.GONE);
//                h.ivMedia.setVisibility(View.VISIBLE);
//
//                Glide.with(context)
//                        .load(Constants.BASE_URL_ONE + m.getMediaUrl())
//                        .diskCacheStrategy(DiskCacheStrategy.ALL)
//                        .into(h.ivMedia);
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());

                break;

            case VIDEO:
//                h.tvMessage.setVisibility(View.GONE);
//                h.layoutDoc.setVisibility(View.GONE);
//                h.ivMedia.setVisibility(View.VISIBLE);
//                h.ivPlay.setVisibility(View.VISIBLE);
//
//                Glide.with(context)
//                        .load(Constants.BASE_URL_ONE + m.getMediaUrl())
//                        .diskCacheStrategy(DiskCacheStrategy.ALL)
//                        .into(h.ivMedia);
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());
                break;

            case DOCUMENT:
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());
                break;

            case AUDIO:
            case VOICE:
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText("Voice Message");
                break;
        }

        h.tvTime.setText(DateTimeUtils.formatMessageTime(m.getTimestamp()));
    }

    // ----------- HOLDERS ------------

    static class SentHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvTime, tvFileName;
        ImageView ivMedia, ivPlay, ivStatus;
        View layoutDoc;

        SentHolder(View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tvMessage);
            ivMedia = v.findViewById(R.id.ivMedia);
            ivPlay = v.findViewById(R.id.ivPlayButton);
            ivStatus = v.findViewById(R.id.ivStatus);
            tvTime = v.findViewById(R.id.tvTime);
            tvFileName = v.findViewById(R.id.tvFileName);
            layoutDoc = v.findViewById(R.id.layoutDocument);
        }
    }

    static class ReceivedHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvTime, tvFileName;
        ImageView ivMedia, ivPlay;
        View layoutDoc;

        ReceivedHolder(View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tvMessage);
            ivMedia = v.findViewById(R.id.ivMedia);
            ivPlay = v.findViewById(R.id.ivPlayButton);
            tvTime = v.findViewById(R.id.tvTime);
            tvFileName = v.findViewById(R.id.tvFileName);
            layoutDoc = v.findViewById(R.id.layoutDocument);
        }
    }
}
