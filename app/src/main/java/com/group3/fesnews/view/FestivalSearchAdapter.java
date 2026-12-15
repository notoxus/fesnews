package com.group3.fesnews.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.controller.BaseListAdapter;
import com.group3.fesnews.controller.ImageLoader;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.util.FestivalHelper;

public class FestivalSearchAdapter extends BaseListAdapter<Festival, FestivalSearchAdapter.FestivalViewHolder> {

    public interface OnFestivalClickListener {
        void onFestivalClick(Festival festival);
    }

    private OnFestivalClickListener clickListener;

    public void setOnFestivalClickListener(OnFestivalClickListener l) {
        this.clickListener = l;
    }

    @NonNull
    @Override
    public FestivalViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_search_festival, parent, false);

        return new FestivalViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull FestivalViewHolder holder, int position) {

        Festival festival = items.get(position);

        holder.ivImage.setContentDescription(festival.getName());
        ImageLoader.load(festival.getImageUrl(), holder.ivImage);
        holder.tvName.setText(festival.getName());

        holder.tvCategory.setText(festival.getCat() != null
                ? festival.getCat().getDisplayName()
                : "Chưa phân loại");

        holder.tvLocation.setText(FestivalHelper.getProvinceOrDefault(festival, "Chưa cập nhật địa điểm"));

        holder.tvDescription.setText(
                festival.getDescription() == null
                        ? ""
                        : festival.getDescription()
        );
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onFestivalClick(festival);
        });
    }

    static class FestivalViewHolder extends RecyclerView.ViewHolder {

        TextView tvName;
        TextView tvCategory;
        TextView tvLocation;
        TextView tvDescription;
        ImageView ivImage;

        public FestivalViewHolder(@NonNull View itemView) {
            super(itemView);

            tvName = itemView.findViewById(R.id.tv_festival_name);
            tvCategory = itemView.findViewById(R.id.tv_festival_category);
            tvLocation = itemView.findViewById(R.id.tv_festival_location);
            tvDescription = itemView.findViewById(R.id.tv_festival_description);
            ivImage = itemView.findViewById(R.id.iv_festival_image);
        }
    }

}
