package com.group3.fesnews.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.controller.BaseListAdapter;
import com.group3.fesnews.model.FesActivity;
import com.group3.fesnews.util.DateTimeHelper;

public class FesActivityAdapter extends BaseListAdapter<FesActivityAdapter.ActivityItem, FesActivityAdapter.ActivityViewHolder> {

    public static class ActivityItem {
        private final FesActivity activity;
        private final String festivalName;

        public ActivityItem(FesActivity activity, String festivalName) {
            this.activity = activity;
            this.festivalName = festivalName;
        }

        public FesActivity getActivity() {
            return activity;
        }

        public String getFestivalName() {
            return festivalName;
        }
    }

    @NonNull
    @Override
    public ActivityViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_search_activity, parent, false);

        return new ActivityViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ActivityViewHolder holder, int position) {

        ActivityItem item = items.get(position);
        FesActivity activity = item.getActivity();

        holder.tvName.setText(activity.getName());
        String venue = activity.getVenue();
        holder.tvFestival.setText(venue == null || venue.trim().isEmpty()
                ? item.getFestivalName()
                : item.getFestivalName() + " · " + venue);

        if (activity.getStartTime() <= 0) {
            holder.tvTime.setText("Thời gian: chưa cập nhật");
            return;
        }
        if (activity.isAllDay()) {
            holder.tvTime.setText("Thời gian: " + DateTimeHelper.formatDate(activity.getStartTime()) + " · Cả ngày");
            return;
        }
        holder.tvTime.setText("Thời gian: " + DateTimeHelper.formatDateTime(activity.getStartTime()));
    }

    static class ActivityViewHolder extends RecyclerView.ViewHolder {

        TextView tvName;
        TextView tvFestival;
        TextView tvTime;

        ActivityViewHolder(@NonNull View itemView) {
            super(itemView);

            tvName = itemView.findViewById(R.id.tv_activity_name);
            tvFestival = itemView.findViewById(R.id.tv_activity_festival);
            tvTime = itemView.findViewById(R.id.tv_activity_time);
        }
    }
}
