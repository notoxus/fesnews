package com.group3.fesnews.view;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.BookmarkService;
import com.group3.fesnews.controller.FeaturedFestivalAdapter;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.controller.NewsCardAdapter;
import com.group3.fesnews.controller.NewsService;
import com.group3.fesnews.controller.NotificationService;
import com.group3.fesnews.controller.RecommendedFestivalAdapter;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.DatabaseClient;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.group3.fesnews.model.News;
import com.group3.fesnews.model.Notification;

import java.util.List;

public class HomeFragment extends Fragment {
    private static final int HOME_NEWS_LIMIT = 8;

    private TextView tvHomeAvatar, tvHomeGreeting, tvNewsEmpty;
    private MaterialButton btnHeaderLogin;
    private ProgressBar progressHome;
    private RecyclerView rvRecommended, rvFeatured, rvApprovedNews;
    private ChipGroup chipGroupCategories;
    private FeaturedFestivalAdapter featuredAdapter;
    private final NewsService newsService = new NewsService();
    private final NotificationService notificationService = new NotificationService();
    private NewsCardAdapter newsAdapter;
    private View notifUnreadBadge;

    private final FesService fesService = new FesService(new FirebaseFesRepo());
    private final BookmarkService bookmarkService = DatabaseClient.getBookmarkService();
    private List<Festival> allFestivals = new java.util.ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        tvHomeAvatar = view.findViewById(R.id.tv_home_avatar);
        tvHomeGreeting = view.findViewById(R.id.tv_home_greeting);
        btnHeaderLogin = view.findViewById(R.id.btn_header_login);
        progressHome = view.findViewById(R.id.progress_home);
        rvRecommended = view.findViewById(R.id.rv_recommended_festivals);
        rvFeatured = view.findViewById(R.id.rv_featured_festivals);
        rvApprovedNews = view.findViewById(R.id.rv_home_approved_news);
        tvNewsEmpty = view.findViewById(R.id.tv_home_news_empty);
        chipGroupCategories = view.findViewById(R.id.chip_group_home_categories);
        notifUnreadBadge = view.findViewById(R.id.view_home_notif_unread);

        rvRecommended.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rvFeatured.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvApprovedNews.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        newsAdapter = new NewsCardAdapter();
        newsAdapter.setOnNewsClickListener(news -> {
            Intent intent = new Intent(requireContext(), NewsWebViewActivity.class);
            intent.putExtra(NewsWebViewActivity.EXTRA_URL, news.getArticleUrl());
            intent.putExtra(NewsWebViewActivity.EXTRA_TITLE, news.getTitle());
            startActivity(intent);
        });
        rvApprovedNews.setAdapter(newsAdapter);

