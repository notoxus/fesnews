package com.group3.fesnews.model;

import android.content.Context;
import android.widget.Toast;

public class Reminder {
    private String fesId;
    private String fesName;
    private String province;
    private long startDate;
    private long endDate;
    private String imageUrl;
    private long latestUpdate;
    private String accountId;
    private boolean isFavorite;
    private boolean isJoined;

    public Reminder() {}

    public Reminder(String fesId, String fesName, String province, long startDate, String accountId) {
        this.fesId = fesId;
        this.fesName = fesName;
        this.province = province;
        this.startDate = startDate;
        this.accountId = accountId;
        this.latestUpdate = System.currentTimeMillis();
    }

    public String getFesId() { return fesId; }
    public void setFesId(String fesId) { this.fesId = fesId; }
    public String getFesName() { return fesName; }
    public void setFesName(String fesName) { this.fesName = fesName; }
    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public long getStartDate() { return startDate; }
    public void setStartDate(long startDate) { this.startDate = startDate; }
    public long getEndDate() { return endDate; }
    public void setEndDate(long endDate) { this.endDate = endDate; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public long getLatestUpdate() { return latestUpdate; }
    public void setLatestUpdate(long latestUpdate) { this.latestUpdate = latestUpdate; }
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public boolean isFavorite() { return isFavorite; }
    public void setFavorite(boolean favorite) { isFavorite = favorite; }
    public boolean isJoined() { return isJoined; }
    public void setJoined(boolean joined) { isJoined = joined; }

    public void scheduleNotification(Context context) {
        Toast.makeText(context, "Đã bật nhắc lịch cho lễ hội: " + fesName, Toast.LENGTH_SHORT).show();
    }

    public void cancelNotification(Context context) {
        Toast.makeText(context, "Đã hủy nhắc lịch: " + fesName, Toast.LENGTH_SHORT).show();
    }
}
