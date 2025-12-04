package com.railbit.railbitchat.adapters;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.railbit.railbitchat.R;
import com.railbit.railbitchat.models.User;
import com.railbit.railbitchat.utils.Constants;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.hdodenhof.circleimageview.CircleImageView;

public class AddMemberAdapter extends RecyclerView.Adapter<AddMemberAdapter.UserVH> {

    private List<User> originalList;
    private List<User> filteredList;
    private List<User> selectedUsers = new ArrayList<>();

    private Context context;

    public AddMemberAdapter(List<User> users,Context context) {
        this.originalList = new ArrayList<>(users);
        this.filteredList = new ArrayList<>(users);
        this.context = context;
        for (User u : users) {
            if (u.getSelected()) selectedUsers.add(u);
        }
    }

    public List<User> getSelectedUsers() {
        return selectedUsers;
    }

    public void updateData(List<User> newUsers) {
        originalList.clear();
        originalList.addAll(newUsers);
        filteredList.clear();
        filteredList.addAll(newUsers);
        selectedUsers.clear();
        for (User u : newUsers) {
            if (u.getSelected()) selectedUsers.add(u);
        }
        notifyDataSetChanged();
    }

    public void filter(String query) {
        filteredList.clear();
        if (query == null || query.trim().isEmpty()) {
            filteredList.addAll(originalList);
        } else {
            String q = query.toLowerCase(Locale.ROOT);
            for (User u : originalList) {
                if ((u.getName() != null && u.getName().toLowerCase(Locale.ROOT).contains(q)) ||
                        (u.getPhoneNumber() != null && u.getPhoneNumber().contains(q))) {
                    filteredList.add(u);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user_select, parent, false);
        return new UserVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull UserVH holder, int position) {
        User user = filteredList.get(position);
        holder.bind(user);
    }

    @Override
    public int getItemCount() {
        return filteredList.size();
    }

    class UserVH extends RecyclerView.ViewHolder {
        CircleImageView imgProfile;
        TextView tvName, tvNumber;
        CheckBox cbSelect;

        UserVH(@NonNull View itemView) {
            super(itemView);
            imgProfile = itemView.findViewById(R.id.imgProfile);
            tvName = itemView.findViewById(R.id.tvName);
            tvNumber = itemView.findViewById(R.id.tvNumber);
            cbSelect = itemView.findViewById(R.id.cbSelect);
        }

        void bind(User user) {
            tvName.setText(user.getName());
            tvNumber.setText(user.getPhoneNumber());

            // TODO: load profilePicture with Glide/Picasso if URL
            imgProfile.setImageResource(R.drawable.ic_default_profile);

            if (user.getProfilePicture() != null && !user.getProfilePicture().trim().isEmpty()) {
                // Ensure BASE_URL ends with "/"
                String baseUrl = Constants.BASE_URL.endsWith("/") ? Constants.BASE_URL : Constants.BASE_URL + "/";
                String fullUrl = baseUrl + user.getProfilePicture().replaceFirst("^/", ""); // Remove leading slash if present

                Log.d("ProfilePicture", "Original: " + user.getProfilePicture());
                Log.d("ProfilePicture", "Full URL: " + fullUrl);

                Glide.with(context)
                        .load(fullUrl)
                        .placeholder(R.drawable.ic_default_profile)
                        .error(R.drawable.ic_default_profile)
                        .timeout(10000) // 10s timeout
                        .into(imgProfile);
            }else{
                imgProfile.setImageResource(R.drawable.ic_default_profile);
            }

            cbSelect.setOnCheckedChangeListener(null);
            cbSelect.setChecked(user.getSelected());

            View.OnClickListener toggleListener = v -> {
                boolean newState = !user.getSelected();
                user.setSelected(newState);
                cbSelect.setChecked(newState);
                if (newState) {
                    if (!selectedUsers.contains(user)) selectedUsers.add(user);
                } else {
                    selectedUsers.remove(user);
                }
            };

            itemView.setOnClickListener(toggleListener);
            imgProfile.setOnClickListener(toggleListener);

            cbSelect.setOnCheckedChangeListener((buttonView, isChecked) -> {
                user.setSelected(isChecked);
                if (isChecked) {
                    if (!selectedUsers.contains(user)) selectedUsers.add(user);
                } else {
                    selectedUsers.remove(user);
                }
            });
        }
    }
}
