package com.group3.fesnews.controller;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import androidx.core.app.NotificationManagerCompat;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.DatabaseClient;
import com.group3.fesnews.db.NotificationDao;
import com.group3.fesnews.model.Notification;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NotificationService {
    private static final String PREFS_NAME = "festival_reminders";
    private final NotificationDao notificationDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public NotificationService() {
        notificationDao = DatabaseClient.getDatabase().notificationDao();
    }

    // Room-backed notification history APIs retained alongside WorkManager reminders.
    public void createNotification(String accountId, String festivalId, String title,
                                   String message, long scheduledAt, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                Notification notification = new Notification(
                        UUID.randomUUID().toString(), accountId, festivalId,
                        title, message, scheduledAt, false, false);
                long rowId = notificationDao.insertIfAbsent(notification);
                deliver(callback, rowId != -1, null);
            } catch (Exception e) {
                deliver(callback, false, e);
            }
        });
    }

    public void getNotifications(String accountId, Callback<List<Notification>> callback) {
        executor.execute(() -> {
            try {
                deliver(callback, notificationDao.getByAccount(accountId), null);
            } catch (Exception e) {
                deliver(callback, null, e);
            }
        });
    }

    public void markAsRead(String notificationId, Callback<Boolean> callback) {
        updateNotification(notificationId, true, callback);
    }

    public void markAsSent(String notificationId, Callback<Boolean> callback) {
        updateNotification(notificationId, false, callback);
    }

    private void updateNotification(String notificationId, boolean markRead,
                                    Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                if (markRead) notificationDao.updateStatus(notificationId);
                else notificationDao.markAsSent(notificationId);
                deliver(callback, true, null);
            } catch (Exception e) {
                deliver(callback, false, e);
            }
        });
    }

    public void deleteNotification(String notificationId, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                notificationDao.delete(notificationId);
                deliver(callback, true, null);
            } catch (Exception e) {
                deliver(callback, false, e);
            }
        });
    }

    private <T> void deliver(Callback<T> callback, T result, Exception error) {
        if (callback == null) return;
        mainHandler.post(() -> {
            if (error == null) callback.onSuccess(result);
            else callback.onError(error);
        });
    }

    public void shutdown() {
        executor.shutdown();
    }

    public boolean toggleEventReminder(
            Context context,
            String accountId,
            String festivalId,
            String festivalName,
            long festivalStartDate
    ) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String key = reminderKey(accountId, festivalId);
        WorkScheduler scheduler = new WorkScheduler(context);

        // WorkScheduler yêu cầu ngày bắt đầu hợp lệ, tránh crash với dữ liệu thiếu.
        if (festivalStartDate <= 0) {
            Toast.makeText(context, "Lễ hội chưa có ngày bắt đầu để nhắc lịch",
                    Toast.LENGTH_SHORT).show();
            return false;
        }

        if (preferences.getBoolean(key, false)) {
            scheduler.cancelReminder(accountId, festivalId);
            preferences.edit().remove(key).apply();
            cancelVisibleNotifications(context, accountId, festivalId);
            Toast.makeText(context, "Đã hủy nhắc lịch lễ hội", Toast.LENGTH_SHORT).show();
            return false;
        }

        boolean scheduled = scheduler.scheduleAllReminders(
                accountId, festivalId, festivalName, festivalStartDate);
        if (!scheduled) {
            Toast.makeText(context, "Không còn mốc thời gian để nhắc lễ hội này", Toast.LENGTH_SHORT).show();
            return false;
        }

        preferences.edit().putBoolean(key, true).apply();
        scheduler.schedulePeriodicUpdateCheck(accountId);
        Toast.makeText(context, "Đã bật nhắc lịch cho " + festivalName, Toast.LENGTH_SHORT).show();
        return true;
    }

    public boolean isJoined(Context context, String accountId, String festivalId) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(reminderKey(accountId, festivalId), false);
    }

    private String reminderKey(String accountId, String festivalId) {
        return accountId + "_" + festivalId;
    }

    private void cancelVisibleNotifications(Context context, String accountId, String festivalId) {
        for (int daysBefore = 1; daysBefore <= 2; daysBefore++) {
            String notificationId = "reminder_" + accountId + "_" + festivalId + "_" + daysBefore;
            int notificationNumber = Math.abs(notificationId.hashCode() % 100000);
            NotificationManagerCompat.from(context).cancel(notificationNumber);
        }
    }
}
