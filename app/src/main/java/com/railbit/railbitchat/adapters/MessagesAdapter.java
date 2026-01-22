package com.railbit.railbitchat.adapters;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.api.ApiClient;
import com.railbit.railbitchat.models.Message;
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.LongKeyEncryptionUtil;
import com.railbit.railbitchat.utils.SharedPrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Response;

public class MessagesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private MessageActionListener listener;
    private static final int VIEW_SENT = 1;
    private static final int VIEW_RECEIVED = 2;

    private Context context;
    private List<Message> messages;
    private long currentUserId;
    private static final Map<Long, Integer> downloadPositionMap = new HashMap<>();


    public MessagesAdapter(Context context, List<Message> messages, MessageActionListener listener) {
        this.context = context;
        this.messages = messages;
        this.listener = listener;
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
//        Log.d("status1",msg.getStatus().name());

//        if (holder instanceof SentHolder)
//            bindSent((SentHolder) holder, msg);
//        else
//            bindReceived((ReceivedHolder) holder, msg);


        if (holder instanceof SentHolder) {
            SentHolder h = (SentHolder) holder;
            bindSent(h, msg);

            // Restore UI state during recycler reuse
//            if (downloadPositionMap.containsValue(position)) {
//                h.ivDownload.setVisibility(View.GONE);
//                h.downloadProgress.setVisibility(View.VISIBLE);
//            } else {
//                h.downloadProgress.setVisibility(View.GONE);
//                h.ivDownload.setVisibility(View.VISIBLE);
//            }

        } else if (holder instanceof ReceivedHolder) {
            bindReceived((ReceivedHolder) holder, msg);
        }

    }

    private void bindSent(SentHolder h, Message m) {


        switch (m.getMessageType()) {

            case TEXT:
                h.ivMedia.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.VISIBLE);
                h.tvMessage.setText(LongKeyEncryptionUtil.decrypt(m.getContent(),m.getGroupId()!=null?(m.getGroupId()+m.getSenderId()):m.getChatId()));
                h.ivStatus.setImageResource(m.getStatus() == Message.MessageStatus.READ ? R.drawable.ic_check : R.drawable.check_unread);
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
                h.ivStatus.setImageResource(m.getStatus() == Message.MessageStatus.READ ? R.drawable.ic_check : R.drawable.check_unread);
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
                h.ivStatus.setImageResource(m.getStatus() == Message.MessageStatus.READ ? R.drawable.ic_check : R.drawable.check_unread);

                break;

            case DOCUMENT:
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText(m.getFileName());
                h.ivStatus.setImageResource(m.getStatus() == Message.MessageStatus.READ ? R.drawable.ic_check : R.drawable.check_unread);

                break;

            case AUDIO:
            case VOICE:
                h.ivMedia.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.VISIBLE);
                h.tvFileName.setText("Voice Message");
                h.ivStatus.setImageResource(m.getStatus() == Message.MessageStatus.READ ? R.drawable.ic_check : R.drawable.check_unread);

                break;
        }

        h.tvTime.setText(DateTimeUtils.formatMessageTime(m.getTimestamp()));

        h.ivDownload.setOnClickListener(v -> {
            Toast.makeText(v.getContext(), "Download Started,Check Notification.",Toast.LENGTH_LONG).show();
            h.ivDownload.setVisibility(View.GONE);
            h.downloadProgress.setVisibility(View.VISIBLE);
            new Handler().postDelayed(() -> {
                h.ivDownload.setVisibility(View.VISIBLE);
                h.downloadProgress.setVisibility(View.GONE);
                },1000);


            long downloadId = startDownload(v,context, m.getMediaUrl(), m.getFileName());

            downloadPositionMap.put(downloadId, h.getAdapterPosition());
        });

        h.itemView.setOnLongClickListener(v -> {

            Message msg = messages.get(h.getAdapterPosition());

            // Allow delete only for sender
            if (!msg.getSenderId().equals(currentUserId)) {
                return false;
            }

            new androidx.appcompat.app.AlertDialog.Builder(context)
                    .setTitle("Delete Message")
                    .setMessage("Do you want to permanently delete this message?")
                    .setPositiveButton("Delete", (dialog, which) -> {
                        deleteMessageFromServer(msg, h.getAdapterPosition());
                    })
                    .setNegativeButton("Cancel", null)
                    .show();

            return true;
        });




    }



    private void bindReceived(ReceivedHolder h, Message m) {
        // In MessagesAdapter.java -> bindReceived()

// Logic to show sender name
        if (m.getGroupId()!=null && m.getSenderName() != null && !m.getSenderName().isEmpty()) {h.tvSenderName.setVisibility(View.VISIBLE);
            h.tvSenderName.setText(m.getSenderName());
        } else {
            h.tvSenderName.setVisibility(View.GONE);
        }


        switch (m.getMessageType()) {

            case TEXT:
                h.ivMedia.setVisibility(View.GONE);
                h.layoutDoc.setVisibility(View.GONE);
                h.tvMessage.setVisibility(View.VISIBLE);
                h.tvMessage.setText(LongKeyEncryptionUtil.decrypt(m.getContent(),m.getGroupId()!=null?(m.getGroupId()+m.getSenderId()):m.getChatId()));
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

        h.ivDownload.setOnClickListener(v -> {
            Toast.makeText(v.getContext(), "Download Started,Check Notification.",Toast.LENGTH_LONG).show();
            h.ivDownload.setVisibility(View.GONE);
            h.downloadProgress.setVisibility(View.VISIBLE);
            new Handler().postDelayed(() -> {
                h.ivDownload.setVisibility(View.VISIBLE);
                h.downloadProgress.setVisibility(View.GONE);
            },1000);


            long downloadId = startDownload(v,context, m.getMediaUrl(), m.getFileName());

            downloadPositionMap.put(downloadId, h.getAdapterPosition());
        });
    }

    // ----------- HOLDERS ------------

    static class SentHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvTime, tvFileName;
        ImageView ivMedia, ivPlay, ivStatus;
        View layoutDoc;

        ImageView ivDownload;
        ProgressBar downloadProgress;

        SentHolder(View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tvMessage);
            ivMedia = v.findViewById(R.id.ivMedia);
            ivPlay = v.findViewById(R.id.ivPlayButton);
            ivStatus = v.findViewById(R.id.ivStatus);
            tvTime = v.findViewById(R.id.tvTime);
            tvFileName = v.findViewById(R.id.tvFileName);
            layoutDoc = v.findViewById(R.id.layoutDocument);

            ivDownload = v.findViewById(R.id.ivDownload);
            downloadProgress = v.findViewById(R.id.downloadProgress);

        }
    }

    static class ReceivedHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvTime, tvFileName,tvSenderName;
        ImageView ivMedia, ivPlay;
        View layoutDoc;

        ImageView ivDownload;
        ProgressBar downloadProgress;

        ReceivedHolder(View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tvMessage);
            ivMedia = v.findViewById(R.id.ivMedia);
            ivPlay = v.findViewById(R.id.ivPlayButton);
            tvTime = v.findViewById(R.id.tvTime);
            tvSenderName = v.findViewById(R.id.tvSenderName);
            tvFileName = v.findViewById(R.id.tvFileName);
            layoutDoc = v.findViewById(R.id.layoutDocument);

            ivDownload = v.findViewById(R.id.ivDownload);
            downloadProgress = v.findViewById(R.id.downloadProgress);
        }
    }


    public interface DownloadCallback {
        void onProgress(int percent);
        void onComplete(boolean success);
    }

    public static long startDownload(View v,Context context, String fileUrl, String fileName) {

        DownloadManager.Request request =
                new DownloadManager.Request(Uri.parse(Constants.BASE_URL_ONE + fileUrl));

        request.setTitle(fileName);
        request.setDescription("Downloading...");
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);

        DownloadManager dm = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        long downloadId = dm.enqueue(request);

        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {

                long finishedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);

                if (downloadPositionMap.containsKey(finishedId)) {

                    int pos = downloadPositionMap.get(finishedId);
                    downloadPositionMap.remove(finishedId);

                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (context instanceof Activity) {
                            ((Activity) context).runOnUiThread(() -> {
                                ((Activity) context).runOnUiThread(() -> {
                                    // force adapter to rebind UI
                                    ((Activity) context)
                                            .runOnUiThread(() -> {
                                                Toast.makeText(v.getContext(), "Download complete", Toast.LENGTH_SHORT).show();
                                            });
                                });
                            });
                        }
                    });
                }

                try { ctx.unregisterReceiver(this); } catch (Exception ignored) {}
            }
        };

        ContextCompat.registerReceiver(
                context,
                receiver,
                new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_NOT_EXPORTED
        );

        return downloadId;
    }

    private android.app.ProgressDialog showProgress(Context context) {
        android.app.ProgressDialog dialog = new android.app.ProgressDialog(context);
        dialog.setMessage("Deleting message...");
        dialog.setCancelable(false);
        dialog.show();
        return dialog;
    }

    private void deleteMessageFromServer(Message message, int position) {

        Log.d("TAG",message.getId().toString());

        android.app.ProgressDialog progressDialog = showProgress(context);

        ApiClient.getApiService(context)
                .deleteMessage(message.getId())
                .enqueue(new retrofit2.Callback<Void>() {

                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        progressDialog.dismiss();

                        if (response.isSuccessful()) {

                            // 1️⃣ Remove locally
                            messages.remove(position);
                            notifyItemRemoved(position);
                            notifyItemRangeChanged(position, messages.size());

                            Toast.makeText(context, "Message deleted", Toast.LENGTH_SHORT).show();

                            // 2️⃣ Notify Activity
                            if (listener != null) {
                                listener.onMessageDeleted();
                            }

                        } else {
                            Toast.makeText(context, "Failed to delete message", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        progressDialog.dismiss();
                        Toast.makeText(context, "Network error", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    public interface MessageActionListener {
        void onMessageDeleted();
    }



}
