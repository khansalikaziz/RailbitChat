package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.CallHistory;
import com.railbit.railbitchat.utils.Constants;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class CallHistoryAdapter extends RecyclerView.Adapter<CallHistoryAdapter.ViewHolder> {

    private Context context;
    private List<CallHistory> callHistoryList;
    private OnCallClickListener listener;
    private Long currentUserId;

    public interface OnCallClickListener {
        void onVideoCallClick(CallHistory callHistory);
        void onAudioCallClick(CallHistory callHistory);
    }

    public CallHistoryAdapter(Context context, List<CallHistory> callHistoryList, OnCallClickListener listener) {
        this.context = context;
        this.callHistoryList = callHistoryList;
        this.listener = listener;

        SharedPreferences prefs = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
        this.currentUserId = prefs.getLong("USER_ID", -1);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_call_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CallHistory callHistory = callHistoryList.get(position);

        // Determine if call was incoming or outgoing
        boolean isIncoming = callHistory.getReceiverId().equals(currentUserId);

        // Set user info
        String displayName = isIncoming ? callHistory.getCallerName() : callHistory.getReceiverName();
        String displayPhoto = isIncoming ? callHistory.getCallerPhoto() : callHistory.getReceiverPhoto();

        holder.tvUsername.setText(displayName);

        if (displayPhoto != null && !displayPhoto.isEmpty()) {
            Glide.with(context)
                    .load(Constants.BASE_URL_ONE+displayPhoto)
                    .placeholder(R.drawable.ic_default_profile)
                    .circleCrop()
                    .into(holder.ivAvatar);
        } else {
            holder.ivAvatar.setImageResource(R.drawable.ic_default_profile);
        }

        // Set call type and status
        String callType = "VIDEO".equals(callHistory.getCallType()) ? "Video" : "Audio";
        String callStatus = getCallStatusText(callHistory.getCallStatus(), isIncoming);

        holder.tvCallInfo.setText(callType + " • " + callStatus);

        // Set call icon based on type and status
        int iconRes = getCallIcon(callHistory.getCallType(), callHistory.getCallStatus(), isIncoming);
        holder.ivCallIcon.setImageResource(iconRes);

        // Set duration if call was answered
        if ("ANSWERED".equals(callHistory.getCallStatus()) && callHistory.getCallDuration() != null) {
            holder.tvDuration.setText(formatDuration(callHistory.getCallDuration()));
            holder.tvDuration.setVisibility(View.VISIBLE);
        } else {
            holder.tvDuration.setVisibility(View.GONE);
        }

        // Set timestamp
        holder.tvTimestamp.setText(formatTimestamp(callHistory.getStartTime()));

        // Set click listeners
        holder.btnVideoCall.setOnClickListener(v -> listener.onVideoCallClick(callHistory));
        holder.btnAudioCall.setOnClickListener(v -> listener.onAudioCallClick(callHistory));
    }

    @Override
    public int getItemCount() {
        return callHistoryList.size();
    }

    private String getCallStatusText(String status, boolean isIncoming) {
        switch (status) {
            case "ANSWERED":
                return isIncoming ? "Incoming" : "Outgoing";
            case "MISSED":
                return "Missed";
            case "REJECTED":
                return "Declined";
            case "CANCELLED":
                return "Cancelled";
            default:
                return status;
        }
    }

    private int getCallIcon(String callType, String status, boolean isIncoming) {
        if ("MISSED".equals(status)) {
            return R.drawable.ic_call_missed;
        } else if (isIncoming) {
            return R.drawable.ic_call_incoming;
        } else {
            return R.drawable.ic_call_outgoing;
        }
    }

    private String formatDuration(Long seconds) {
        long hours = TimeUnit.SECONDS.toHours(seconds);
        long minutes = TimeUnit.SECONDS.toMinutes(seconds) % 60;
        long secs = seconds % 60;

        if (hours > 0) {
            return String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, secs);
        } else {
            return String.format(Locale.getDefault(), "%d:%02d", minutes, secs);
        }
    }

    private String formatTimestamp(String timestamp) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                LocalDateTime dateTime = LocalDateTime.parse(timestamp);
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM dd, hh:mm a");
                return dateTime.format(formatter);
            } else {
                // Fallback for older Android versions
                return timestamp;
            }
        } catch (Exception e) {
            return timestamp;
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar, ivCallIcon;
        TextView tvUsername, tvCallInfo, tvDuration, tvTimestamp;
        ImageView btnVideoCall, btnAudioCall;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            ivCallIcon = itemView.findViewById(R.id.ivCallIcon);
            tvUsername = itemView.findViewById(R.id.tvUsername);
            tvCallInfo = itemView.findViewById(R.id.tvCallInfo);
            tvDuration = itemView.findViewById(R.id.tvDuration);
            tvTimestamp = itemView.findViewById(R.id.tvTimestamp);
            btnVideoCall = itemView.findViewById(R.id.btnVideoCall);
            btnAudioCall = itemView.findViewById(R.id.btnAudioCall);
        }
    }
}
