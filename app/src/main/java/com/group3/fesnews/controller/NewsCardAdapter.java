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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Thẻ tin tức dạng link: chỉ hiển thị các thuộc tính đã trích xuất từ RSS
 * (ảnh, nguồn, tiêu đề, mô tả ngắn, ngày đăng). Nội dung bài viết mở ở trình duyệt.
 */
public class NewsCardAdapter extends RecyclerView.Adapter<NewsCardAdapter.ViewHolder> {
    public interface OnNewsClickListener {
        void onNewsClick(News news);
    }

    private final List<News> items = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private OnNewsClickListener listener;

    public void setOnNewsClickListener(OnNewsClickListener listener) {
        this.listener = listener;
    }

    public void setData(List<News> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_news_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        News news = items.get(position);
        holder.tvSource.setText(news.getSourceName() == null
                ? holder.itemView.getContext().getString(R.string.news_source_unknown)
                : news.getSourceName());
        holder.tvTitle.setText(news.getTitle());
        holder.tvSummary.setText(news.getSummary() == null ? "" : news.getSummary());
        holder.tvDate.setText(news.getPublishedAt() > 0
                ? dateFormat.format(new Date(news.getPublishedAt())) : "");
        ImageLoader.load(news.getImageUrl(), holder.ivImage, android.R.drawable.ic_menu_gallery);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onNewsClick(news);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivImage;
        TextView tvSource, tvTitle, tvSummary, tvDate;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_news_card_image);
            tvSource = itemView.findViewById(R.id.tv_news_card_source);
            tvTitle = itemView.findViewById(R.id.tv_news_card_title);
            tvSummary = itemView.findViewById(R.id.tv_news_card_summary);
            tvDate = itemView.findViewById(R.id.tv_news_card_date);
        }
    }
}
