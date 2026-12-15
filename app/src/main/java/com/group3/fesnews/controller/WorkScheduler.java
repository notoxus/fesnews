package com.group3.fesnews.controller;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

public class WorkScheduler {

    private final WorkManager workManager;

    public WorkScheduler(Context context) {
        workManager = WorkManager.getInstance(context.getApplicationContext());
    }

    // 1. Lên lịch nhắc lễ hội
    public boolean scheduleReminder(
            String accountId,
            String festivalId,
            String festivalName,
            long festivalStartDate,
            int daysBefore
    ) {
        if (daysBefore < 1 || daysBefore > 2) {
            throw new IllegalArgumentException("daysBefore chỉ nhận giá trị 1 hoặc 2");
        }
        if (festivalStartDate <= 0) {
            throw new IllegalArgumentException("Ngày tổ chức lễ hội không hợp lệ");
        }

        long reminderTime = festivalStartDate - TimeUnit.DAYS.toMillis(daysBefore);
        long delay = reminderTime - System.currentTimeMillis();

        if (delay <= 0) {
            return false;
        }

        Data inputData = new Data.Builder()
                .putString("accountId", accountId)
                .putString("festivalId", festivalId)
                .putString("festivalName", festivalName)
                .putLong("festivalStartDate", festivalStartDate)
                .putInt("daysBefore", daysBefore)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInputData(inputData)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .addTag("account_" + accountId)
                .build();

        String uniqueWorkName = NotificationHelper.reminderId(accountId, festivalId, daysBefore);

        // Đổi sang REPLACE để cập nhật lại giờ nhắc nếu lễ hội đổi ngày tổ chức
        workManager.enqueueUniqueWork(
                uniqueWorkName,
                ExistingWorkPolicy.REPLACE,
                request
        );

        return true;
    }

    // 2. Đặt lịch nhắc trước cả 2 ngày và 1 ngày
    public boolean scheduleAllReminders(
            String accountId,
            String festivalId,
            String festivalName,
            long festivalStartDate
    ) {
        boolean twoDayReminder = scheduleReminder(
                accountId, festivalId, festivalName, festivalStartDate, 2
        );
        boolean oneDayReminder = scheduleReminder(
                accountId, festivalId, festivalName, festivalStartDate, 1
        );
        return twoDayReminder || oneDayReminder;
    }

    // 3. Hủy lịch nhắc của một lễ hội
    public void cancelReminder(String accountId, String festivalId) {
        for (int days = 1; days <= 2; days++) {
            String uniqueWorkName = NotificationHelper.reminderId(accountId, festivalId, days);
            workManager.cancelUniqueWork(uniqueWorkName);
        }
    }

    public void cancelAllReminders(String accountId) {
        workManager.cancelAllWorkByTag("account_" + accountId);
    }

    // 4. Lên lịch kiểm tra định kỳ cập nhật lịch trình lễ hội từ Firestore
    public void schedulePeriodicUpdateCheck(String accountId) {
        if (accountId == null || accountId.isEmpty()) {
            return;
        }

        Data inputData = new Data.Builder()
                .putString("accountId", accountId)
                .build();

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest periodicRequest = new PeriodicWorkRequest.Builder(
                FestivalUpdateWorker.class,
                12,
                TimeUnit.HOURS
        )
                .setInputData(inputData)
                .setConstraints(constraints)
                .addTag("periodic_update_" + accountId)
                .build();

        workManager.enqueueUniquePeriodicWork(
                "festival_update_" + accountId,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
        );
    }

    public void cancelPeriodicUpdateCheck(String accountId) {
        if (accountId == null || accountId.isEmpty()) {
            return;
        }
        workManager.cancelUniqueWork("festival_update_" + accountId);
    }
}