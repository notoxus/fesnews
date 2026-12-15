package com.group3.fesnews.controller;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.News;
import com.group3.fesnews.util.DateTimeHelper;
import com.google.android.material.button.MaterialButton;

import java.util.List;

// RSS list
public class AdminNewsAdapter extends RecyclerView.Adapter<AdminNewsAdapter.ViewHolder> {
    public interface Listener {
        void onOpen(News news);

        void onApprove(News news);

        void onUnapprove(News news);

        void onReject(News news);

        void onDelete(News news);
    }

    private final List<News> items;
    private final Listener listener;

    public AdminNewsAdapter(List<News> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_rss_news, parent, false));
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        News n = items.get(position);
        String status = n.getStatus() == null ? "" : n.getStatus();
        boolean approved = News.STATUS_APPROVED.equals(status);
        boolean rejected = News.STATUS_REJECTED.equals(status);
        boolean pending = News.STATUS_PENDING.equals(status);

        h.tvTitle.setText(n.getTitle());

        String catLabel = "";
        if (n.getSuggestedCategory() != null && !n.getSuggestedCategory().isEmpty()) {
            try {
                catLabel = " · [" + CategoryEnum
                        .valueOf(n.getSuggestedCategory()).getDisplayName() + "]";
            } catch (Exception ignored) {
            }
        }
        h.tvMeta.setText("Nguồn: " + n.getSourceName() + catLabel
                + " · " + DateTimeHelper.formatDateTime(n.getPublishedAt()));

        if (approved) {
            h.tvStatus.setText(R.string.news_approved);
            h.tvStatus.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.purple_primary));
            h.btnPrimary.setText(R.string.revoke_approval);
        } else if (rejected) {
            h.tvStatus.setText(R.string.news_rejected);
            h.tvStatus.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.red_danger));
            h.btnPrimary.setText(R.string.approve_again);
        } else {
            h.tvStatus.setText(R.string.news_pending);
            h.tvStatus.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.amber_warning));
            h.btnPrimary.setText(R.string.approve);
        }

        h.btnSecondary.setVisibility(pending ? View.VISIBLE : View.GONE);

        h.tvTitle.setOnClickListener(v -> listener.onOpen(n));
        h.btnPrimary.setOnClickListener(v -> {
            if (approved) listener.onUnapprove(n);
            else listener.onApprove(n);
        });
        h.btnSecondary.setOnClickListener(v -> listener.onReject(n));
        h.btnDelete.setOnClickListener(v -> listener.onDelete(n));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvMeta, tvStatus;
        MaterialButton btnPrimary;
        View btnSecondary, btnDelete;

        ViewHolder(@NonNull View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tv_rss_title);
            tvMeta = v.findViewById(R.id.tv_rss_meta);
            tvStatus = v.findViewById(R.id.tv_rss_status);
            btnPrimary = v.findViewById(R.id.btn_news_primary);
            btnSecondary = v.findViewById(R.id.btn_news_secondary);
            btnDelete = v.findViewById(R.id.btn_news_delete);
        }
    }
}
