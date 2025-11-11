package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.User;

import java.util.List;

import de.hdodenhof.circleimageview.CircleImageView;

public class MembersManagementAdapter extends RecyclerView.Adapter<MembersManagementAdapter.MemberViewHolder> {

    private Context context;
    private List<User> members;
    private OnMemberActionListener listener;

    public interface OnMemberActionListener {
        void onRemoveMember(User user);
        void onMakeAdmin(User user);
        void onRemoveAdmin(User user);
    }

    public MembersManagementAdapter(Context context, List<User> members, OnMemberActionListener listener) {
        this.context = context;
        this.members = members;
        this.listener = listener;
    }

    @Override
    public MemberViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_member_manage, parent, false);
        return new MemberViewHolder(view);
    }

    @Override
    public void onBindViewHolder(MemberViewHolder holder, int position) {
        User user = members.get(position);

        holder.tvName.setText(user.getName());
        Glide.with(context).load(user.getProfilePicture()).placeholder(R.drawable.ic_default_profile).into(holder.ivProfile);

        holder.btnRemove.setOnClickListener(v -> listener.onRemoveMember(user));
        if (user.isAdmin()) {
            holder.btnMakeAdmin.setText("Remove Admin");
            holder.btnMakeAdmin.setOnClickListener(v -> listener.onRemoveAdmin(user));
        } else {
            holder.btnMakeAdmin.setText("Make Admin");
            holder.btnMakeAdmin.setOnClickListener(v -> listener.onMakeAdmin(user));
        }
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    public static class MemberViewHolder extends RecyclerView.ViewHolder {
        CircleImageView ivProfile;
        TextView tvName;
        Button btnRemove, btnMakeAdmin;

        public MemberViewHolder(View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            btnRemove = itemView.findViewById(R.id.btnRemove);
            btnMakeAdmin = itemView.findViewById(R.id.btnMakeAdmin);
        }
    }
}

