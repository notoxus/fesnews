package com.group3.fesnews.view;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.AdminFestivalAdapter;
import com.group3.fesnews.controller.AdminNewsAdapter;
import com.group3.fesnews.controller.BookmarkService;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.controller.NewsService;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.DatabaseClient;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.model.Address;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.FesActivity;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.group3.fesnews.model.Location;
import com.group3.fesnews.model.News;
import com.group3.fesnews.util.DateTimeHelper;
import com.group3.fesnews.util.FestivalHelper;
import com.group3.fesnews.util.TextHelper;
import com.group3.fesnews.util.UiHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class AdminFragment extends Fragment {
    private static final String[] SECTION_LABELS = {
            "Quản lý tin tức", "Quản lý lễ hội", "Thống kê"
    };

    private final FesService fesService = new FesService(new FirebaseFesRepo());
    private final NewsService newsService = new NewsService();
    private final BookmarkService bookmarkService = DatabaseClient.getBookmarkService();

    private TextView tvStatTotal, tvStatPending, tvStatLikes, tvAnalytics;
    private TextView tvNewsEmpty, tvNewsCount, tvFestivalsEmpty;
    private RecyclerView rvAdminNews, rvFestivals;
    private View sectionNews, sectionFestivals, sectionStats;
    private EditText edtFestivalSearch;
    private MaterialAutoCompleteTextView edtSection;

    private final List<Festival> festivals = new ArrayList<>();
    private final List<Festival> filteredFestivals = new ArrayList<>();
    private final List<News> newsItems = new ArrayList<>();
    private AdminFestivalAdapter festivalAdapter;
    private AdminNewsAdapter newsAdapter;
    private String newsStatus = News.STATUS_PENDING;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin, container, false);

        tvStatTotal = view.findViewById(R.id.tv_stat_total_festivals);
        tvStatPending = view.findViewById(R.id.tv_stat_pending_news);
        tvStatLikes = view.findViewById(R.id.tv_stat_total_likes);
        tvAnalytics = view.findViewById(R.id.tv_admin_analytics_summary);
        tvNewsEmpty = view.findViewById(R.id.tv_admin_news_empty);
        tvNewsCount = view.findViewById(R.id.tv_admin_news_count);
        tvFestivalsEmpty = view.findViewById(R.id.tv_admin_festivals_empty);
        rvAdminNews = view.findViewById(R.id.rv_admin_news);
        rvFestivals = view.findViewById(R.id.rv_admin_festivals);
        sectionNews = view.findViewById(R.id.section_admin_news);
        sectionFestivals = view.findViewById(R.id.section_admin_festivals);
        sectionStats = view.findViewById(R.id.section_admin_stats);
        edtFestivalSearch = view.findViewById(R.id.edt_admin_festival_search);
        edtSection = view.findViewById(R.id.edt_admin_section);

        setupRecyclerViews();
        setupSectionDropdown();
        setupNewsStatusChips(view);
        setupFestivalSearch();

        view.findViewById(R.id.btn_admin_sync_rss).setOnClickListener(v -> syncRss());
        view.findViewById(R.id.btn_add_new_festival).setOnClickListener(v -> showFestivalDialog(null));
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!SessionManager.getInstance().isAdmin()) return;
        loadFestivals();
        loadNewsByStatus();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && SessionManager.getInstance().isAdmin()) {
            loadFestivals();
            loadNewsByStatus();
        }
    }

    private void setupRecyclerViews() {
        rvAdminNews.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvFestivals.setLayoutManager(new LinearLayoutManager(requireContext()));

        newsAdapter = new AdminNewsAdapter(newsItems, new AdminNewsAdapter.Listener() {
            @Override
            public void onOpen(News news) {
                openArticle(news);
            }

            @Override
            public void onApprove(News news) {
                chooseFestivalAndApprove(news);
            }

            @Override
            public void onUnapprove(News news) {
                confirmUnapprove(news);
            }

            @Override
            public void onReject(News news) {
                newsService.rejectNews(news.getId(), simpleResult(getString(R.string.news_rejected_done)));
            }

            @Override
            public void onDelete(News news) {
                confirmDeleteNews(news);
            }
        });
        rvAdminNews.setAdapter(newsAdapter);

        festivalAdapter = new AdminFestivalAdapter(filteredFestivals, new AdminFestivalAdapter.Listener() {
            @Override
            public void onEdit(Festival festival) {
                showFestivalDialog(festival);
            }

            @Override
            public void onDelete(Festival festival) {
                confirmDelete(festival);
            }
        });
        rvFestivals.setAdapter(festivalAdapter);
    }

    private void setupSectionDropdown() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_list_item_1, SECTION_LABELS);
        edtSection.setAdapter(adapter);
        edtSection.setText(SECTION_LABELS[0], false);
        edtSection.setOnItemClickListener((parent, view, position, id) -> switchSection(position));
    }

    private void switchSection(int position) {
        sectionNews.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
        sectionFestivals.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
        sectionStats.setVisibility(position == 2 ? View.VISIBLE : View.GONE);
        if (position == 1) applyFestivalFilter();
    }

    private void setupNewsStatusChips(View view) {
        ChipGroup chips = view.findViewById(R.id.chip_group_news_status);
        chips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_news_approved) newsStatus = News.STATUS_APPROVED;
            else if (id == R.id.chip_news_rejected) newsStatus = News.STATUS_REJECTED;
            else newsStatus = News.STATUS_PENDING;
            loadNewsByStatus();
        });
    }

    private void setupFestivalSearch() {
        edtFestivalSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFestivalFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    // RSS moderation
    private void syncRss() {
        Toast.makeText(requireContext(), "Đang thu thập tin từ RSS...", Toast.LENGTH_SHORT).show();
        newsService.syncRssNews(new Callback<List<News>>() {
            @Override
            public void onSuccess(List<News> added) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Đã thêm " + added.size() + " tin mới", Toast.LENGTH_SHORT).show();
                loadNewsByStatus();
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi đồng bộ RSS: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadNewsByStatus() {
        Callback<List<News>> callback = new Callback<List<News>>() {
            @Override
            public void onSuccess(List<News> list) {
                if (!isAdded()) return;
                if (News.STATUS_PENDING.equals(newsStatus) && list != null) {
                    tvStatPending.setText(String.valueOf(list.size()));
                }
                bindNews(list);
            }

            @Override
            public void onError(Exception e) {
                showNewsError(e);
            }
        };
        if (News.STATUS_APPROVED.equals(newsStatus)) {
            newsService.getApprovedNews(callback);
        } else if (News.STATUS_REJECTED.equals(newsStatus)) {
            newsService.getRejectedNews(callback);
        } else {
            newsService.getPendingNews(callback);
        }
    }

    private void bindNews(List<News> list) {
        if (!isAdded()) return;
        newsItems.clear();
        if (list != null) newsItems.addAll(list);
        newsAdapter.notifyDataSetChanged();
        tvNewsCount.setText(getString(R.string.news_count_format, newsItems.size()));
        tvNewsEmpty.setVisibility(newsItems.isEmpty() ? View.VISIBLE : View.GONE);
        if (newsItems.isEmpty()) {
            if (News.STATUS_APPROVED.equals(newsStatus)) {
                tvNewsEmpty.setText(R.string.news_empty_approved);
            } else if (News.STATUS_REJECTED.equals(newsStatus)) {
                tvNewsEmpty.setText(R.string.news_empty_rejected);
            } else {
                tvNewsEmpty.setText(R.string.news_empty_pending);
            }
        }
    }

    private void showNewsError(Exception e) {
        if (!isAdded()) return;
        Toast.makeText(requireContext(), "Lỗi tải tin: " + e.getMessage(), Toast.LENGTH_SHORT).show();
    }

    private void openArticle(News news) {
        NewsWebViewActivity.open(requireContext(), news);
    }

    // Khi duyệt tin, Admin phải gắn tin với một lễ hội để tin hiện trong trang chi tiết lễ hội.
    private void chooseFestivalAndApprove(News news) {
        if (!festivals.isEmpty()) {
            showApprovalFestivalDialog(news, festivals);
            return;
        }
        fesService.getFestivals(new FilterCriteria.Builder().build(), new Callback<List<Festival>>() {
            @Override
            public void onSuccess(List<Festival> result) {
                if (!isAdded()) return;
                if (result == null || result.isEmpty()) {
                    Toast.makeText(requireContext(),
                            "Chưa có lễ hội để gắn tin. Hãy thêm lễ hội trước.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                showApprovalFestivalDialog(news, result);
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi tải lễ hội: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showApprovalFestivalDialog(News news, List<Festival> festivalList) {
        String[] names = new String[festivalList.size()];
        int preselect = -1;
        for (int i = 0; i < festivalList.size(); i++) {
            Festival fes = festivalList.get(i);
            names[i] = fes.getName();
            if (preselect < 0 && news.getSuggestedCategory() != null
                    && fes.getCat() != null
                    && news.getSuggestedCategory().equals(fes.getCat().name())) {
                preselect = i;
            }
        }

        final int[] selected = {preselect};
        new AlertDialog.Builder(requireContext())
                .setTitle("Gắn tin với lễ hội")
                .setSingleChoiceItems(names, preselect, (dialog, which) -> selected[0] = which)
                .setPositiveButton("Duyệt", (dialog, which) -> {
                    if (selected[0] < 0 || selected[0] >= festivalList.size()) {
                        Toast.makeText(requireContext(), "Vui lòng chọn lễ hội liên quan!",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Festival fes = festivalList.get(selected[0]);
                    newsService.approveNews(news.getId(), fes.getId(),
                            simpleResult("Đã duyệt tin cho " + fes.getName()));
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmUnapprove(News news) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.revoke_news_title)
                .setMessage(R.string.revoke_news_message)
                .setPositiveButton(R.string.revoke_approval, (d, w) ->
                        newsService.unapproveNews(news.getId(),
                                simpleResult(getString(R.string.news_revoked))))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmDeleteNews(News news) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete_news_title)
                .setMessage(R.string.delete_news_message)
                .setPositiveButton(R.string.delete, (d, w) ->
                        newsService.deleteNews(news.getId(),
                                simpleResult(getString(R.string.news_deleted))))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private Callback<Void> simpleResult(String okMessage) {
        return new Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), okMessage, Toast.LENGTH_SHORT).show();
                loadNewsByStatus();
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "ERROR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };
    }

    // Festival CRUD
    private void loadFestivals() {
        fesService.getFestivals(new FilterCriteria.Builder().build(), new Callback<List<Festival>>() {
            @Override
            public void onSuccess(List<Festival> result) {
                if (!isAdded()) return;
                festivals.clear();
                festivals.addAll(result);
                tvStatTotal.setText(String.valueOf(result.size()));
                tvStatLikes.setText(String.valueOf(bookmarkService.getTotalBookmarks()));
                applyFestivalFilter();
                bindAnalytics(result);
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "ERROR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyFestivalFilter() {
        if (edtFestivalSearch == null) return;
        String query = TextHelper.normalize(edtFestivalSearch.getText().toString());
        filteredFestivals.clear();
        for (Festival festival : festivals) {
            if (query.isEmpty()
                    || TextHelper.normalize(festival.getName()).contains(query)
                    || TextHelper.normalize(FestivalHelper.getProvinceOrDefault(festival, "")).contains(query)) {
                filteredFestivals.add(festival);
            }
        }
        festivalAdapter.notifyDataSetChanged();
        tvFestivalsEmpty.setVisibility(filteredFestivals.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void bindAnalytics(List<Festival> list) {
        Map<CategoryEnum, Integer> byCat = new EnumMap<>(CategoryEnum.class);
        int ongoing = 0, upcoming = 0;
        for (Festival f : list) {
            if (f.getCat() != null) {
                byCat.compute(f.getCat(), (k, cur) -> cur == null ? 1 : cur + 1);
            }
            if (f.isGoingOn()) ongoing++;
            if (f.isUpComing()) upcoming++;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Tổng số lễ hội: ").append(list.size()).append('\n');
        sb.append("Đang diễn ra: ").append(ongoing).append("  ·  Sắp diễn ra: ").append(upcoming).append("\n\n");
        sb.append("Theo danh mục:\n");
        for (CategoryEnum c : CategoryEnum.values()) {
            sb.append("• ").append(c.getDisplayName()).append(": ")
                    .append(byCat.get(c) == null ? 0 : byCat.get(c)).append('\n');
        }
        tvAnalytics.setText(sb.toString().trim());
    }

    private void confirmDelete(Festival fes) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Xóa lễ hội")
                .setMessage("Bạn chắc chắn muốn xóa \"" + fes.getName() + "\"?")
                .setPositiveButton("Xóa", (d, w) -> fesService.deleteFestival(fes.getId(), new Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Đã xóa lễ hội", Toast.LENGTH_SHORT).show();
                        loadFestivals();
                    }

                    @Override
                    public void onError(Exception e) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "ERROR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }))
                .setNegativeButton("Hủy", null)
                .show();
    }

    // Add / edit festival
    private void showFestivalDialog(@Nullable Festival existing) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_modify_festival, null);
        EditText edtName = form.findViewById(R.id.edt_fes_name);
        Spinner spCat = form.findViewById(R.id.spinner_fes_category);
        EditText edtProvince = form.findViewById(R.id.edt_fes_province);
        EditText edtPlace = form.findViewById(R.id.edt_fes_place);
        EditText edtLat = form.findViewById(R.id.edt_fes_lat);
        EditText edtLng = form.findViewById(R.id.edt_fes_lng);
        EditText edtStart = form.findViewById(R.id.edt_fes_start_date);
        EditText edtEnd = form.findViewById(R.id.edt_fes_end_date);
        EditText edtImage = form.findViewById(R.id.edt_fes_image_url);
        EditText edtDesc = form.findViewById(R.id.edt_fes_description);
        EditText edtActs = form.findViewById(R.id.edt_fes_activities);

        CategoryEnum[] cats = CategoryEnum.values();
        String[] catNames = new String[cats.length];
        for (int i = 0; i < cats.length; i++) catNames[i] = cats[i].getDisplayName();
        spCat.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, catNames));

        final long[] startMillis = {0};
        final long[] endMillis = {0};

        if (existing != null) {
            edtName.setText(existing.getName());
            if (existing.getCat() != null) spCat.setSelection(existing.getCat().ordinal());
            edtImage.setText(existing.getImageUrl());
            edtDesc.setText(existing.getDescription());
            startMillis[0] = existing.getStartDate();
            endMillis[0] = existing.getEndDate();
            edtStart.setText(DateTimeHelper.formatDate(startMillis[0]));
            edtEnd.setText(DateTimeHelper.formatDate(endMillis[0]));
            Location loc = existing.getLocation();
            if (loc != null) {
                edtPlace.setText(loc.getGgPlace());
                edtLat.setText(String.valueOf(loc.getLatitude()));
                edtLng.setText(String.valueOf(loc.getLongitude()));
                if (loc.getAddress() != null) edtProvince.setText(loc.getAddress().getProvince());
            }
            StringBuilder sb = new StringBuilder();
            for (FesActivity a : existing.getActivities()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(formatActivityLine(a, existing.getStartDate()));
            }
            edtActs.setText(sb.toString());
        }

        edtStart.setOnClickListener(v -> pickDate(startMillis, edtStart, false));
        edtEnd.setOnClickListener(v -> pickDate(endMillis, edtEnd, true));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Thêm lễ hội mới" : "Chỉnh sửa lễ hội")
                .setView(form)
                .setPositiveButton("Lưu", null)
                .setNegativeButton("Hủy", null)
                .create();
        dialog.show();

        // Ghi đè nút Lưu để dialog không tự đóng khi dữ liệu chưa hợp lệ
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = UiHelper.textOf(edtName);
            String province = UiHelper.textOf(edtProvince);
            if (name.isEmpty()) {
                edtName.setError("Vui lòng nhập tên lễ hội");
                return;
            }
            if (province.isEmpty()) {
                edtProvince.setError("Vui lòng nhập tỉnh/thành phố");
                return;
            }
            if (startMillis[0] == 0 || endMillis[0] == 0) {
                Toast.makeText(requireContext(), "Vui lòng chọn ngày bắt đầu và kết thúc!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (startMillis[0] > endMillis[0]) {
                Toast.makeText(requireContext(), "Ngày bắt đầu phải nhỏ hơn hoặc bằng ngày kết thúc!", Toast.LENGTH_SHORT).show();
                return;
            }
            double lat = parseDouble(edtLat.getText().toString());
            double lng = parseDouble(edtLng.getText().toString());
            if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
                Toast.makeText(requireContext(), "Tọa độ không hợp lệ!", Toast.LENGTH_SHORT).show();
                return;
            }

            Festival fes = existing != null ? existing : new Festival();
            fes.setName(name);
            fes.setCat(cats[spCat.getSelectedItemPosition()]);
            fes.setDescription(UiHelper.textOf(edtDesc));
            fes.setImageUrl(UiHelper.textOf(edtImage));
            fes.setStartDate(startMillis[0]);
            fes.setEndDate(endMillis[0]);

            Location loc = fes.getLocation() != null ? fes.getLocation() : new Location();
            Address addr = loc.getAddress() != null ? loc.getAddress() : new Address("", "", "", "", "");
            addr.setProvince(province);
            String place = UiHelper.textOf(edtPlace);
            loc.setGgPlace(place.isEmpty() ? name : place);
            loc.setLatitude(lat);
            loc.setLongitude(lng);
            loc.setAddress(addr);
            fes.setLocation(loc);
            fes.setActivities(parseActivities(edtActs.getText().toString(), startMillis[0], endMillis[0], existing));

            Callback<Void> cb = new Callback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Đã lưu lễ hội", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    loadFestivals();
                }

                @Override
                public void onError(Exception e) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "ERROR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            };
            if (existing == null) fesService.addFestival(fes, cb);
            else fesService.updateFestival(fes, cb);
        });
    }

    private void pickDate(long[] holder, EditText target, boolean endOfDay) {
        Calendar cal = Calendar.getInstance();
        if (holder[0] > 0) cal.setTimeInMillis(holder[0]);
        new DatePickerDialog(requireContext(), (view, y, m, d) -> {
            Calendar c = Calendar.getInstance();
            if (endOfDay) c.set(y, m, d, 23, 59, 59);
            else c.set(y, m, d, 0, 0, 0);
            c.set(Calendar.MILLISECOND, 0);
            holder[0] = c.getTimeInMillis();
            target.setText(DateTimeHelper.formatDate(holder[0]));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return 0.0;
        }
    }

    private List<FesActivity> parseActivities(String raw, long festivalStart, long festivalEnd,
                                              @Nullable Festival old) {
        List<FesActivity> list = new ArrayList<>();
        for (String line : raw.split("\\n")) {
            String text = line.trim();
            if (text.isEmpty()) continue;

            String[] parts = text.split("\\|", -1);
            String name = parts[0].trim();
            if (name.isEmpty()) continue;

            // Định dạng cũ "Tên | Mô tả" vẫn được chấp nhận.
            boolean structured = parts.length > 1 && isActivityDate(parts[1]);
            String venue = "";
            String desc;
            long startTime;
            long endTime;

            if (structured) {
                long dayStart = parseActivityDay(parts[1], festivalStart);
                startTime = parseActivityTime(dayStart, parts.length > 2 ? parts[2] : "");
                endTime = parseActivityTime(dayStart, parts.length > 3 ? parts[3] : "");
                venue = parts.length > 4 ? parts[4].trim() : "";
                desc = parts.length > 5 ? parts[5].trim() : "";
                if (startTime <= 0) startTime = dayStart;
                if (endTime <= 0) endTime = DateTimeHelper.endOfDay(dayStart);
                else if (endTime < startTime) endTime += 24L * 60 * 60 * 1000;
            } else {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < parts.length; i++) {
                    String value = parts[i].trim();
                    if (value.isEmpty()) continue;
                    if (sb.length() > 0) sb.append(" | ");
                    sb.append(value);
                }
                desc = sb.toString();
                startTime = festivalStart;
                endTime = festivalEnd;
            }

            FesActivity act = null;
            if (old != null) {
                for (FesActivity a : old.getActivities()) {
                    if (name.equalsIgnoreCase(a.getName())) {
                        act = a;
                        break;
                    }
                }
            }
            if (act == null) {
                act = new FesActivity(UUID.randomUUID().toString(), name, desc, venue,
                        startTime, endTime);
            } else {
                act.setDescription(desc);
                if (structured) {
                    act.setVenue(venue);
                    act.setStartTime(startTime);
                    act.setEndTime(endTime);
                }
            }
            list.add(act);
        }
        return list;
    }

    private boolean isActivityDate(String value) {
        if (value == null) return false;
        return value.trim().matches("\\d{1,2}[/-]\\d{1,2}([/-]\\d{4})?");
    }

    private long parseActivityDay(String value, long fallback) {
        long fallbackDay = DateTimeHelper.startOfDay(fallback > 0 ? fallback : System.currentTimeMillis());
        if (value == null || value.trim().isEmpty()) return fallbackDay;

        String[] parts = value.trim().replace('-', '/').split("/");
        try {
            int day = Integer.parseInt(parts[0]);
            int month = Integer.parseInt(parts[1]);
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(fallbackDay);
            int year = parts.length > 2 ? Integer.parseInt(parts[2]) : cal.get(Calendar.YEAR);
            cal.set(year, month - 1, day, 0, 0, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        } catch (Exception e) {
            return fallbackDay;
        }
    }

    /** Trả về millis của giờ trong ngày, hoặc -1 nếu bỏ trống/không hợp lệ. */
    private long parseActivityTime(long dayStart, String value) {
        if (value == null) return -1;
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) return -1;
        normalized = normalized.replaceAll("\\s+", "")
                .replace('h', ':')
                .replace('g', ':')
                .replace('.', ':');
        if (normalized.endsWith(":")) normalized += "00";

        String[] parts = normalized.split(":");
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return -1;
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(dayStart);
            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        } catch (Exception e) {
            return -1;
        }
    }

    private String formatActivityLine(FesActivity activity, long festivalStart) {
        long start = activity.getStartTime() > 0 ? activity.getStartTime() : festivalStart;
        List<String> fields = new ArrayList<>();
        fields.add(activity.getName() == null ? "" : activity.getName());
        fields.add(DateTimeHelper.formatDate(start));
        if (!activity.isAllDay() && activity.getStartTime() > 0) {
            fields.add(DateTimeHelper.formatTime(activity.getStartTime()));
        } else {
            fields.add("");
        }
        if (!activity.isAllDay() && activity.getEndTime() > activity.getStartTime()) {
            fields.add(DateTimeHelper.formatTime(activity.getEndTime()));
        } else {
            fields.add("");
        }
        fields.add(activity.getVenue() == null ? "" : activity.getVenue());
        fields.add(activity.getDescription() == null ? "" : activity.getDescription());

        while (fields.size() > 2 && fields.get(fields.size() - 1).trim().isEmpty()) {
            fields.remove(fields.size() - 1);
        }

        StringBuilder sb = new StringBuilder();
        for (String field : fields) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append(field);
        }
        return sb.toString();
    }
}
