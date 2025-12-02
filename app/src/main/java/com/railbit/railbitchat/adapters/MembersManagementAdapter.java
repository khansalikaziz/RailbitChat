package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.Constants;

import java.util.List;

import de.hdodenhof.circleimageview.CircleImageView;

public class MembersManagementAdapter extends RecyclerView.Adapter<MembersManagementAdapter.MemberViewHolder> {

    private Context context;
    private List<User> members;
    private OnMemberActionListener listener;
    private long currentUserId;
    private boolean currentUserAdmin = false;

    public interface OnMemberActionListener {
        void onRemoveMember(User user);
        void onMakeAdmin(User user);
        void onRemoveAdmin(User user);
    }

    public MembersManagementAdapter(Context context, List<User> members,
                                    OnMemberActionListener listener, long currentUserId) {
        this.context = context;
        this.members = members;
        this.listener = listener;
        this.currentUserId = currentUserId;

        // Check if current user is admin
        for (User u : members) {
            Log.d("Val123",u.getId()+" , "+u.isAdmin());
            if (u.getId() == currentUserId && u.isAdmin()) {
                currentUserAdmin = true;
                break;
            }
        }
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

        if (user.getProfilePicture() != null) {
            Glide.with(context)
                    .load(Constants.BASE_URL_ONE + user.getProfilePicture())
                    .placeholder(R.drawable.ic_default_profile)
                    .into(holder.ivProfile);
        }

        // Admin label
        holder.tvAdmin.setVisibility(user.isAdmin() ? View.VISIBLE : View.GONE);



        // ============ MAIN RULES ============

        if (!currentUserAdmin) {
            // Current user is NOT admin → hide ALL controls
            holder.admin.setVisibility(View.GONE);
            holder.delete.setVisibility(View.GONE);
            holder.remove.setVisibility(View.GONE);
            return;
        }

        if (user.getId() == currentUserId) {
            // Current user and admin → show nothing
            holder.admin.setVisibility(View.INVISIBLE);
            holder.delete.setVisibility(View.INVISIBLE);
            holder.remove.setVisibility(View.INVISIBLE);
            return;
        }

        if (user.isAdmin()) {
            // Other admin user
            holder.delete.setVisibility(View.VISIBLE);
            holder.admin.setVisibility(View.INVISIBLE);
            holder.delete.setOnClickListener(v -> listener.onRemoveAdmin(user));
        } else {
            // Other non-admin user
            holder.admin.setVisibility(View.VISIBLE);
            holder.delete.setVisibility(View.INVISIBLE);
            holder.admin.setOnClickListener(v -> listener.onMakeAdmin(user));
        }
        holder.remove.setOnClickListener(v -> listener.onRemoveMember(user));
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    public static class MemberViewHolder extends RecyclerView.ViewHolder {

        CircleImageView ivProfile;
        TextView tvName, tvAdmin;

        ImageView admin, delete, remove;

        public MemberViewHolder(View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvAdmin = itemView.findViewById(R.id.tvAdmin);
            admin = itemView.findViewById(R.id.admin);
            delete = itemView.findViewById(R.id.delete);
            remove = itemView.findViewById(R.id.remove);
        }
    }

    public void updateMembers(List<User> newMembers) {
        this.members.clear();
        this.members.addAll(newMembers);

        // Recalculate admin status of current user
        currentUserAdmin = false;
        for (User u : members) {
            if (u.getId() == currentUserId && u.isAdmin()) {
                currentUserAdmin = true;
                break;
            }
        }

        notifyDataSetChanged();
    }

}
