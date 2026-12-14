package com.group3.fesnews.controller;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.model.Notification;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Danh sách thông báo nhắc lịch đã gửi, đọc từ Room (bảng notifications).
 */
public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    public interface Listener {
        void onNotificationClick(Notification notification);

        void onNotificationDelete(Notification notification);
    }

    private final List<Notification> items = new ArrayList<>();
    private final Listener listener;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    public NotificationAdapter(Listener listener) {
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setData(List<Notification> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    public List<Notification> getItems() {
        return new ArrayList<>(items);
    }

    public void markRead(Notification notification) {
        int index = indexOf(notification.getId());
        if (index < 0) return;
        items.get(index).setRead(true);
        notifyItemChanged(index);
    }

    public void remove(Notification notification) {
        int index = indexOf(notification.getId());
        if (index < 0) return;
        items.remove(index);
        notifyItemRemoved(index);
    }

    private int indexOf(String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id)) return i;
        }
        return -1;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Notification item = items.get(position);
        holder.tvTitle.setText(item.getTitle() != null ? item.getTitle() : "");
        holder.tvMessage.setText(item.getMessage() != null ? item.getMessage() : "");
        holder.tvTime.setText(item.getScheduledAt() > 0
                ? dateFormat.format(new Date(item.getScheduledAt())) : "");
        holder.viewUnread.setVisibility(item.isRead() ? View.GONE : View.VISIBLE);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onNotificationClick(item);
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onNotificationDelete(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvMessage, tvTime;
        View viewUnread;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_notif_title);
            tvMessage = itemView.findViewById(R.id.tv_notif_message);
            tvTime = itemView.findViewById(R.id.tv_notif_time);
            viewUnread = itemView.findViewById(R.id.view_notif_unread);
            btnDelete = itemView.findViewById(R.id.btn_notif_delete);
        }
    }
}
