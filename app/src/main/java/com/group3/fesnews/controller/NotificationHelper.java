package com.group3.fesnews.controller;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.group3.fesnews.R;
import com.group3.fesnews.view.FestivalDetailActivity;

public class NotificationHelper {
    private static final String CHANNEL_ID = "festival_reminder";
    private static final String CHANNEL_NAME = "Nhắc lịch lễ hội";

    // Tạo Notification Channel
    public static void createNotificationChannel(
            Context context
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            CHANNEL_NAME,
                            NotificationManager.IMPORTANCE_DEFAULT
                    );

            channel.setDescription(
                    "Thông báo nhắc lịch lễ hội"
            );

            NotificationManager manager =
                    context.getSystemService(
                            NotificationManager.class
                    );

            manager.createNotificationChannel(channel);
        }
    }

    // Hiển thị thông báo
    public static boolean showNotification(
            Context context,
            String notificationId,
            String title,
            String message,
            String festivalId
    ) {

        // Kiểm tra quyền thông báo Android 13+
        if (!hasPostNotificationPermission(context)) {
            return false;
        }

        createNotificationChannel(context);

        Intent intent = new Intent(
                context,
                FestivalDetailActivity.class
        );

        intent.putExtra(FestivalDetailActivity.EXTRA_FESTIVAL_ID, festivalId);

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        );

        int requestCode = notificationId.hashCode();

        PendingIntent pendingIntent =
                PendingIntent.getActivity(
                        context,
                        requestCode,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
                );

        int notificationNumber = notificationNumber(notificationId);

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(
                        context,
                        CHANNEL_ID
                )
                .setSmallIcon(R.drawable.logo)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(
                        new NotificationCompat.BigTextStyle()
                                .bigText(message)
                )
                .setPriority(
                        NotificationCompat.PRIORITY_DEFAULT
                )
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat.from(context)
                    .notify(notificationNumber, builder.build());

            return true;

        } catch (SecurityException e) {
            return false;
        }
    }

    public static boolean hasPostNotificationPermission(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static String reminderId(String accountId, String festivalId, int daysBefore) {
        return "reminder_" + accountId + "_" + festivalId + "_" + daysBefore;
    }

    public static String reminderKey(String accountId, String festivalId) {
        return accountId + "_" + festivalId;
    }

    public static int notificationNumber(String notificationId) {
        return Math.abs(notificationId.hashCode() % 100000);
    }
}
