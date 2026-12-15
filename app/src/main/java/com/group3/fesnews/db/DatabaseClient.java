package com.group3.fesnews.db;

import android.content.Context;
import androidx.room.Room;
import com.group3.fesnews.controller.BookmarkService;

public class DatabaseClient {

    private static AppDatabase db;
    private static BookmarkService bookmarkService;

    public static synchronized void initialize(Context context) {
        if (db != null) return;

        db = Room.databaseBuilder(
                context.getApplicationContext(),
                AppDatabase.class,
                "festival_database"
        ).addMigrations(AppDatabase.MIGRATION_2_3).build();

        bookmarkService = new BookmarkService(
                db.favoriteFestivalDao()
        );
    }

    public static BookmarkService getBookmarkService() {
        return bookmarkService;
    }

    public static AppDatabase getDatabase() {
        return db;
    }
}
