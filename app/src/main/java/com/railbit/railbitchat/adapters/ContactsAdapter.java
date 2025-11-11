package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.User;
import de.hdodenhof.circleimageview.CircleImageView;
import java.util.List;

public class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.ContactViewHolder> {

    private Context context;
    private List<User> contactList;
    private OnContactClickListener listener;

    public interface OnContactClickListener {
        void onContactClick(User user);
    }

    public ContactsAdapter(Context context, List<User> contactList, OnContactClickListener listener) {
        this.context = context;
        this.contactList = contactList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_contact, parent, false);
        return new ContactViewHolder(view);
    }

    public void setSelectedMembers(List<User> selectedMembers) {
        this.contactList = selectedMembers;
        notifyDataSetChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull ContactViewHolder holder, int position) {
        User user = contactList.get(position);

        holder.tvName.setText(user.getName());
        holder.tvAbout.setText(user.getAbout() != null ? user.getAbout() : "Hey there! I am using WhatsApp.");

        if (user.getProfilePicture() != null && !user.getProfilePicture().isEmpty()) {
            Glide.with(context)
                    .load(user.getProfilePicture())
                    .placeholder(R.drawable.ic_default_profile)
                    .into(holder.ivProfile);
        } else {
            holder.ivProfile.setImageResource(R.drawable.ic_default_profile);
        }

        holder.itemView.setOnClickListener(v -> listener.onContactClick(user));
    }

    @Override
    public int getItemCount() {
        return contactList.size();
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {
        CircleImageView ivProfile;
        TextView tvName, tvAbout;

        public ContactViewHolder(@NonNull View itemView) {
            super(itemView);
            ivProfile = itemView.findViewById(R.id.ivProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvAbout = itemView.findViewById(R.id.tvAbout);
        }
    }
}
