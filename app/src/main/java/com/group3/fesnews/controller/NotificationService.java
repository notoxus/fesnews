package com.group3.fesnews.controller;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import com.group3.fesnews.db.NotificationDao;
import com.group3.fesnews.model.Notification;
import java.util.HashSet;
import java.util.Set;

public class NotificationService {
    NotificationDao notificationDao;
    private static final Set<String> joinedFesIds = new HashSet<>();

    public boolean toggleEventReminder(Context context, String accountId, String fesId, String fesName) {
        String key = accountId + "_" + fesId;
        if (joinedFesIds.contains(key)) {
            joinedFesIds.remove(key);
            cancelNotification(context, fesId);
            return false;
        } else {
            joinedFesIds.add(key);
            scheduleNotification(context, fesId, fesName);
            return true;
        }
    }

    public boolean isJoined(String accountId, String fesId) {
        return joinedFesIds.contains(accountId + "_" + fesId);
    }

    public void scheduleNotification(Context context, String fesId, String fesName) {
        String channelId = "fes_reminder_channel";
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "Nhắc lịch Lễ hội",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            manager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Đã đăng ký tham gia lễ hội")
                .setContentText("Hệ thống sẽ nhắc bạn trước khi " + fesName + " diễn ra!")
                .setAutoCancel(true);

        if (manager != null) {
            manager.notify(fesId.hashCode(), builder.build());
        }
        Toast.makeText(context, "Đã bật nhắc lịch cho " + fesName, Toast.LENGTH_SHORT).show();
    }

    public void cancelNotification(Context context, String fesId) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(fesId.hashCode());
        }
        Toast.makeText(context, "Đã hủy nhắc lịch lễ hội", Toast.LENGTH_SHORT).show();
    }
}
