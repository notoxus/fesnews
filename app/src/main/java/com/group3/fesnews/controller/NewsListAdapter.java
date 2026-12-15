package com.group3.fesnews.controller;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.model.News;
import com.group3.fesnews.util.DateTimeHelper;

public class NewsListAdapter extends BaseListAdapter<News, NewsListAdapter.ViewHolder> {
    public interface OnNewsClickListener {
        void onNewsClick(News news);
    }

    private OnNewsClickListener listener;

    public void setOnNewsClickListener(OnNewsClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_news, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        bindFields(holder.itemView, holder.ivImage, holder.tvTitle, holder.tvSummary, holder.tvMeta,
                items.get(position), listener);
    }

    public static void bindItemView(View item, News news, OnNewsClickListener listener) {
        bindFields(item,
                item.findViewById(R.id.iv_news_thumb),
                item.findViewById(R.id.tv_news_title),
                item.findViewById(R.id.tv_news_summary),
                item.findViewById(R.id.tv_news_meta),
                news, listener);
    }

    private static void bindFields(View item, ImageView ivImage, TextView tvTitle,
                                   TextView tvSummary, TextView tvMeta,
                                   News news, OnNewsClickListener listener) {
        tvTitle.setText(news.getTitle());
        tvSummary.setText(news.getSummary() == null ? "" : news.getSummary());
        tvMeta.setText((news.getSourceName() != null ? news.getSourceName() : "")
                + " · " + (news.getPublishedAt() > 0
                ? DateTimeHelper.formatDate(news.getPublishedAt()) : ""));
        ImageLoader.load(news.getImageUrl(), ivImage);
        item.setOnClickListener(v -> {
            if (listener != null) listener.onNewsClick(news);
        });
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivImage;
        TextView tvTitle, tvSummary, tvMeta;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_news_thumb);
            tvTitle = itemView.findViewById(R.id.tv_news_title);
            tvSummary = itemView.findViewById(R.id.tv_news_summary);
            tvMeta = itemView.findViewById(R.id.tv_news_meta);
        }
    }
}
