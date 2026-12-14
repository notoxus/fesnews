package com.group3.fesnews.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.controller.ImageLoader;
import com.group3.fesnews.model.News;

import java.util.ArrayList;
import java.util.List;

public class NewsAdapter extends RecyclerView.Adapter<NewsAdapter.NewsViewHolder> {
    public interface OnNewsClickListener {
        void onNewsClick(News news);
    }

    private final List<News> newsList = new ArrayList<>();
    private OnNewsClickListener listener;

    public void setOnNewsClickListener(OnNewsClickListener listener) {
        this.listener = listener;
    }

    public void setData(List<News> data) {
        newsList.clear();
        if (data != null) newsList.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NewsViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_search_news, parent, false);
        return new NewsViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NewsViewHolder holder, int position) {
        News news = newsList.get(position);
        holder.tvTitle.setText(news.getTitle());
        holder.tvSummary.setText(news.getSummary() == null ? "" : news.getSummary());
        holder.tvSource.setText(news.getSourceName() == null ? "Nguồn tin" : news.getSourceName());
        ImageLoader.load(news.getImageUrl(), holder.ivThumb, android.R.drawable.ic_menu_gallery);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onNewsClick(news);
        });
    }

    @Override
    public int getItemCount() {
        return newsList.size();
    }

    static class NewsViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvSummary, tvSource;
        ImageView ivThumb;

        NewsViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_news_title);
            tvSummary = itemView.findViewById(R.id.tv_news_summary);
            tvSource = itemView.findViewById(R.id.tv_news_source);
            ivThumb = itemView.findViewById(R.id.iv_news_thumb);
        }
    }
}