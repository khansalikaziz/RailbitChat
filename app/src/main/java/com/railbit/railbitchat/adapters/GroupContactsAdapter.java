package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.User;

import java.util.List;

public class GroupContactsAdapter extends RecyclerView.Adapter<GroupContactsAdapter.ViewHolder> {

    public interface OnContactSelectListener {
        void onContactSelected(User user, boolean isSelected);
    }

    private final Context context;
    private final List<User> contactList;
    private final OnContactSelectListener listener;

    public GroupContactsAdapter(Context context, List<User> contactList, OnContactSelectListener listener) {
        this.context = context;
        this.contactList = contactList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_contact_group, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        User user = contactList.get(position);

        holder.tvName.setText(user.getName());
        holder.tvPhone.setText(user.getPhoneNumber());

        Glide.with(context)
                .load(user.getProfilePicture())
                .placeholder(R.drawable.ic_whatsapp_logo)
                .into(holder.ivProfile);

        holder.checkBox.setOnCheckedChangeListener(null);
        holder.checkBox.setChecked(user.getSelected());

        // ✅ Handle checkbox clicks
        holder.checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            user.setSelected(isChecked);
            listener.onContactSelected(user, isChecked);
        });

        // ✅ Handle item click as well
        holder.itemView.setOnClickListener(v -> {
            boolean newState = !holder.checkBox.isChecked();
            holder.checkBox.setChecked(newState);
        });
    }

    @Override
    public int getItemCount() {
        return contactList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivProfile;
        TextView tvName, tvPhone;
        CheckBox checkBox;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvPhone = itemView.findViewById(R.id.tvPhone);
            checkBox = itemView.findViewById(R.id.checkBox);
        }
    }
}
