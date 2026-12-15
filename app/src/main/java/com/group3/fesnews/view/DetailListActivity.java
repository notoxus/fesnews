package com.group3.fesnews.view;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.controller.NewsListAdapter;
import com.group3.fesnews.controller.NewsService;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.group3.fesnews.model.News;
import com.group3.fesnews.util.FestivalHelper;
import com.group3.fesnews.util.TextHelper;
import com.group3.fesnews.util.UiHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DetailListActivity extends AppCompatActivity {
    public static final String EXTRA_MODE = "extra_mode";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_FES_ID = "extra_fes_id";
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_PROVINCE = "extra_province";
    public static final String EXTRA_EXCLUDE_ID = "extra_exclude_id";

    public static final String MODE_NEWS = "news";
    public static final String MODE_FESTIVALS = "festivals";

    private final FesService fesService = new FesService(new FirebaseFesRepo());
    private final NewsService newsService = new NewsService();

    private ProgressBar progress;
    private RecyclerView recyclerView;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail_list);

        UiHelper.applySystemBarInsets(findViewById(android.R.id.content), true);

        findViewById(R.id.btn_list_back).setOnClickListener(v -> finish());
        TextView tvTitle = findViewById(R.id.tv_list_title);
        progress = findViewById(R.id.progress_list);
        recyclerView = findViewById(R.id.rv_list);
        tvEmpty = findViewById(R.id.tv_list_empty);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        String mode = getIntent().getStringExtra(EXTRA_MODE);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        tvTitle.setText(title != null ? title : getString(R.string.app_name));

        if (MODE_NEWS.equals(mode)) {
            loadNews();
        } else {
            loadFestivals();
        }
    }

    private void loadNews() {
        String fesId = getIntent().getStringExtra(EXTRA_FES_ID);
        showLoading(true);
        newsService.getApprovedNewsByFestival(fesId, new Callback<List<News>>() {
            @Override
            public void onSuccess(List<News> list) {
                showLoading(false);
                if (list == null || list.isEmpty()) {
                    showEmpty(getString(R.string.list_news_empty));
                    return;
                }
                NewsListAdapter adapter = new NewsListAdapter();
                adapter.setOnNewsClickListener(news -> NewsWebViewActivity.open(DetailListActivity.this, news));
                recyclerView.setAdapter(adapter);
                adapter.setData(list);
            }

            @Override
            public void onError(Exception e) {
                showLoading(false);
                showEmpty(getString(R.string.list_loading_error));
            }
        });
    }

    private void loadFestivals() {
        String category = getIntent().getStringExtra(EXTRA_CATEGORY);
        String province = getIntent().getStringExtra(EXTRA_PROVINCE);
        String excludeId = getIntent().getStringExtra(EXTRA_EXCLUDE_ID);
        showLoading(true);

        fesService.getFestivals(new FilterCriteria.Builder().build(), new Callback<List<Festival>>() {
            @Override
            public void onSuccess(List<Festival> all) {
                showLoading(false);
                if (all == null) all = new ArrayList<>();

                List<Festival> filtered = new ArrayList<>();
                for (Festival festival : all) {
                    if (excludeId != null && excludeId.equals(festival.getId())) continue;
                    if (matchesRelated(festival, category, province)) filtered.add(festival);
                }
                Collections.sort(filtered, (a, b) -> Long.compare(a.getStartDate(), b.getStartDate()));

                if (filtered.isEmpty()) {
                    showEmpty(getString(R.string.list_festivals_empty));
                    return;
                }

                FestivalSearchAdapter adapter = new FestivalSearchAdapter();
                adapter.setOnFestivalClickListener(festival ->
                        FestivalDetailActivity.open(DetailListActivity.this, festival.getId()));
                recyclerView.setAdapter(adapter);
                adapter.setData(filtered);
            }

            @Override
            public void onError(Exception e) {
                showLoading(false);
                showEmpty(getString(R.string.list_loading_error));
                Toast.makeText(DetailListActivity.this, e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private boolean matchesRelated(Festival festival, String category, String province) {
        boolean hasCategory = !TextHelper.isBlank(category);
        boolean hasProvince = !TextHelper.isBlank(province);
        if (!hasCategory && !hasProvince) return true;

        boolean categoryMatch = hasCategory && festival.getCat() != null
                && category.equals(festival.getCat().name());

        String festivalProvince = FestivalHelper.getProvince(festival);
        boolean provinceMatch = hasProvince && festivalProvince != null
                && TextHelper.normalize(festivalProvince).contains(TextHelper.normalize(province));
        return categoryMatch || provinceMatch;
    }

    private void showLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            tvEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.GONE);
        } else {
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private void showEmpty(String message) {
        recyclerView.setAdapter(null);
        recyclerView.setVisibility(View.GONE);
        tvEmpty.setText(message);
        tvEmpty.setVisibility(View.VISIBLE);
    }
}
