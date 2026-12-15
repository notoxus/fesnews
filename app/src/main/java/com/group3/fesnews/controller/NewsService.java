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
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.News;
import com.group3.fesnews.model.RssSource;
import com.group3.fesnews.util.AsyncHelper;
import com.group3.fesnews.util.TextHelper;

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

    // RSS source
    private static final List<RssSource> RSS_SOURCES = Arrays.asList(
            new RssSource("VnExpress - Du lịch", "https://vnexpress.net/rss/du-lich.rss", false),
            new RssSource("Thanh Niên - Du lịch", "https://thanhnien.vn/rss/du-lich.rss", false),
            new RssSource("Thanh Niên - Tin tức Sự kiện Du lịch", "https://thanhnien.vn/rss/du-lich/tin-tuc-su-kien.rss", false),
            new RssSource("Thanh Niên - Khám phá Du lịch", "https://thanhnien.vn/rss/du-lich/kham-pha.rss", false),
            new RssSource("Thanh Niên - Văn hóa", "https://thanhnien.vn/rss/van-hoa.rss", true),
            new RssSource("Tuổi Trẻ - Văn hóa", "https://tuoitre.vn/rss/van-hoa.rss", true)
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
        queryByStatus(News.STATUS_PENDING, callback);
    }

    public void getApprovedNews(Callback<List<News>> callback) {
        queryByStatus(News.STATUS_APPROVED, callback);
    }

    public void getRejectedNews(Callback<List<News>> callback) {
        queryByStatus(News.STATUS_REJECTED, callback);
    }

    // Tìm trong các tin đã duyệt theo từ khóa và danh mục gợi ý từ RSS.
    public void searchApprovedNews(String keyword, CategoryEnum category, Callback<List<News>> callback) {
        db.collection(COLLECTION_NEWS)
                .whereEqualTo("status", News.STATUS_APPROVED)
                .get()
                .addOnSuccessListener(snap -> {
                    List<News> results = new ArrayList<>();
                    for (News news : toNewsList(snap)) {
                        if (matchesNews(news, keyword, category)) results.add(news);
                    }
                    deliverSortedNews(results, callback);
                })
                .addOnFailureListener(e -> AsyncHelper.notifyError(callback, e));
    }

    private boolean matchesNews(News news, String keyword, CategoryEnum category) {
        if (category != null) {
            if (news.getSuggestedCategory() == null) return false;
            try {
                if (CategoryEnum.valueOf(news.getSuggestedCategory()) != category) return false;
            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        if (TextHelper.isBlank(keyword)) return true;

        String title = TextHelper.normalize(news.getTitle());
        String searchable = title + " " + TextHelper.normalize(news.getSummary());
        return TextHelper.matchesSearchTerms(keyword, title, searchable);
    }

    public void getApprovedNewsByFestival(String fesId, Callback<List<News>> callback) {
        db.collection(COLLECTION_NEWS)
                .whereEqualTo("status", News.STATUS_APPROVED)
                .whereEqualTo("fesId", fesId)
                .get()
                .addOnSuccessListener(snap -> deliverSortedNews(toNewsList(snap), callback))
                .addOnFailureListener(e -> AsyncHelper.notifyError(callback, e));
    }

    public void approveNews(String newsId, String fesId, Callback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", News.STATUS_APPROVED);
        updates.put("fesId", fesId);
        updateNews(newsId, updates, callback);
    }

    public void rejectNews(String newsId, Callback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", News.STATUS_REJECTED);
        updateNews(newsId, updates, callback);
    }

    // Thu hồi duyệt: đưa tin về trạng thái chờ và bỏ liên kết lễ hội.
    public void unapproveNews(String newsId, Callback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", News.STATUS_PENDING);
        updates.put("fesId", "");
        updateNews(newsId, updates, callback);
    }

    public void deleteNews(String newsId, Callback<Void> callback) {
        AsyncHelper.bindVoidTask(db.collection(COLLECTION_NEWS).document(newsId).delete(), callback);
    }

    private void updateNews(String newsId, Map<String, Object> updates, Callback<Void> callback) {
        AsyncHelper.bindVoidTask(db.collection(COLLECTION_NEWS).document(newsId).update(updates), callback);
    }

    private void queryByStatus(String status, Callback<List<News>> callback) {
        db.collection(COLLECTION_NEWS)
                .whereEqualTo("status", status)
                .get()
                .addOnSuccessListener(snap -> deliverSortedNews(toNewsList(snap), callback))
                .addOnFailureListener(e -> AsyncHelper.notifyError(callback, e));
    }

    private void deliverSortedNews(List<News> list, Callback<List<News>> callback) {
        Collections.sort(list, (a, b) -> Long.compare(b.getPublishedAt(), a.getPublishedAt()));
        AsyncHelper.notifySuccess(callback, list);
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
