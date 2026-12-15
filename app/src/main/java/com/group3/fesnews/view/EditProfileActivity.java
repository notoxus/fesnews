package com.group3.fesnews.view;

import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.AccountService;
import com.group3.fesnews.controller.ImageLoader;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.util.TextHelper;
import com.group3.fesnews.util.UiHelper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full profile personalization screen: edits name, username, email, avatar (from device or URL),
 * and interested festival categories, while keeping role read-only.
 */
public class EditProfileActivity extends AppCompatActivity {
    public static final String EXTRA_FOCUS_TOPICS = "extra_focus_topics";

    private AccountService accountService;
    private ImageView imgPreview;
    private TextView tvRoleBadge, tvRemoveAvatar;
    private TextInputEditText edtName, edtUsername, edtEmail;
    private MaterialButton btnSave, btnPickDevice, btnEnterUrl;
    private ProgressBar progressBar;
    private List<Chip> topicChips;

    private String pendingAvatarUrl = "";
    private boolean saving = false;
    private final ExecutorService imageExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::onDeviceImagePicked);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_edit_profile);
        UiHelper.applySystemBarInsets(findViewById(android.R.id.content), true);

        accountService = new AccountService(this);
        initViews();
        bindAccount(user);

        if (getIntent().getBooleanExtra(EXTRA_FOCUS_TOPICS, false)) {
            ScrollView scroll = findViewById(R.id.scroll_edit_profile);
            View topicsCard = findViewById(R.id.card_edit_topics);
            scroll.post(() -> scroll.smoothScrollTo(0, topicsCard.getTop()));
        }
    }

    private void initViews() {
        findViewById(R.id.btn_edit_profile_back).setOnClickListener(v -> finish());
        imgPreview = findViewById(R.id.img_edit_avatar_preview);
        tvRoleBadge = findViewById(R.id.tv_edit_role_badge);
        tvRemoveAvatar = findViewById(R.id.tv_remove_avatar);
        edtName = findViewById(R.id.edt_edit_name);
        edtUsername = findViewById(R.id.edt_edit_username);
        edtEmail = findViewById(R.id.edt_edit_email);
        btnPickDevice = findViewById(R.id.btn_pick_device_avatar);
        btnEnterUrl = findViewById(R.id.btn_enter_avatar_url);
        btnSave = findViewById(R.id.btn_save_profile);
        progressBar = findViewById(R.id.progress_edit_profile);

        btnPickDevice.setOnClickListener(v -> pickMediaLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        btnEnterUrl.setOnClickListener(v -> showAvatarUrlDialog());
        tvRemoveAvatar.setOnClickListener(v -> updateAvatarPreview(""));
        btnSave.setOnClickListener(v -> saveChanges());
    }

    private void bindAccount(Account user) {
        edtName.setText(user.getName());
        edtUsername.setText(user.getUsername());
        edtEmail.setText(user.getEmail());
        tvRoleBadge.setText(user.isAdmin() ? R.string.role_admin : R.string.role_user);

        updateAvatarPreview(TextHelper.trimOrEmpty(user.getAvatarUrl()));

        ChipGroup chipGroup = findViewById(R.id.chip_group_edit_topics);
        topicChips = UiHelper.populateCategoryTopicChips(this, chipGroup, user.getInterestedCat());
    }

    private void onDeviceImagePicked(Uri uri) {
        if (uri == null) return;
        setBusy(true);
        imageExecutor.execute(() -> {
            try {
                String dataUri = ImageLoader.encodeAvatarFromUri(this, uri);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusy(false);
                    updateAvatarPreview(dataUri);
                    Toast.makeText(this, "Đã chọn ảnh từ thiết bị. Nhấn Lưu để áp dụng.", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusy(false);
                    Toast.makeText(this, "Không thể xử lý ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showAvatarUrlDialog() {
        EditText edtUrl = new EditText(this);
        edtUrl.setHint("https://...");
        if (!pendingAvatarUrl.startsWith("data:image/")) {
            edtUrl.setText(pendingAvatarUrl);
        }

        new AlertDialog.Builder(this)
                .setTitle("Nhập URL ảnh đại diện")
                .setView(edtUrl)
                .setPositiveButton("Áp dụng", (dialog, which) -> {
                    String url = UiHelper.textOf(edtUrl);
                    if (!url.isEmpty() && !Patterns.WEB_URL.matcher(url).matches()) {
                        Toast.makeText(this, "Đường dẫn ảnh không hợp lệ!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    updateAvatarPreview(url);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void updateAvatarPreview(String avatarUrl) {
        pendingAvatarUrl = avatarUrl != null ? avatarUrl.trim() : "";
        ImageLoader.load(pendingAvatarUrl, imgPreview, R.drawable.baseline_account_circle_24);
        tvRemoveAvatar.setVisibility(pendingAvatarUrl.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void saveChanges() {
        if (saving) return;
        String name = UiHelper.textOf(edtName);
        String username = UiHelper.textOf(edtUsername);
        String email = UiHelper.textOf(edtEmail);
        List<CategoryEnum> selectedCategories = UiHelper.collectSelectedCategories(topicChips);

        setBusy(true);
        accountService.updateFullProfile(
                name, username, email, pendingAvatarUrl, selectedCategories,
                new Callback<AccountService.ProfileUpdateResult>() {
                    @Override
                    public void onSuccess(AccountService.ProfileUpdateResult result) {
                        if (isFinishing() || isDestroyed()) return;
                        setBusy(false);
                        if (!TextHelper.isBlank(result.getNotice())) {
                            new AlertDialog.Builder(EditProfileActivity.this)
                                    .setTitle("Đã lưu hồ sơ")
                                    .setMessage(result.getNotice())
                                    .setPositiveButton("Đóng", (d, w) -> finish())
                                    .setCancelable(false)
                                    .show();
                        } else {
                            Toast.makeText(EditProfileActivity.this,
                                    "Đã cập nhật hồ sơ cá nhân!", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }

                    @Override
                    public void onError(Exception e) {
                        if (isFinishing() || isDestroyed()) return;
                        setBusy(false);
                        Toast.makeText(EditProfileActivity.this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setBusy(boolean busy) {
        saving = busy;
        progressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnSave.setEnabled(!busy);
        btnPickDevice.setEnabled(!busy);
        btnEnterUrl.setEnabled(!busy);
    }

    @Override
    protected void onDestroy() {
        imageExecutor.shutdown();
        super.onDestroy();
    }
}
