package com.group3.fesnews.controller;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.util.DateTimeHelper;
import com.group3.fesnews.util.FestivalHelper;

import java.util.List;

public class RecommendedFestivalAdapter extends RecyclerView.Adapter<RecommendedFestivalAdapter.ViewHolder> {
    public interface OnFestivalClickListener {
        void onFestivalClick(Festival festival);
    }

    private final List<Festival> items;
    private final OnFestivalClickListener listener;

    public RecommendedFestivalAdapter(List<Festival> items, OnFestivalClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_festival_recommended, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Festival fes = items.get(position);
        holder.tvTitle.setText(fes.getName());
        holder.tvLocation.setText("📍 " + FestivalHelper.getProvinceOrDefault(fes, FestivalHelper.DEFAULT_PROVINCE));
        holder.tvDate.setText(DateTimeHelper.formatShortDate(fes.getStartDate())
                + " - " + DateTimeHelper.formatDate(fes.getEndDate()));
        ImageLoader.load(fes.getImageUrl(), holder.ivBanner);
        holder.itemView.setOnClickListener(v -> listener.onFestivalClick(fes));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivBanner;
        TextView tvTitle, tvLocation, tvDate;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivBanner = itemView.findViewById(R.id.iv_rec_banner);
            tvTitle = itemView.findViewById(R.id.tv_rec_title);
            tvLocation = itemView.findViewById(R.id.tv_rec_location);
            tvDate = itemView.findViewById(R.id.tv_rec_date);
        }
    }
}
