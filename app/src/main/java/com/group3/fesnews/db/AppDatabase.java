package com.group3.fesnews.db;

import androidx.room.Database;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.room.RoomDatabase;
import com.group3.fesnews.model.FavoriteFestivalEntity;
import com.group3.fesnews.model.Notification;

@Database(
    entities = {
        FavoriteFestivalEntity.class,
        Notification.class
    },
    version = 3,
    exportSchema = false
)

public abstract class AppDatabase extends RoomDatabase {
    public abstract FavoriteFestivalDao favoriteFestivalDao();
    public abstract NotificationDao notificationDao();

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `favorite_festivals` ("
                    + "`accountId` TEXT NOT NULL, `festivalId` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, `category` TEXT NOT NULL, `province` TEXT NOT NULL, "
                    + "`address` TEXT NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER NOT NULL, "
                    + "`bannerUrl` TEXT, `summary` TEXT, `activitiesJson` TEXT NOT NULL, "
                    + "`lastUpdated` INTEGER NOT NULL, `isNotified` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL, "
                    + "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `ggPlace` TEXT, "
                    + "`houseNum` TEXT, `street` TEXT, `ward` TEXT, `district` TEXT, "
                    + "PRIMARY KEY(`accountId`, `festivalId`))");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_festivals_accountId_savedAt` "
                    + "ON `favorite_festivals` (`accountId`, `savedAt`)");
            db.execSQL("INSERT OR IGNORE INTO `favorite_festivals` "
                    + "(`accountId`, `festivalId`, `title`, `category`, `province`, `address`, "
                    + "`startDate`, `endDate`, `activitiesJson`, `lastUpdated`, `isNotified`, `savedAt`, "
                    + "`latitude`, `longitude`) "
                    + "SELECT `accountId`, `festivalId`, '', '', '', '', 0, 0, '[]', 0, 0, `savedAt`, 0, 0 "
                    + "FROM `bookmarks`");
            db.execSQL("DROP TABLE IF EXISTS `bookmarks`");
        }
    };
}
