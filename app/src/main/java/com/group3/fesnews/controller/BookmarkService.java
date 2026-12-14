package com.group3.fesnews.controller;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.group3.fesnews.db.BookmarkDao;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Bookmark;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.UUID;

public class BookmarkService {

    private final BookmarkDao bookmarkDao;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Set<String> bookmarkedFesIds = new HashSet<>();
    private final Set<String> pendingKeys = new HashSet<>();
    private final List<Runnable> readyCallbacks = new ArrayList<>();
    private boolean cacheReady;

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    public BookmarkService(BookmarkDao bookmarkDao) {
        this.bookmarkDao = bookmarkDao;
        executor.execute(() -> {
            List<Bookmark> saved = new ArrayList<>();
            try {
                saved.addAll(bookmarkDao.getAll());
            } catch (Exception ignored) {
            }

            List<Runnable> callbacks;
            synchronized (BookmarkService.this) {
                for (Bookmark bookmark : saved) {
                    String key = key(bookmark.getAccountId(), bookmark.getFestivalId());
                    if (!pendingKeys.contains(key)) {
                        bookmarkedFesIds.add(key(bookmark.getAccountId(), bookmark.getFestivalId()));
                    }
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
        return bookmarkedFesIds.contains(key(accountId, festivalId));
    }

    public synchronized boolean toggleBookmark(Context context, String accountId, String festivalId) {
        String key = key(accountId, festivalId);
        boolean nowBookmarked;
        synchronized (this) {
            nowBookmarked = bookmarkedFesIds.add(key);
            if (!nowBookmarked) bookmarkedFesIds.remove(key);
            if (!cacheReady) pendingKeys.add(key);
        }

        executor.execute(() -> {
            try {
                if (nowBookmarked) {
                    bookmarkDao.insert(new Bookmark(UUID.randomUUID().toString(), accountId,
                            festivalId, System.currentTimeMillis()));
                } else {
                    bookmarkDao.delete(accountId, festivalId);
                }
            } catch (Exception e) {
                synchronized (BookmarkService.this) {
                    if (nowBookmarked) bookmarkedFesIds.remove(key);
                    else bookmarkedFesIds.add(key);
                }
                mainHandler.post(() -> Toast.makeText(context, "Không thể cập nhật yêu thích: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
        return nowBookmarked;
    }

    public List<String> getBookmarkedFesIds(String accountId) {
        List<String> ids = new ArrayList<>();
        String prefix = accountId + "\u0000";
        synchronized (this) {
            for (String key : bookmarkedFesIds) {
                if (key.startsWith(prefix)) ids.add(key.substring(prefix.length()));
            }
        }
        return ids;
    }

    public synchronized int getTotalBookmarks() {
        return bookmarkedFesIds.size();
    }

    public void addBookmark(String accountId, String festivalId, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                Bookmark bookmark = new Bookmark(UUID.randomUUID().toString(), accountId,
                        festivalId, System.currentTimeMillis());
                boolean inserted = bookmarkDao.insert(bookmark) != -1;
                if (inserted) {
                    synchronized (this) {
                        bookmarkedFesIds.add(key(accountId, festivalId));
                    }
                }
                deliver(callback, inserted, null);
            } catch (Exception e) {
                deliver(callback, false, e);
            }
        });
    }

    public void removeBookmark(String accountId, String festivalId, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                boolean removed = bookmarkDao.delete(accountId, festivalId) > 0;
                if (removed) {
                    synchronized (this) {
                        bookmarkedFesIds.remove(key(accountId, festivalId));
                    }
                }
                deliver(callback, removed, null);
            } catch (Exception e) {
                deliver(callback, false, e);
            }
        });
    }

    public void getBookmarksByAccount(String accountId, Callback<List<Bookmark>> callback) {
        executor.execute(() -> {
            try {
                deliver(callback, bookmarkDao.getByAccount(accountId), null);
            } catch (Exception e) {
                deliver(callback, null, e);
            }
        });
    }

    public void isBookmarked(String accountId, String festivalId, Callback<Boolean> callback) {
        executor.execute(() -> {
            try {
                deliver(callback, bookmarkDao.isBookmarked(accountId, festivalId) > 0, null);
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
}
