package com.group3.fesnews.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.group3.fesnews.model.FavoriteFestivalEntity;

import java.util.List;

@Dao
public interface FavoriteFestivalDao {
    @Query("SELECT * FROM favorite_festivals")
    List<FavoriteFestivalEntity> getAll();

    @Query("SELECT * FROM favorite_festivals WHERE accountId = :accountId ORDER BY savedAt DESC")
    List<FavoriteFestivalEntity> getByAccount(String accountId);

    @Query("SELECT * FROM favorite_festivals WHERE accountId = :accountId AND festivalId = :festivalId LIMIT 1")
    FavoriteFestivalEntity get(String accountId, String festivalId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(FavoriteFestivalEntity favorite);

    @Query("DELETE FROM favorite_festivals WHERE accountId = :accountId AND festivalId = :festivalId")
    int delete(String accountId, String festivalId);

    @Query("SELECT COUNT(*) FROM favorite_festivals WHERE accountId = :accountId AND festivalId = :festivalId")
    int isFavorite(String accountId, String festivalId);

    @Query("UPDATE favorite_festivals SET isNotified = :notified WHERE accountId = :accountId AND festivalId = :festivalId")
    void setNotified(String accountId, String festivalId, boolean notified);
}
