package com.group3.fesnews.view;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.MaterialDatePicker;

import com.group3.fesnews.R;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.FesActivity;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.text.SimpleDateFormat;
import android.content.Intent;

public class SearchFragment extends Fragment {

    private EditText edtSearchKeyword;
    private EditText edtSearchProvince;
    private ImageButton btnSearch;
    private MaterialButton btnDateRange;
    private MaterialButton btnClearFilters;
    private MaterialButton btnShowAllFestivals;

    private ChipGroup chipGroupCategories;
    private ChipGroup chipGroupSuggestions;

    private View layoutSearchHome;
    private View layoutSearchResults;

    private TextView tvSearchOverview;
    private TextView tvSearchResultTitle;
    private TextView tvSearchSummary;
    private TextView tvSearchEmpty;

    private ProgressBar progressSearch;

    private RecyclerView rvSearchResults;
    private RecyclerView rvFeaturedActivities;

    private FesService fesService;

    private FestivalSearchAdapter festivalAdapter;
    private FesActivityAdapter activityAdapter;
    private final List<Festival> currentFestivalResults = new ArrayList<>();
    private boolean showAllFestivals;
    private boolean suppressCategorySearch;
    private int activeSearchRequest;

    private CategoryEnum selectedCategory = null;
    private long selectedStartDate = 0L;
    private long selectedEndDate = Long.MAX_VALUE;

    private static final int FEATURED_LIMIT = 5;
    private static final int SEARCH_PREVIEW_COUNT = 3;

    public SearchFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        fesService = new FesService(new FirebaseFesRepo());
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        return inflater.inflate(
                R.layout.fragment_search,
                container,
                false
        );
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        setupRecyclerViews();
        setupCategoryChips();
        setupSuggestionChips();
        setupSearchEvents();

