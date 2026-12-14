package com.group3.fesnews.view;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.AccountService;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.databinding.ActivityMainBinding;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.MenuItem;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import com.group3.fesnews.controller.ImageLoader;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private Fragment activeFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.bottomNavigationView.setItemIconTintList(null);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(true);
        controller.setAppearanceLightNavigationBars(true);

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        if (savedInstanceState == null) {
            switchFragment("HOME", HomeFragment::new);
        }

        binding.bottomNavigationView.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.home) {
                switchFragment("HOME", HomeFragment::new);
                return true;
            } else if (id == R.id.search) {
                switchFragment("SEARCH", SearchFragment::new);
                return true;
            } else if (id == R.id.event) {
                switchFragment("EVENT", EventFragment::new);
                return true;
            } else if (id == R.id.profile) {
                switchFragment("PROFILE", ProfileFragment::new);
                return true;
            } else if (id == R.id.admin) {
                switchFragment("ADMIN", AdminFragment::new);
                return true;
            }
            return false;
        });

        new AccountService(this).restoreSession(new Callback<Account>() {
            @Override
            public void onSuccess(Account account) {
                updateAdminVisibility();
            }

            @Override
            public void onError(Exception e) {
                updateAdminVisibility();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateAdminVisibility();
    }

    private void updateAdminVisibility() {
        boolean isAdmin = SessionManager.getInstance().isAdmin();
        binding.bottomNavigationView.getMenu().findItem(R.id.admin).setVisible(isAdmin);
        updateProfileTabIcon();
    }

    public void switchToTab(int menuItemId) {
        binding.bottomNavigationView.setSelectedItemId(menuItemId);
    }

    private interface FragmentSupplier {
        Fragment create();
    }

    private void switchFragment(String tag, FragmentSupplier supplier) {
        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();
        if (activeFragment != null) {
            tx.hide(activeFragment);
        }
        Fragment target = getSupportFragmentManager().findFragmentByTag(tag);
        if (target == null) {
            target = supplier.create();
            tx.add(binding.frameLayout.getId(), target, tag);
        } else {
            tx.show(target);
        }
        activeFragment = target;
        tx.commit();
    }
    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // Guest: icon mặc định | Có ảnh: avatar tròn | Chưa có ảnh: US / AD
    public void updateProfileTabIcon() {
        MenuItem item = binding.bottomNavigationView.getMenu().findItem(R.id.profile);
        if (item == null) return;
        Account user = SessionManager.getInstance().getCurrentUser();

        if (user == null) {
            item.setIcon(R.drawable.ic_nav_profile);
            return;
        }

        item.setIcon(initialsDrawable(user.isAdmin() ? "AD" : "US")); // hiện tạm khi đang tải ảnh
        final String url = user.getAvatarUrl();
        if (url == null || url.trim().isEmpty()) return;

        ImageLoader.loadBitmap(url, bitmap -> {
            if (isFinishing() || isDestroyed()) return;
            Account now = SessionManager.getInstance().getCurrentUser();
            if (now == null || !url.equals(now.getAvatarUrl())) return;
            int w = bitmap.getWidth(), h = bitmap.getHeight(), s = Math.min(w, h);
            Bitmap square = Bitmap.createBitmap(bitmap, (w - s) / 2, (h - s) / 2, s, s);
            Bitmap scaled = Bitmap.createScaledBitmap(square, dp(48), dp(48), true);
            RoundedBitmapDrawable circle = RoundedBitmapDrawableFactory.create(getResources(), scaled);
            circle.setCircular(true);
            item.setIcon(circle);
        });
    }

    private Drawable initialsDrawable(String text) {
        int size = dp(48);
        int purple = ContextCompat.getColor(this, R.color.purple_primary);
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFEDE7F6);
        c.drawCircle(size / 2f, size / 2f, size / 2f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2));
        p.setColor(purple);
        c.drawCircle(size / 2f, size / 2f, size / 2f - dp(1), p);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size * 0.42f);
        float y = size / 2f - (p.descent() + p.ascent()) / 2f;
        c.drawText(text, size / 2f, y, p);
        return new BitmapDrawable(getResources(), bmp);
    }
}
