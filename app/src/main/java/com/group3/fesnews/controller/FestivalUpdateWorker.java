
package com.group3.fesnews.controller;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.AppDatabase;
import com.group3.fesnews.db.DatabaseClient;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.db.NotificationDao;
import com.group3.fesnews.model.FavoriteFestivalEntity;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.Notification;

import java.util.List;
import java.util.concurrent.TimeUnit;

public class FestivalUpdateWorker extends Worker {

    private static final String PREFS_UPDATE = "festival_update_prefs";
    private static final String PREFS_REMINDER = "event_reminder_prefs";

    public FestivalUpdateWorker(
            @NonNull Context context,
            @NonNull WorkerParameters params
    ) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        String accountId = getInputData().getString("accountId");

        if (accountId == null || accountId.isEmpty()) {
            return Result.failure();
        }

        if (DatabaseClient.getDatabase() == null) {
            DatabaseClient.initialize(getApplicationContext());
        }

        AppDatabase db = DatabaseClient.getDatabase();
        NotificationDao notificationDao = db.notificationDao();

        SharedPreferences updatePrefs = getApplicationContext()
                .getSharedPreferences(PREFS_UPDATE, Context.MODE_PRIVATE);

        SharedPreferences reminderPrefs = getApplicationContext()
                .getSharedPreferences(PREFS_REMINDER, Context.MODE_PRIVATE);

        String lastCheckKey = "last_check_" + accountId;
        long lastCheckedAt = updatePrefs.getLong(
                lastCheckKey,
                System.currentTimeMillis()
        );

        try {
            List<FavoriteFestivalEntity> favorites = db.favoriteFestivalDao().getByAccount(accountId);

            if (favorites == null || favorites.isEmpty()) {
                updatePrefs.edit()
                        .putLong(lastCheckKey, System.currentTimeMillis())
                        .apply();

                return Result.success();
            }

            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            WorkScheduler scheduler = new WorkScheduler(getApplicationContext());

            long maxSeenUpdate = lastCheckedAt;

            for (FavoriteFestivalEntity favorite : favorites) {
                String fesId = favorite.festivalId;

                DocumentSnapshot doc = Tasks.await(
                        firestore.collection(FirebaseFesRepo.COLLECTION_FESTIVALS).document(fesId).get(),
                        10,
                        TimeUnit.SECONDS
                );

                Festival festival = doc.toObject(Festival.class);

                if (festival == null) {
                    continue;
                }

                if (festival.getId() == null || festival.getId().isEmpty()) {
                    festival.setId(doc.getId());
                }

                long updatedAt = festival.getUpdatedAt();
                long savedAt = favorite.savedAt;
                boolean wasNotified = favorite.isNotified;
                if (updatedAt > favorite.lastUpdated) {
                    favorite = FavoriteFestivalEntity.fromFestival(
                            accountId, festival, savedAt, wasNotified);
                    db.favoriteFestivalDao().upsert(favorite);
                    BookmarkService bookmarkService = DatabaseClient.getBookmarkService();
                    if (bookmarkService != null) bookmarkService.cacheFavorite(accountId, festival);
                }

                if (updatedAt > lastCheckedAt) {
                    if (updatedAt > maxSeenUpdate) {
                        maxSeenUpdate = updatedAt;
                    }

                    // Nếu người dùng đang bật nhắc lịch cho lễ hội này, đặt lại mốc giờ mới
                    if (reminderPrefs.getBoolean(NotificationHelper.reminderKey(accountId, fesId), false)
                            && festival.getStartDate() > 0) {
                        scheduler.scheduleAllReminders(
                                accountId,
                                fesId,
                                festival.getName(),
                                festival.getStartDate()
                        );
                    }

                    String notifId = "update_"
                            + accountId + "_"
                            + fesId + "_"
                            + updatedAt;

                    Notification existing = notificationDao.getById(notifId);

                    if (existing == null) {
                        String title = "Cập nhật lịch trình lễ hội";
                        String msg = "Lễ hội " + festival.getName()
                                + " vừa có thông tin cập nhật mới.";

                        Notification notification = new Notification(
                                notifId,
                                accountId,
                                fesId,
                                title,
                                msg,
                                System.currentTimeMillis(),
                                false,
                                false
                        );

                        notificationDao.insertIfAbsent(notification);
                        existing = notificationDao.getById(notifId);
                    }

                    if (existing != null && !existing.isSent()) {
                        boolean sent = NotificationHelper.showNotification(
                                getApplicationContext(),
                                notifId,
                                existing.getTitle(),
                                existing.getMessage(),
                                fesId
                        );

                        if (sent) {
                            notificationDao.markAsSent(notifId);
                        }
                    }
                }
            }

            updatePrefs.edit()
                    .putLong(lastCheckKey, maxSeenUpdate)
                    .apply();

            return Result.success();

        } catch (Exception e) {
            return Result.retry();
        }
    }
}