        loadFeaturedContent();
    }

    // ------------------------------------------------
    // 1. Ánh xạ View
    // ------------------------------------------------

    private void initViews(View view) {

        edtSearchKeyword = view.findViewById(R.id.edt_search_keyword);
        edtSearchProvince = view.findViewById(R.id.edt_search_province);
        btnSearch = view.findViewById(R.id.btn_search);
        btnDateRange = view.findViewById(R.id.btn_search_date_range);
        btnClearFilters = view.findViewById(R.id.btn_clear_search_filters);
        btnShowAllFestivals = view.findViewById(R.id.btn_search_festivals_all);

        chipGroupCategories =
                view.findViewById(R.id.chip_group_search_categories);

        chipGroupSuggestions =
                view.findViewById(R.id.chip_group_suggestions);

        layoutSearchHome =
                view.findViewById(R.id.layout_search_home);

        layoutSearchResults =
                view.findViewById(R.id.layout_search_results);

        tvSearchOverview =
                view.findViewById(R.id.tv_search_overview);

        tvSearchResultTitle =
                view.findViewById(R.id.tv_search_result_title);

        tvSearchSummary = view.findViewById(R.id.tv_search_summary);

        tvSearchEmpty =
                view.findViewById(R.id.tv_search_empty);

        progressSearch =
                view.findViewById(R.id.progress_search);

        rvSearchResults =
                view.findViewById(R.id.rv_search_results);

        rvFeaturedActivities =
                view.findViewById(R.id.rv_featured_activities);

    }

    // ------------------------------------------------
    // 2. Khởi tạo RecyclerView
    // ------------------------------------------------

    private void setupRecyclerViews() {

        festivalAdapter = new FestivalSearchAdapter();
        activityAdapter = new FesActivityAdapter();
        festivalAdapter.setOnFestivalClickListener(f -> {
            Intent i = new Intent(requireContext(), FestivalDetailActivity.class);
            i.putExtra(FestivalDetailActivity.EXTRA_FESTIVAL_ID, f.getId());
            startActivity(i);
        });

        rvSearchResults.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        rvFeaturedActivities.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        rvSearchResults.setAdapter(festivalAdapter);
        rvFeaturedActivities.setAdapter(activityAdapter);

        rvSearchResults.setNestedScrollingEnabled(false);
        rvFeaturedActivities.setNestedScrollingEnabled(false);
    }

    // ------------------------------------------------
    // 3. Khởi tạo chip danh mục
    // ------------------------------------------------

    private void setupCategoryChips() {

        chipGroupCategories.removeAllViews();

        Chip allChip = createChip("Tất cả");
        allChip.setChecked(true);
        allChip.setTag(null);

        chipGroupCategories.addView(allChip);

        for (CategoryEnum category : CategoryEnum.values()) {

            Chip chip = createChip(category.getDisplayName());

            chip.setTag(category);

            chipGroupCategories.addView(chip);
        }

        chipGroupCategories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedCategory = null;
            if (!checkedIds.isEmpty()) {
                View selectedView = group.findViewById(checkedIds.get(0));
                if (selectedView != null && selectedView.getTag() instanceof CategoryEnum) {
                    selectedCategory = (CategoryEnum) selectedView.getTag();
                }
            }
            if (!suppressCategorySearch) searchFestivals();
        });
    }

    private Chip createChip(String text) {

        Chip chip = new Chip(requireContext());

        chip.setText(text);
        chip.setCheckable(true);
        chip.setClickable(true);
        chip.setChipCornerRadius(24f);

        return chip;
    }

    // ------------------------------------------------
    // 4. Từ khóa gợi ý
    // ------------------------------------------------

    private void setupSuggestionChips() {

        chipGroupSuggestions.removeAllViews();

        List<String> suggestions = Arrays.asList(
                "Lễ hội truyền thống",
                "Đà Lạt",
                "Đà Nẵng",
                "Lễ hội âm nhạc",
                "Lễ hội lịch sử",
                "Ẩm thực"
        );

        for (String keyword : suggestions) {

            Chip chip = createChip(keyword);

            chip.setOnClickListener(v -> {

                edtSearchKeyword.setText(keyword);

                edtSearchKeyword.setSelection(keyword.length());

                searchFestivals();
            });

            chipGroupSuggestions.addView(chip);
        }
    }

    // ------------------------------------------------
    // 5. Sự kiện tìm kiếm
    // ------------------------------------------------

    private void setupSearchEvents() {

        btnSearch.setOnClickListener(v -> searchFestivals());
        btnDateRange.setOnClickListener(v -> showDateRangePicker());
        btnClearFilters.setOnClickListener(v -> clearFilters());
        btnShowAllFestivals.setOnClickListener(v -> {
            showAllFestivals = !showAllFestivals;
            renderFestivalResults();
        });

        edtSearchKeyword.setOnEditorActionListener(
                (textView, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                        searchFestivals();
                        return true;
                    }

                    return false;
                }
        );
    }

    private void showDateRangePicker() {
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText("Chọn khoảng thời gian")
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection.first == null || selection.second == null) return;
            selectedStartDate = localDateBoundary(selection.first, false);
            selectedEndDate = localDateBoundary(selection.second, true);
            SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            btnDateRange.setText(format.format(new Date(selectedStartDate)) + " - "
                    + format.format(new Date(selectedEndDate)));
            searchFestivals();
        });
        picker.show(getParentFragmentManager(), "festival_date_range");
    }

    private long localDateBoundary(long utcDate, boolean endOfDay) {
        Calendar utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utcCalendar.setTimeInMillis(utcDate);
        Calendar localCalendar = Calendar.getInstance();
        localCalendar.clear();
        localCalendar.set(utcCalendar.get(Calendar.YEAR), utcCalendar.get(Calendar.MONTH),
                utcCalendar.get(Calendar.DAY_OF_MONTH), endOfDay ? 23 : 0,
                endOfDay ? 59 : 0, endOfDay ? 59 : 0);
        if (endOfDay) localCalendar.set(Calendar.MILLISECOND, 999);
        return localCalendar.getTimeInMillis();
    }

    private void clearFilters() {
        activeSearchRequest++;
        edtSearchProvince.setText("");
        edtSearchKeyword.setText("");
        selectedStartDate = 0L;
        selectedEndDate = Long.MAX_VALUE;
        btnDateRange.setText("Khoảng thời gian");
        suppressCategorySearch = true;
        if (chipGroupCategories.getChildCount() > 0) {
            ((Chip) chipGroupCategories.getChildAt(0)).setChecked(true);
        }
        suppressCategorySearch = false;
        // Reset the category without launching a search while returning home.
        currentFestivalResults.clear();
        showAllFestivals = false;
        tvSearchEmpty.setText("Không tìm thấy lễ hội phù hợp.");
        renderFestivalResults();
        tvSearchSummary.setText("");
        tvSearchEmpty.setVisibility(View.GONE);
        layoutSearchResults.setVisibility(View.GONE);
        layoutSearchHome.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------
    // 6. Tải nội dung nổi bật ban đầu
    // ------------------------------------------------

    private void loadFeaturedContent() {

        FilterCriteria criteria = new FilterCriteria.Builder()
                .build();

        fesService.getFestivals(
                criteria,
                new Callback<List<Festival>>() {

                    @Override
                    public void onSuccess(List<Festival> festivals) {

                        if (!isAdded()) return;

                        if (festivals == null) {
                            festivals = new ArrayList<>();
                        }

                        tvSearchOverview.setText(
                                "Hiện có " + festivals.size()
                                        + " lễ hội đang được giới thiệu. "
                                        + "Khám phá các hoạt động và sự kiện "
                                        + "văn hóa nổi bật."
                        );

                        loadFeaturedActivities(festivals);
                    }

                    @Override
                    public void onError(Exception e) {

                        if (!isAdded()) return;

                        tvSearchOverview.setText(
                                "Chưa thể tải dữ liệu lễ hội."
                        );
                    }
                }
        );
    }

    // ------------------------------------------------
    // 7. Lấy hoạt động nổi bật
    // ------------------------------------------------

    private void loadFeaturedActivities(List<Festival> festivals) {

        List<FesActivityAdapter.ActivityItem> activityItems =
                new ArrayList<>();

        for (Festival festival : festivals) {

            if (festival.getActivities() == null) {
                continue;
            }

            for (FesActivity activity : festival.getActivities()) {

                if (activity == null) {
                    continue;
                }

                activityItems.add(
                        new FesActivityAdapter.ActivityItem(
                                activity,
                                festival.getName()
                        )
                );

                if (activityItems.size() >= FEATURED_LIMIT) {
                    break;
                }
            }

            if (activityItems.size() >= FEATURED_LIMIT) {
                break;
            }
        }

        activityAdapter.setData(activityItems);
    }

    private void renderFestivalResults() {
        int visibleCount = showAllFestivals
                ? currentFestivalResults.size()
                : Math.min(SEARCH_PREVIEW_COUNT, currentFestivalResults.size());
        festivalAdapter.setData(new ArrayList<>(currentFestivalResults.subList(0, visibleCount)));
        tvSearchEmpty.setVisibility(currentFestivalResults.isEmpty() ? View.VISIBLE : View.GONE);
        btnShowAllFestivals.setVisibility(
                currentFestivalResults.size() > SEARCH_PREVIEW_COUNT ? View.VISIBLE : View.GONE);
        btnShowAllFestivals.setText(showAllFestivals ? "Thu gọn" : "Xem tất cả");
    }

    private void updateSearchSummary() {
        tvSearchSummary.setText("Tìm thấy " + currentFestivalResults.size()
                + " lễ hội phù hợp.");
    }

    // ------------------------------------------------
    // 9. Tìm kiếm lễ hội
    // ------------------------------------------------

    private void searchFestivals() {
        int requestId = ++activeSearchRequest;

        String keyword = edtSearchKeyword.getText()
                .toString()
                .trim();
        String province = edtSearchProvince.getText().toString().trim();

        // Chuyển từ nội dung mặc định sang kết quả
        layoutSearchHome.setVisibility(View.GONE);
        layoutSearchResults.setVisibility(View.VISIBLE);

        progressSearch.setVisibility(View.VISIBLE);
        currentFestivalResults.clear();
        showAllFestivals = false;
        tvSearchEmpty.setText("Không tìm thấy lễ hội phù hợp.");
        renderFestivalResults();
        tvSearchEmpty.setVisibility(View.GONE);
        tvSearchSummary.setText("Đang tìm kiếm...");

        tvSearchResultTitle.setText(
                keyword.isEmpty()
                        ? "Kết quả tìm kiếm"
                        : "Kết quả cho: " + keyword
        );

        // Tạo tiêu chí tìm kiếm
        FilterCriteria.Builder builder =
                new FilterCriteria.Builder();

        if (!keyword.isEmpty()) {
            builder.setKeyword(keyword);
        }

        if (selectedCategory != null) {
            builder.setCategory(selectedCategory);
        }

        if (!province.isEmpty()) {
            builder.setProvince(province);
        }
        builder.setDateRange(selectedStartDate, selectedEndDate);

        FilterCriteria criteria = builder.build();

        // Gọi Service để tìm kiếm
        fesService.getFestivals(
                criteria,
                new Callback<List<Festival>>() {

                    @Override
                    public void onSuccess(List<Festival> festivals) {

                        if (!isAdded() || requestId != activeSearchRequest) return;

                        progressSearch.setVisibility(View.GONE);
                        if (festivals != null) currentFestivalResults.addAll(festivals);
                        renderFestivalResults();
                        updateSearchSummary();
                    }

                    @Override
                    public void onError(Exception e) {

                        if (!isAdded() || requestId != activeSearchRequest) return;

                        progressSearch.setVisibility(View.GONE);

                        tvSearchEmpty.setText(
                                "Đã xảy ra lỗi khi tìm kiếm. Vui lòng thử lại."
                        );

                        tvSearchEmpty.setVisibility(View.VISIBLE);

                        Toast.makeText(
                                requireContext(),
                                "Lỗi: " + e.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();
                        currentFestivalResults.clear();
                        renderFestivalResults();
                    }
                }
        );

    }
}
