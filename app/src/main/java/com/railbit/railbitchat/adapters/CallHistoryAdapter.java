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
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.Calls;
import com.railbit.railbitchat.utils.DateTimeUtils;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import de.hdodenhof.circleimageview.CircleImageView;
import java.util.List;

public class CallHistoryAdapter extends RecyclerView.Adapter<CallHistoryAdapter.CallViewHolder> {

    private Context context;
    private List<Calls> callList;
    private Long currentUserId;

    public CallHistoryAdapter(Context context, List<Calls> callList) {
        this.context = context;
        this.callList = callList;
        this.currentUserId = SharedPrefsManager.getInstance(context).getUserId();
    }

    @NonNull
    @Override
    public CallViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_call, parent, false);
        return new CallViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CallViewHolder holder, int position) {
        Calls call = callList.get(position);

        boolean isOutgoing = call.getCallerId().equals(currentUserId);

        // Set name and profile picture
        if (isOutgoing) {
            holder.tvName.setText(call.getReceiverName());
            if (call.getReceiverProfilePicture() != null) {
                Glide.with(context)
                        .load(call.getReceiverProfilePicture())
                        .placeholder(R.drawable.ic_default_profile)
                        .into(holder.ivProfile);
            }
        } else {
            holder.tvName.setText(call.getCallerName());
            if (call.getCallerProfilePicture() != null) {
                Glide.with(context)
                        .load(call.getCallerProfilePicture())
                        .placeholder(R.drawable.ic_default_profile)
                        .into(holder.ivProfile);
            }
        }

        // Set call type icon
        if (call.getCallType() == Calls.CallType.VIDEO) {
            holder.ivCallType.setImageResource(R.drawable.ic_video_call);
        } else {
            holder.ivCallType.setImageResource(R.drawable.ic_audio_call);
        }

        // Set call status
        String callStatus = "";
        switch (call.getCallStatus()) {
            case COMPLETED:
                callStatus = isOutgoing ? "Outgoing" : "Incoming";
                holder.ivCallStatus.setImageResource(isOutgoing ?
                        R.drawable.ic_call_made : R.drawable.ic_call_received);
                break;
            case MISSED:
                callStatus = "Missed";
                holder.ivCallStatus.setImageResource(R.drawable.ic_call_missed);
                holder.tvCallInfo.setTextColor(context.getColor(R.color.red));
                break;
            case DECLINED:
                callStatus = "Declined";
                holder.ivCallStatus.setImageResource(R.drawable.ic_call_missed);
                break;
        }

        holder.tvCallInfo.setText(callStatus + " • " + DateTimeUtils.formatTimestamp(call.getStartTime()));
    }

    @Override
    public int getItemCount() {
        return callList.size();
    }

    static class CallViewHolder extends RecyclerView.ViewHolder {
        CircleImageView ivProfile;
        TextView tvName, tvCallInfo;
        ImageView ivCallStatus, ivCallType;

        public CallViewHolder(@NonNull View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvCallInfo = itemView.findViewById(R.id.tvCallInfo);
            ivCallStatus = itemView.findViewById(R.id.ivCallStatus);
            ivCallType = itemView.findViewById(R.id.ivCallType);
        }
    }
}
