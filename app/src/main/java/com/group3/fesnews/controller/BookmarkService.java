package com.group3.fesnews.controller;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.FavoriteFestivalDao;
import com.group3.fesnews.model.FavoriteFestivalEntity;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.util.AsyncHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BookmarkService {
    private final FavoriteFestivalDao favoriteDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Map<String, FavoriteFestivalEntity> favorites = new HashMap<>();
    private final Set<String> pendingKeys = new HashSet<>();
    private final List<Runnable> readyCallbacks = new ArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean cacheReady;

    public BookmarkService(FavoriteFestivalDao favoriteDao) {
        this.favoriteDao = favoriteDao;
        executor.execute(() -> {
            List<FavoriteFestivalEntity> saved = new ArrayList<>();
            try {
                saved.addAll(favoriteDao.getAll());
            } catch (Exception ignored) { }

            List<Runnable> callbacks;
            synchronized (this) {
                for (FavoriteFestivalEntity favorite : saved) {
                    String key = key(favorite.accountId, favorite.festivalId);
                    if (!pendingKeys.contains(key)) favorites.put(key, favorite);
                }
                pendingKeys.clear();
                cacheReady = true;
                callbacks = new ArrayList<>(readyCallbacks);
                readyCallbacks.clear();
            }
            for (Runnable callback : callbacks) mainHandler.post(callback);
        });
    }

    public void whenCacheReady(Runnable callback) {
        if (callback == null) return;
        synchronized (this) {
            if (!cacheReady) {
                readyCallbacks.add(callback);
                return;
            }
        }
        mainHandler.post(callback);
    }

    private String key(String accountId, String festivalId) {
        return accountId + "\u0000" + festivalId;
    }

    public synchronized boolean isBookmarked(String accountId, String festivalId) {
        return favorites.containsKey(key(accountId, festivalId));
    }

    public synchronized boolean toggleBookmark(Context context, String accountId, Festival festival) {
        if (festival == null || festival.getId() == null || festival.getId().isEmpty()) return false;
        String festivalId = festival.getId();
        String key = key(accountId, festivalId);
        FavoriteFestivalEntity previous = favorites.get(key);
        boolean nowBookmarked = previous == null;
        if (nowBookmarked) {
            favorites.put(key, FavoriteFestivalEntity.fromFestival(
                    accountId, festival, System.currentTimeMillis(), false));
        } else {
            favorites.remove(key);
        }
        if (!cacheReady) pendingKeys.add(key);

        executor.execute(() -> {
            try {
                if (nowBookmarked) {
                    favoriteDao.upsert(FavoriteFestivalEntity.fromFestival(
                            accountId, festival, System.currentTimeMillis(), false));
                } else {
                    favoriteDao.delete(accountId, festivalId);
                }
            } catch (Exception e) {
                synchronized (BookmarkService.this) {
                    if (nowBookmarked) favorites.remove(key);
                    else if (previous != null) favorites.put(key, previous);
                }
                mainHandler.post(() -> Toast.makeText(context,
                        "Không thể cập nhật yêu thích: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
        return nowBookmarked;
    }

    /** Adds or refreshes the cached snapshot without toggling its saved state. */
    public void cacheFavorite(String accountId, Festival festival) {
        if (festival == null || festival.getId() == null || festival.getId().isEmpty()) return;
        String key = key(accountId, festival.getId());
        synchronized (this) {
            FavoriteFestivalEntity existing = favorites.get(key);
            if (existing == null) return;
            FavoriteFestivalEntity refreshed = FavoriteFestivalEntity.fromFestival(
                    accountId, festival, existing.savedAt, existing.isNotified);
            favorites.put(key, refreshed);
        }
        executor.execute(() -> {
            FavoriteFestivalEntity existing = favoriteDao.get(accountId, festival.getId());
            if (existing != null) {
                favoriteDao.upsert(FavoriteFestivalEntity.fromFestival(
                        accountId, festival, existing.savedAt, existing.isNotified));
            }
        });
    }

    public synchronized List<String> getBookmarkedFesIds(String accountId) {
        List<String> ids = new ArrayList<>();
        String prefix = accountId + "\u0000";
        for (String key : favorites.keySet()) {
            if (key.startsWith(prefix)) ids.add(key.substring(prefix.length()));
        }
        return ids;
    }

    public synchronized List<Festival> getBookmarkedFestivals(String accountId) {
        List<FavoriteFestivalEntity> saved = getFavoriteEntitiesLocked(accountId);
        List<Festival> result = new ArrayList<>(saved.size());
        for (FavoriteFestivalEntity favorite : saved) result.add(favorite.toFestival());
        return result;
    }

    public synchronized Festival getCachedFestival(String accountId, String festivalId) {
        FavoriteFestivalEntity favorite = favorites.get(key(accountId, festivalId));
        return favorite == null ? null : favorite.toFestival();
    }

    public synchronized int getTotalBookmarks() {
        return favorites.size();
    }

    private List<FavoriteFestivalEntity> getFavoriteEntitiesLocked(String accountId) {
        List<FavoriteFestivalEntity> result = new ArrayList<>();
        String prefix = accountId + "\u0000";
        for (Map.Entry<String, FavoriteFestivalEntity> entry : favorites.entrySet()) {
            if (entry.getKey().startsWith(prefix)) result.add(entry.getValue());
        }
        result.sort((left, right) -> Long.compare(right.savedAt, left.savedAt));
        return result;
    }

    public void addBookmark(String accountId, Festival festival, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                FavoriteFestivalEntity existing = favoriteDao.get(accountId, festival.getId());
                long savedAt = existing == null ? System.currentTimeMillis() : existing.savedAt;
                favoriteDao.upsert(FavoriteFestivalEntity.fromFestival(accountId, festival, savedAt,
                        existing != null && existing.isNotified));
                synchronized (this) {
                    favorites.put(key(accountId, festival.getId()),
                            FavoriteFestivalEntity.fromFestival(accountId, festival, savedAt,
                                    existing != null && existing.isNotified));
                }
                AsyncHelper.deliver(mainHandler, callback, true, null);
            } catch (Exception e) {
                AsyncHelper.deliver(mainHandler, callback, false, e);
            }
        });
    }

    public void removeBookmark(String accountId, String festivalId, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                boolean removed = favoriteDao.delete(accountId, festivalId) > 0;
                if (removed) synchronized (this) { favorites.remove(key(accountId, festivalId)); }
                AsyncHelper.deliver(mainHandler, callback, removed, null);
            } catch (Exception e) {
                AsyncHelper.deliver(mainHandler, callback, false, e);
            }
        });
    }

    public void shutdown() { executor.shutdown(); }
}
