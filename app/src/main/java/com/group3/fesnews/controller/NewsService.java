package com.group3.fesnews.controller;

import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.News;
import com.group3.fesnews.model.RssSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class NewsService {
    private static final String COLLECTION_NEWS = "news";
    private static final int MAX_ITEMS_PER_SOURCE = 10;

    // Danh sách các nguồn RSS của ứng dụng
    private static final List<RssSource> RSS_SOURCES = Arrays.asList(
            // Nguồn chuyên biệt: ngưỡng lọc thường (strictFilter = false)
            new RssSource("Thanh Niên - Văn hóa", "https://thanhnien.vn/rss/van-hoa.rss", false),
            new RssSource("VnExpress - Du lịch", "https://vnexpress.net/rss/du-lich.rss", false),
            new RssSource("Thanh Niên - Đời sống", "https://thanhnien.vn/rss/doi-song.rss", false),
            new RssSource("Thanh Niên - Giải trí", "https://thanhnien.vn/rss/ban-can-biet/giai-tri.rss", false),

            // Nguồn thời sự / tin tổng hợp: siết chặt ngưỡng lọc (strictFilter = true)
            new RssSource("Thanh Niên - Thời sự", "https://thanhnien.vn/rss/thoi-su.rss", true),
            new RssSource("VnExpress - Thời sự", "https://vnexpress.net/rss/thoi-su.rss", true),
            new RssSource("Tuổi Trẻ - Thời sự", "https://tuoitre.vn/rss/thoi-su.rss", true),
            new RssSource("Tuổi Trẻ - Tin mới nhất", "https://tuoitre.vn/rss/tin-moi-nhat.rss", true)
    );

    // Dùng chung thread pool, tránh rò rỉ luồng mỗi lần sync
    private static final ExecutorService FETCH_POOL = Executors.newFixedThreadPool(4);
    private static final ExecutorService COORDINATOR = Executors.newSingleThreadExecutor();

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final RssParser rssParser = new RssParser();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public void syncRssNews(Callback<List<News>> callback) {
        COORDINATOR.execute(() -> {
            try {
                // 1. Gửi task tải song song tất cả nguồn báo
                List<Future<List<News>>> futures = new ArrayList<>();
                for (RssSource source : RSS_SOURCES) {
                    futures.add(FETCH_POOL.submit(() -> rssParser.fetchAndParse(source, MAX_ITEMS_PER_SOURCE)));
                }

                // 2. Gom kết quả, khử trùng lặp cục bộ theo ID
                Map<String, News> candidateMap = new LinkedHashMap<>();
                int failedSources = 0;
                for (Future<List<News>> future : futures) {
                    try {
                        List<News> items = future.get(8, TimeUnit.SECONDS);
                        for (News item : items) {
                            candidateMap.putIfAbsent(item.getId(), item);
                        }
                    } catch (Exception e) {
                        future.cancel(true);
                        failedSources++;
                    }
                }

                if (candidateMap.isEmpty()) {
                    if (failedSources == RSS_SOURCES.size()) {
                        throw new Exception("Không thể kết nối tới các nguồn tin RSS.");
                    }
                    mainHandler.post(() -> {
                        if (callback != null) callback.onSuccess(new ArrayList<>());
                    });
                    return;
                }

                // 3. Kiểm tra song song các ID đã tồn tại trên Firestore
                List<News> candidates = new ArrayList<>(candidateMap.values());
                List<Task<DocumentSnapshot>> checkTasks = new ArrayList<>();
                for (News item : candidates) {
                    checkTasks.add(db.collection(COLLECTION_NEWS).document(item.getId()).get());
                }
                List<DocumentSnapshot> snapshots = Tasks.await(Tasks.whenAllSuccess(checkTasks));

                // 4. Ghi hàng loạt bài viết mới bằng WriteBatch
                WriteBatch batch = db.batch();
                List<News> added = new ArrayList<>();
                for (int i = 0; i < candidates.size(); i++) {
                    if (!snapshots.get(i).exists()) {
                        News newItem = candidates.get(i);
                        DocumentReference ref = db.collection(COLLECTION_NEWS).document(newItem.getId());
                        batch.set(ref, newItem);
                        added.add(newItem);
                    }
                }

                if (!added.isEmpty()) {
                    Tasks.await(batch.commit());
                }

                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess(added);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError(e);
                });
            }
        });
    }

    public void getPendingNews(Callback<List<News>> callback) {
        queryByStatus("PENDING", callback);
    }

    public void getApprovedNews(Callback<List<News>> callback) {
        queryByStatus("APPROVED", callback);
    }

    public void getApprovedNewsByFestival(String fesId, Callback<List<News>> callback) {
        db.collection(COLLECTION_NEWS)
                .whereEqualTo("status", "APPROVED")
                .whereEqualTo("fesId", fesId)
                .get()
                .addOnSuccessListener(snap -> deliverNews(snap, callback))
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    public void approveNews(String newsId, Callback<Void> callback) {
        approveNews(newsId, null, callback);
    }

    public void approveNews(String newsId, String fesId, Callback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "APPROVED");
        updates.put("fesId", fesId);
        updateNews(newsId, updates, callback);
    }

    public void rejectNews(String newsId, Callback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "REJECTED");
        updateNews(newsId, updates, callback);
    }

    private void updateNews(String newsId, Map<String, Object> updates, Callback<Void> callback) {
        db.collection(COLLECTION_NEWS).document(newsId).update(updates)
                .addOnSuccessListener(unused -> {
                    if (callback != null) callback.onSuccess(null);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    private void queryByStatus(String status, Callback<List<News>> callback) {
        db.collection(COLLECTION_NEWS)
                .whereEqualTo("status", status)
                .get()
                .addOnSuccessListener(snap -> deliverNews(snap, callback))
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    private void deliverNews(QuerySnapshot snap, Callback<List<News>> callback) {
        List<News> list = toNewsList(snap);
        Collections.sort(list, (a, b) -> Long.compare(b.getPublishedAt(), a.getPublishedAt()));
        if (callback != null) callback.onSuccess(list);
    }

    private List<News> toNewsList(QuerySnapshot snap) {
        List<News> list = new ArrayList<>();
        for (DocumentSnapshot doc : snap.getDocuments()) {
            News n = doc.toObject(News.class);
            if (n != null) {
                n.setId(doc.getId());
                list.add(n);
            }
        }
        return list;
    }
}
