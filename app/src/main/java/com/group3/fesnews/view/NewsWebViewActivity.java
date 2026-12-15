package com.group3.fesnews.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import com.group3.fesnews.R;
import com.group3.fesnews.model.News;
import com.group3.fesnews.util.TextHelper;
import com.group3.fesnews.util.UiHelper;

// Open origin fes's web page
public class NewsWebViewActivity extends AppCompatActivity {
    public static final String EXTRA_URL = "extra_news_url";
    public static final String EXTRA_TITLE = "extra_news_title";

    private WebView webView;

    public static void open(Context context, News news) {
        if (context == null || news == null) return;
        Intent intent = new Intent(context, NewsWebViewActivity.class);
        intent.putExtra(EXTRA_URL, news.getArticleUrl());
        intent.putExtra(EXTRA_TITLE, news.getTitle());
        context.startActivity(intent);
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_news_web);

        String url = getIntent().getStringExtra(EXTRA_URL);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (TextHelper.isBlank(url)) {
            Toast.makeText(this, "Bài viết không có đường dẫn.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        UiHelper.applySystemBarInsets(findViewById(android.R.id.content), true);

        TextView tvTitle = findViewById(R.id.tv_web_title);
        ProgressBar progress = findViewById(R.id.progress_web);
        webView = findViewById(R.id.webview_news);
        tvTitle.setText(title != null ? title : url);

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String u, Bitmap favicon) {
                progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String u) {
                progress.setVisibility(View.GONE);
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
            }
        });
        webView.loadUrl(url);

        findViewById(R.id.btn_web_back).setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
