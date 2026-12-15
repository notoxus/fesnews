package com.group3.fesnews.view;

import android.annotation.SuppressLint;
import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.BookmarkService;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.controller.ImageLoader;
import com.group3.fesnews.controller.InvitationService;
import com.group3.fesnews.controller.MapApiHandler;
import com.group3.fesnews.controller.NewsListAdapter;
import com.group3.fesnews.controller.NewsService;
import com.group3.fesnews.controller.NotificationHelper;
import com.group3.fesnews.controller.NotificationService;
import com.group3.fesnews.controller.RecommendedFestivalAdapter;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.DatabaseClient;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.FesActivity;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.Invitation;
import com.group3.fesnews.model.News;
import com.group3.fesnews.model.Status;
import com.group3.fesnews.util.DateTimeHelper;
import com.group3.fesnews.util.FestivalHelper;
import com.group3.fesnews.util.TextHelper;
import com.group3.fesnews.util.UiHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class FestivalDetailActivity extends AppCompatActivity {
    public static final String EXTRA_FESTIVAL_ID = "extra_festival_id";
    private static final int ACTIVITY_PREVIEW_LIMIT = 5;
    private static final int NEWS_PREVIEW_LIMIT = 3;
    private static final int RELATED_PREVIEW_LIMIT = 6;

    public static void open(Context context, String fesId) {
        if (context == null || TextHelper.isBlank(fesId)) return;
        Intent intent = new Intent(context, FestivalDetailActivity.class);
        intent.putExtra(EXTRA_FESTIVAL_ID, fesId);
        context.startActivity(intent);
    }
    private final FesService fesService = new FesService(new FirebaseFesRepo());
    private final NotificationService notificationService = new NotificationService();
    private final BookmarkService bookmarkService = DatabaseClient.getBookmarkService();
    private final NewsService newsService = new NewsService();
    private final MapApiHandler mapApiHandler = new MapApiHandler();
    private final InvitationService invitationService = new InvitationService();
    private Festival currentFestival;

    private LinearLayout layoutActivities, layoutNews;
    private TextView tvActivitiesHeader, tvNewsHeader, tvRelatedHeader, tvActivitiesEmpty, tvMapHeader;
    private RecyclerView rvRelated;
    private MaterialButton btnBookmark, btnReminder, btnActivitiesMore, btnNewsMore, btnRelatedMore;
    private List<FesActivity> currentActivities = new ArrayList<>();
    private List<News> currentNews = new ArrayList<>();
    private List<Festival> currentRelated = new ArrayList<>();
    private boolean activitiesExpanded = false;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && currentFestival != null) {
                    toggleReminderAfterPermission();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_festival_detail);

        String fesId = getIntent().getStringExtra(EXTRA_FESTIVAL_ID);
        if (fesId == null && getIntent().getData() != null) {
            fesId = getIntent().getData().getLastPathSegment();
        }
        if (fesId == null) {
            finish();
            return;
        }
        final String festivalId = fesId;

        UiHelper.applySystemBarInsets(findViewById(android.R.id.content), false);

        ImageView ivBanner = findViewById(R.id.iv_detail_banner);
        TextView tvCat = findViewById(R.id.tv_detail_category);
        TextView tvTitle = findViewById(R.id.tv_detail_title);
        TextView tvLocation = findViewById(R.id.tv_detail_location);
        TextView tvDate = findViewById(R.id.tv_detail_date);
        TextView tvDesc = findViewById(R.id.tv_detail_description);
        FrameLayout mapPreview = findViewById(R.id.detail_map_preview);
        TextView tvMapPreviewHint = findViewById(R.id.tv_detail_map_preview_hint);
        View mapPreviewClick = findViewById(R.id.view_detail_map_preview_click);
        btnReminder = findViewById(R.id.btn_detail_reminder);
        MaterialButton btnMap = findViewById(R.id.btn_detail_map);
        MaterialButton btnInvite = findViewById(R.id.btn_detail_invite);
        MaterialButton btnShare = findViewById(R.id.btn_detail_share);
        btnBookmark = findViewById(R.id.btn_detail_bookmark);
        layoutActivities = findViewById(R.id.layout_detail_activities);
        layoutNews = findViewById(R.id.layout_detail_news);
        tvActivitiesHeader = findViewById(R.id.tv_detail_activities_header);
        tvNewsHeader = findViewById(R.id.tv_detail_news_header);
        tvRelatedHeader = findViewById(R.id.tv_detail_related_header);
        tvActivitiesEmpty = findViewById(R.id.tv_detail_activities_empty);
        tvMapHeader = findViewById(R.id.tv_detail_map_header);
        btnActivitiesMore = findViewById(R.id.btn_detail_activities_more);
        btnNewsMore = findViewById(R.id.btn_detail_news_more);
        btnRelatedMore = findViewById(R.id.btn_detail_related_more);
        rvRelated = findViewById(R.id.rv_detail_related);
        rvRelated.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        bookmarkService.whenCacheReady(() -> {
            if (!isFinishing() && currentFestival != null) refreshActionButtons();
        });

        Festival localFavorite = bookmarkService.getCachedFestival(currentUid(), festivalId);
        if (localFavorite != null) {
            currentFestival = localFavorite;
            ImageLoader.load(localFavorite.getImageUrl(), ivBanner);
            tvCat.setText(localFavorite.getCat() != null ? localFavorite.getCat().getDisplayName() : "Lễ hội");
            tvTitle.setText(localFavorite.getName());
            tvLocation.setText("📍 " + describeLocation(localFavorite));
            tvDate.setText(buildFestivalDateText(localFavorite));
            tvDesc.setText(localFavorite.getDescription());
            refreshActionButtons();
            bindActivities(localFavorite);
            bindMapLocationCard(localFavorite, mapPreview, tvMapPreviewHint);
        }

        fesService.getFestivalById(festivalId, new Callback<Festival>() {
            @SuppressLint("SetTextI18n")
            @Override
            public void onSuccess(Festival fes) {
                currentFestival = fes;
                bookmarkService.cacheFavorite(currentUid(), fes);
                ImageLoader.load(fes.getImageUrl(), ivBanner);
                tvCat.setText(fes.getCat() != null ? fes.getCat().getDisplayName() : "Lễ hội");
                tvTitle.setText(fes.getName());
                tvLocation.setText("📍 " + describeLocation(fes));
                tvDate.setText(buildFestivalDateText(fes));
                tvDesc.setText(fes.getDescription());

                refreshActionButtons();
                bindActivities(fes);
                bindMapLocationCard(fes, mapPreview, tvMapPreviewHint);
                loadRelatedNews(fes);
                loadRelatedFestivals(fes);
            }

            @Override
            public void onError(Exception e) {
                Festival cached = bookmarkService.getCachedFestival(currentUid(), festivalId);
                if (cached == null) {
                    Toast.makeText(FestivalDetailActivity.this, e.getMessage(), Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                currentFestival = cached;
                ImageLoader.load(cached.getImageUrl(), ivBanner);
                tvCat.setText(cached.getCat() != null ? cached.getCat().getDisplayName() : "Lễ hội");
                tvTitle.setText(cached.getName());
                tvLocation.setText("📍 " + describeLocation(cached));
                tvDate.setText(buildFestivalDateText(cached));
                tvDesc.setText(cached.getDescription());
                refreshActionButtons();
                bindActivities(cached);
                bindMapLocationCard(cached, mapPreview, tvMapPreviewHint);
            }
        });

        btnReminder.setOnClickListener(v -> {
            if (currentFestival == null || !requireLogin()) return;
            toggleReminder();
        });

        btnBookmark.setOnClickListener(v -> {
            if (currentFestival == null || !requireLogin()) return;
            bookmarkService.toggleBookmark(this, currentUid(), currentFestival);
            refreshActionButtons();
        });

        btnActivitiesMore.setOnClickListener(v -> {
            if (currentFestival == null) return;
            activitiesExpanded = !activitiesExpanded;
            btnActivitiesMore.setText(activitiesExpanded ? R.string.see_less : R.string.see_more);
            renderActivities(currentFestival);
        });

        btnNewsMore.setOnClickListener(v -> {
            if (currentFestival == null) return;
            Intent intent = new Intent(this, DetailListActivity.class);
            intent.putExtra(DetailListActivity.EXTRA_MODE, DetailListActivity.MODE_NEWS);
            intent.putExtra(DetailListActivity.EXTRA_TITLE, getString(R.string.detail_news));
            intent.putExtra(DetailListActivity.EXTRA_FES_ID, currentFestival.getId());
            startActivity(intent);
        });

        btnRelatedMore.setOnClickListener(v -> {
            if (currentFestival == null) return;
            Intent intent = new Intent(this, DetailListActivity.class);
            intent.putExtra(DetailListActivity.EXTRA_MODE, DetailListActivity.MODE_FESTIVALS);
            intent.putExtra(DetailListActivity.EXTRA_TITLE, getString(R.string.detail_related));
            intent.putExtra(DetailListActivity.EXTRA_EXCLUDE_ID, currentFestival.getId());
            if (currentFestival.getCat() != null) {
                intent.putExtra(DetailListActivity.EXTRA_CATEGORY, currentFestival.getCat().name());
            }
            String province = FestivalHelper.getProvince(currentFestival);
            if (!TextHelper.isBlank(province)) {
                intent.putExtra(DetailListActivity.EXTRA_PROVINCE, province);
            }
            startActivity(intent);
        });

        btnMap.setOnClickListener(v -> openMapDirections());
        mapPreviewClick.setOnClickListener(v -> openMapDirections());

        btnInvite.setOnClickListener(v -> {
            if (currentFestival == null) return;
            new AlertDialog.Builder(this)
                    .setTitle("Mời bạn tham gia")
                    .setItems(new String[]{"Chia sẻ liên kết", "Mời tài khoản Fesnews qua email"},
                            (dialog, which) -> {
                                if (which == 0) {
                                    shareFestivalInvitation(currentFestival);
                                } else if (requireLogin()) {
                                    showEmailInvitationDialog();
                                }
                            })
                    .show();
        });

        btnShare.setOnClickListener(v -> fesService.shareFestival(this, currentFestival));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentFestival != null) {
            refreshActionButtons();
            loadRelatedNews(currentFestival);
        }
    }

    private String currentUid() {
        return SessionManager.getInstance().getCurrentUidOrGuest();
    }

    private void refreshActionButtons() {
        if (currentFestival == null) return;
        String uid = currentUid();
        btnReminder.setText(notificationService.isJoined(this, uid, currentFestival.getId()) ? "Đã nhắc lịch" : "Nhắc lịch");
        btnBookmark.setText(bookmarkService.isBookmarked(uid, currentFestival.getId()) ? "★ Đã lưu" : "☆ Lưu yêu thích");
    }

    private String describeLocation(Festival fes) {
        if (fes.getLocation() == null) return FestivalHelper.DEFAULT_PROVINCE;
        String place = fes.getLocation().getGgPlace();
        String prov = FestivalHelper.getProvince(fes);
        if (!TextHelper.isBlank(place) && !TextHelper.isBlank(prov) && !place.contains(prov)) {
            return place + ", " + prov;
        }
        if (!TextHelper.isBlank(place)) return place;
        return TextHelper.trimOrDefault(prov, FestivalHelper.DEFAULT_PROVINCE);
    }

    private void showEmailInvitationDialog() {
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null || currentFestival == null) return;

        EditText edtEmail = new EditText(this);
        edtEmail.setHint("Email tài khoản Fesnews của bạn bè");
        edtEmail.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        new AlertDialog.Builder(this)
                .setTitle("Mời vào Fesnews")
                .setMessage("Lời mời sẽ xuất hiện trong mục Sự kiện của tài khoản dùng email này. Email không được gửi tự động.")
                .setView(edtEmail)
                .setPositiveButton("Tạo lời mời", (dialog, which) -> {
                    String email = UiHelper.textOf(edtEmail);
                    if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        Toast.makeText(this, "Email không hợp lệ!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (email.equalsIgnoreCase(user.getEmail())) {
                        Toast.makeText(this, "Bạn không thể tự mời chính mình!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Invitation invitation = new Invitation(
                            UUID.randomUUID().toString(),
                            currentFestival.getId(),
                            currentFestival.getName(),
                            currentFestival.getStartDate(),
                            user.getUid(),
                            user.getName(),
                            email,
                            Status.PENDING.name()
                    );
                    invitationService.sendInvitation(invitation, new Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            Toast.makeText(FestivalDetailActivity.this,
                                    "Lời mời đã được tạo trong Fesnews.", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(FestivalDetailActivity.this,
                                    "Không tạo được lời mời: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void shareFestivalInvitation(Festival festival) {
        String start = DateTimeHelper.formatDate(festival.getStartDate());
        String end = DateTimeHelper.formatDate(festival.getEndDate());
        Uri deepLink = new Uri.Builder()
                .scheme("fesnews")
                .authority("festival")
                .appendPath(festival.getId())
                .build();
        String message = "Mình muốn rủ bạn tham gia " + festival.getName() + "!\n"
                + "📍 " + describeLocation(festival) + "\n"
                + "📅 " + start + " - " + end + "\n\n"
                + "Mở lễ hội trong Fesnews: " + deepLink;

        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.putExtra(Intent.EXTRA_SUBJECT, "Mời bạn tham gia " + festival.getName());
        sendIntent.putExtra(Intent.EXTRA_TEXT, message);
        startActivity(Intent.createChooser(sendIntent, "Mời bạn qua"));
    }

    private String buildFestivalDateText(Festival fes) {
        long start = fes.getStartDate();
        long end = fes.getEndDate();
        if (start <= 0 || end <= 0) return "📅 " + getString(R.string.time);

        String range;
        if (DateTimeHelper.isSameDay(start, end)) {
            range = DateTimeHelper.formatDate(start);
        } else if (DateTimeHelper.isSameYear(start, end)) {
            range = DateTimeHelper.formatShortDate(start) + " – " + DateTimeHelper.formatDate(end);
        } else {
            range = DateTimeHelper.formatDate(start) + " – " + DateTimeHelper.formatDate(end);
        }

        long now = System.currentTimeMillis();
        String status;
        if (now < start) {
            status = getString(R.string.date_status_upcoming);
        } else if (now <= end) {
            status = getString(R.string.date_status_ongoing);
        } else {
            status = getString(R.string.date_status_ended);
        }
        return "📅 " + range + " · " + status;
    }

    private void bindMapLocationCard(Festival fes, FrameLayout preview, TextView hint) {
        boolean hasCoords = fes.getLocation() != null
                && !(fes.getLocation().getLatitude() == 0.0
                && fes.getLocation().getLongitude() == 0.0);
        FesActivity featured = featuredActivity();
        if (!hasCoords && featured == null) {
            preview.setVisibility(View.GONE);
            tvMapHeader.setVisibility(View.GONE);
            return;
        }

        preview.setVisibility(View.VISIBLE);
        tvMapHeader.setVisibility(View.VISIBLE);
        StringBuilder text = new StringBuilder();
        if (featured != null) {
            text.append("🎪 ").append(activityStatusLabel(featured)).append(": ")
                    .append(activityName(featured)).append('\n')
                    .append("📍 ").append(featured.getVenue().trim()).append('\n')
                    .append(getString(R.string.detail_map_activity_hint));
        } else {
            text.append("📍 ").append(describeLocation(fes)).append('\n')
                    .append(getString(R.string.detail_map_hint));
        }
        hint.setText(text.toString());
    }

    /** Chỉ đường tới địa điểm hoạt động đang diễn ra / gần nhất, fallback về vị trí lễ hội. */
    private void openMapDirections() {
        if (currentFestival == null) return;
        FesActivity featured = featuredActivity();
        if (featured != null) {
            mapApiHandler.openDirections(this, 0, 0, activityDirectionLabel(featured, currentFestival));
            return;
        }
        double lat = currentFestival.getLocation() != null
                ? currentFestival.getLocation().getLatitude() : 0;
        double lng = currentFestival.getLocation() != null
                ? currentFestival.getLocation().getLongitude() : 0;
        mapApiHandler.openDirections(this, lat, lng, currentFestival.getName());
    }

    /**
     * Hoạt động có địa điểm phù hợp để chỉ đường: ưu tiên hoạt động đang diễn ra,
     * sau đó là hoạt động gần nhất sắp tới, cuối cùng là hoạt động đã kết thúc gần nhất.
     */
    private FesActivity featuredActivity() {
        long now = System.currentTimeMillis();
        FesActivity ongoing = null, ended = null, upcoming = null;
        for (FesActivity act : currentActivities) {
            if (act == null || act.getVenue() == null || act.getVenue().trim().isEmpty()) continue;
            long start = act.getStartTime();
            if (start <= 0) continue;
            long end = act.getEndTime() > 0 ? act.getEndTime() : start;
            if (start <= now && now <= end) {
                if (ongoing == null || start > ongoing.getStartTime()) ongoing = act;
            } else if (end < now) {
                if (ended == null || end > endTimeOf(ended)) ended = act;
            } else if (upcoming == null || start < upcoming.getStartTime()) {
                upcoming = act;
            }
        }
        if (ongoing != null) return ongoing;
        if (upcoming != null) return upcoming;
        return ended;
    }

    private long endTimeOf(FesActivity act) {
        return act.getEndTime() > 0 ? act.getEndTime() : act.getStartTime();
    }

    private String activityName(FesActivity act) {
        return act.getName() == null || act.getName().trim().isEmpty()
                ? "Hoạt động" : act.getName().trim();
    }

    private String activityStatusLabel(FesActivity act) {
        long now = System.currentTimeMillis();
        if (now < act.getStartTime()) return getString(R.string.date_status_upcoming);
        if (now <= endTimeOf(act)) return getString(R.string.date_status_ongoing);
        return getString(R.string.date_status_ended);
    }

    private String activityDirectionLabel(FesActivity act, Festival fes) {
        String venue = act.getVenue().trim();
        String province = FestivalHelper.getProvince(fes);
        if (!TextHelper.isBlank(province)
                && !venue.toLowerCase(Locale.ROOT)
                .contains(province.trim().toLowerCase(Locale.ROOT))) {
            return venue + ", " + province.trim();
        }
        return venue;
    }

    // Timeline của lễ hội
    @SuppressLint("SetTextI18n")
    private void bindActivities(Festival fes) {
        currentActivities = new ArrayList<>();
        activitiesExpanded = false;
        for (FesActivity activity : fes.getActivities()) {
            if (activity != null) currentActivities.add(activity);
        }
        Collections.sort(currentActivities, (left, right) -> {
            long leftTime = left.getStartTime() > 0 ? left.getStartTime() : Long.MAX_VALUE;
            long rightTime = right.getStartTime() > 0 ? right.getStartTime() : Long.MAX_VALUE;
            int result = Long.compare(leftTime, rightTime);
            if (result != 0) return result;
            String leftName = left.getName() == null ? "" : left.getName();
            String rightName = right.getName() == null ? "" : right.getName();
            return leftName.compareToIgnoreCase(rightName);
        });

        tvActivitiesHeader.setVisibility(View.VISIBLE);
        tvActivitiesEmpty.setVisibility(currentActivities.isEmpty() ? View.VISIBLE : View.GONE);
        btnActivitiesMore.setVisibility(
                currentActivities.size() > ACTIVITY_PREVIEW_LIMIT ? View.VISIBLE : View.GONE);
        btnActivitiesMore.setText(activitiesExpanded ? R.string.see_less : R.string.see_more);
        renderActivities(fes);
    }

    @SuppressLint("SetTextI18n")
    private void renderActivities(Festival fes) {
        layoutActivities.removeAllViews();
        if (currentActivities.isEmpty()) return;

        int visibleCount = activitiesExpanded
                ? currentActivities.size()
                : Math.min(ACTIVITY_PREVIEW_LIMIT, currentActivities.size());
        LayoutInflater inflater = LayoutInflater.from(this);
        String lastDay = null;

        for (int i = 0; i < visibleCount; i++) {
            FesActivity act = currentActivities.get(i);
            String day = formatActivityDay(act, fes);
            if (!day.equals(lastDay)) {
                View dayView = inflater.inflate(R.layout.item_schedule_day, layoutActivities, false);
                ((TextView) dayView.findViewById(R.id.tv_schedule_day)).setText(day);
                layoutActivities.addView(dayView);
                lastDay = day;
            }

            View item = inflater.inflate(R.layout.item_fes_activity, layoutActivities, false);
            ((TextView) item.findViewById(R.id.tv_act_name)).setText(
                    act.getName() == null || act.getName().isEmpty()
                            ? "Hoạt động" : act.getName());

            TextView tvTime = item.findViewById(R.id.tv_act_time);
            tvTime.setText(formatActivityTime(act));

            TextView tvVenue = item.findViewById(R.id.tv_act_venue);
            TextView tvDirections = item.findViewById(R.id.tv_act_directions);
            String ownVenue = act.getVenue() != null ? act.getVenue().trim() : "";
            String venue = ownVenue.isEmpty() ? describeLocation(fes) : ownVenue;
            if (venue != null && !venue.isEmpty()) {
                tvVenue.setText("📍 " + venue);
            } else {
                tvVenue.setVisibility(View.GONE);
            }
            if (!ownVenue.isEmpty()) {
                tvDirections.setVisibility(View.VISIBLE);
                View.OnClickListener route = v -> mapApiHandler.openDirections(
                        this, 0, 0, activityDirectionLabel(act, fes));
                tvDirections.setOnClickListener(route);
                tvVenue.setOnClickListener(route);
            }

            TextView tvDesc = item.findViewById(R.id.tv_act_desc);
            if (act.getDescription() != null && !act.getDescription().isEmpty()) {
                tvDesc.setText(act.getDescription());
            } else {
                tvDesc.setVisibility(View.GONE);
            }
            layoutActivities.addView(item);
        }
    }

    private String formatActivityDay(FesActivity activity, Festival fes) {
        long time = activity.getStartTime() > 0 ? activity.getStartTime() : fes.getStartDate();
        if (time <= 0) return "Lịch trình";
        return DateTimeHelper.formatVietnameseDay(time);
    }

    private String formatActivityTime(FesActivity activity) {
        if (activity.getStartTime() <= 0) return "Chưa cập nhật giờ";
        if (activity.isAllDay()) return "Cả ngày";
        String start = DateTimeHelper.formatTime(activity.getStartTime());
        if (activity.getEndTime() > activity.getStartTime()) {
            return start + " – " + DateTimeHelper.formatTime(activity.getEndTime());
        }
        return start;
    }

    // Reload
    private void loadRelatedNews(Festival fes) {
        newsService.getApprovedNewsByFestival(fes.getId(), new Callback<List<News>>() {
            @SuppressLint("SetTextI18n")
            @Override
            public void onSuccess(List<News> list) {
                layoutNews.removeAllViews();
                currentNews = list != null ? new ArrayList<>(list) : new ArrayList<>();
                if (currentNews.isEmpty()) {
                    tvNewsHeader.setVisibility(View.GONE);
                    btnNewsMore.setVisibility(View.GONE);
                    return;
                }
                tvNewsHeader.setVisibility(View.VISIBLE);
                btnNewsMore.setVisibility(
                        currentNews.size() > NEWS_PREVIEW_LIMIT ? View.VISIBLE : View.GONE);

                int visibleCount = Math.min(NEWS_PREVIEW_LIMIT, currentNews.size());
                LayoutInflater inflater = LayoutInflater.from(FestivalDetailActivity.this);
                for (int i = 0; i < visibleCount; i++) {
                    View item = inflater.inflate(R.layout.item_news, layoutNews, false);
                    NewsListAdapter.bindItemView(item, currentNews.get(i),
                            news -> NewsWebViewActivity.open(FestivalDetailActivity.this, news));
                    layoutNews.addView(item);
                }
            }

            @Override
            public void onError(Exception e) {
                layoutNews.removeAllViews();
                currentNews = new ArrayList<>();
                tvNewsHeader.setVisibility(View.GONE);
                btnNewsMore.setVisibility(View.GONE);
            }
        });
    }

    private void loadRelatedFestivals(Festival fes) {
        fesService.getRelatedFestivals(fes, new Callback<List<Festival>>() {
            @Override
            public void onSuccess(List<Festival> list) {
                currentRelated = list != null ? new ArrayList<>(list) : new ArrayList<>();
                if (currentRelated.isEmpty()) {
                    tvRelatedHeader.setVisibility(View.GONE);
                    btnRelatedMore.setVisibility(View.GONE);
                    rvRelated.setAdapter(null);
                    return;
                }
                tvRelatedHeader.setVisibility(View.VISIBLE);
                // Trang danh sách tải toàn bộ lễ hội cùng danh mục/tỉnh nên có thể
                // nhiều hơn danh sách rút gọn ở đây.
                btnRelatedMore.setVisibility(View.VISIBLE);

                int visibleCount = Math.min(RELATED_PREVIEW_LIMIT, currentRelated.size());
                List<Festival> preview = new ArrayList<>(currentRelated.subList(0, visibleCount));
                rvRelated.setAdapter(new RecommendedFestivalAdapter(preview,
                        related -> open(FestivalDetailActivity.this, related.getId())));
            }

            @Override
            public void onError(Exception e) {
                currentRelated = new ArrayList<>();
                tvRelatedHeader.setVisibility(View.GONE);
                btnRelatedMore.setVisibility(View.GONE);
                rvRelated.setAdapter(null);
            }
        });
    }

    private boolean requireLogin() {
        if (SessionManager.getInstance().isLoggedIn()) {
            return true;
        }
        new AlertDialog.Builder(this)
                .setTitle("Yêu cầu đăng nhập")
                .setMessage("Vui lòng đăng nhập tài khoản để lưu lễ hội yêu thích, nhận nhắc lịch và mời bạn bè.")
                .setPositiveButton("Đăng nhập ngay", (d, w) ->
                        startActivity(new Intent(this, LoginActivity.class)))
                .setNegativeButton("Để sau", null)
                .show();
        return false;
    }

    private void toggleReminder() {
        String accountId = currentUid();
        String festivalId = currentFestival.getId();
        boolean alreadyEnabled = notificationService.isJoined(this, accountId, festivalId);
        if (!alreadyEnabled && !NotificationHelper.hasPostNotificationPermission(this)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        toggleReminderAfterPermission();
    }

    private void toggleReminderAfterPermission() {
        notificationService.toggleEventReminder(this, currentUid(), currentFestival.getId(),
                currentFestival.getName(), currentFestival.getStartDate());
        refreshActionButtons();
    }

}