        view.findViewById(R.id.btn_home_search).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(R.id.search);
            }
        });

        view.findViewById(R.id.btn_home_notification).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), NotificationsActivity.class)));

        setupCategoryChips();
        loadFestivals(null);
        return view;
    }

    @SuppressLint("NotifyDataSetChanged")
    @Override
    public void onResume() {
        super.onResume();
        updateHeaderAuthState();
        if (!allFestivals.isEmpty()) bindRecommended();
        if (featuredAdapter != null) featuredAdapter.notifyDataSetChanged();
        loadApprovedNews();
        updateNotificationBadge();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            updateHeaderAuthState();
            loadApprovedNews();
            updateNotificationBadge();
        }
    }

    private void updateNotificationBadge() {
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            if (notifUnreadBadge != null) notifUnreadBadge.setVisibility(View.GONE);
            return;
        }
        notificationService.getNotifications(user.getUid(), new Callback<List<Notification>>() {
            @Override
            public void onSuccess(List<Notification> list) {
                if (!isAdded() || notifUnreadBadge == null) return;
                boolean unread = false;
                if (list != null) {
                    for (Notification item : list) {
                        if (!item.isRead()) {
                            unread = true;
                            break;
                        }
                    }
                }
                notifUnreadBadge.setVisibility(unread ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(Exception e) {
                if (isAdded() && notifUnreadBadge != null) notifUnreadBadge.setVisibility(View.GONE);
            }
        });
    }

    private void loadApprovedNews() {
        newsService.getApprovedNews(new Callback<List<News>>() {
            @Override
            public void onSuccess(List<News> news) {
                if (!isAdded()) return;
                List<News> latest = news == null ? java.util.Collections.emptyList()
                        : news.subList(0, Math.min(HOME_NEWS_LIMIT, news.size()));
                newsAdapter.setData(latest);
                tvNewsEmpty.setVisibility(latest.isEmpty() ? View.VISIBLE : View.GONE);
                if (latest.isEmpty()) tvNewsEmpty.setText("Chưa có tin đã duyệt.");
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                newsAdapter.setData(java.util.Collections.emptyList());
                tvNewsEmpty.setText("Không tải được tin đã duyệt.");
                tvNewsEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    @SuppressLint("SetTextI18n")
    private void updateHeaderAuthState() {
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            btnHeaderLogin.setVisibility(View.VISIBLE);
            tvHomeGreeting.setText("Xin chào GUEST 👋");
            tvHomeAvatar.setText("GU");
            btnHeaderLogin.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), LoginActivity.class))
            );
        } else {
            btnHeaderLogin.setVisibility(View.GONE);
            tvHomeGreeting.setText("Xin chào, " + user.getName() + " 👋");
            String initials = user.getName() != null && !user.getName().isEmpty()
                    ? user.getName().substring(0, 1).toUpperCase() : "US";
            tvHomeAvatar.setText(initials);
        }
    }

    private void setupCategoryChips() {
        Chip allChip = new Chip(requireContext());
        allChip.setText("Tất cả");
        allChip.setCheckable(true);
        allChip.setChecked(true);
        allChip.setOnClickListener(v -> loadFestivals(null));
        chipGroupCategories.addView(allChip);

        for (CategoryEnum cat : CategoryEnum.values()) {
            Chip chip = new Chip(requireContext());
            chip.setText(cat.getDisplayName());
            chip.setCheckable(true);
            chip.setOnClickListener(v -> loadFestivals(cat));
            chipGroupCategories.addView(chip);
        }
    }

    private void loadFestivals(@Nullable CategoryEnum category) {
        progressHome.setVisibility(View.VISIBLE);
        FilterCriteria crit = new FilterCriteria.Builder().setCategory(category).build();
        fesService.getFestivals(crit, new Callback<List<Festival>>() {
            @Override
            public void onSuccess(List<Festival> result) {
                if (!isAdded()) return;
                progressHome.setVisibility(View.GONE);
                allFestivals = result;
                bindRecommended();
                featuredAdapter = new FeaturedFestivalAdapter(result, bookmarkService, HomeFragment.this::openDetail);
                rvFeatured.setAdapter(featuredAdapter);
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                progressHome.setVisibility(View.GONE);
                Toast.makeText(requireContext(), "ERROR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Recommend for u
    private void bindRecommended() {
        rvRecommended.setAdapter(new RecommendedFestivalAdapter(
                buildRecommendations(allFestivals), this::openDetail));
    }

    // Gợi ý dựa trên chủ đề người dùng đã chọn khi tạo tài khoản.
    // Bỏ lễ hội đã kết thúc; nếu chưa có chủ đề phù hợp thì fallback toàn bộ lễ hội sắp diễn ra.
    private List<Festival> buildRecommendations(List<Festival> source) {
        long now = System.currentTimeMillis();
        Account user = SessionManager.getInstance().getCurrentUser();
        List<CategoryEnum> interests = user != null ? user.getInterestedCat() : null;
        boolean hasInterests = interests != null && !interests.isEmpty();

        List<Festival> upcoming = new java.util.ArrayList<>();
        for (Festival f : source) {
            if (f.getEndDate() >= now) upcoming.add(f);
        }

        List<Festival> list = upcoming;
        if (hasInterests) {
            List<Festival> matching = new java.util.ArrayList<>();
            for (Festival f : upcoming) {
                if (f.getCat() != null && interests.contains(f.getCat())) matching.add(f);
            }
            if (!matching.isEmpty()) list = matching;
        }

        list.sort((a, b) -> Long.compare(a.getStartDate(), b.getStartDate()));
        return list.size() > 6 ? new java.util.ArrayList<>(list.subList(0, 6)) : list;
    }

    private void openDetail(Festival fes) {
        Intent intent = new Intent(requireContext(), FestivalDetailActivity.class);
        intent.putExtra(FestivalDetailActivity.EXTRA_FESTIVAL_ID, fes.getId());
        startActivity(intent);
    }
}
