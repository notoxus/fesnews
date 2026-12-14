package com.group3.fesnews.db;

import androidx.room.Insert;
import androidx.room.Dao;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import com.group3.fesnews.model.Bookmark;

import java.util.List;

@Dao
public interface BookmarkDao {

    @Query("SELECT * FROM bookmarks")
    List<Bookmark> getAll();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(Bookmark bookmark);

    @Query("DELETE FROM bookmarks " +
           "WHERE accountId = :accountId " +
           "AND festivalId = :festivalId")
    int delete(String accountId, String festivalId);

    @Query("SELECT * FROM bookmarks " +
           "WHERE accountId = :accountId " +
           "ORDER BY savedAt DESC")
    List<Bookmark> getByAccount(String accountId);


    @Query("SELECT COUNT(*) FROM bookmarks " +
           "WHERE accountId = :accountId " +
           "AND festivalId = :festivalId")
    int isBookmarked(String accountId, String festivalId);
}
