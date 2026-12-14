package com.group3.fesnews.view;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group3.fesnews.R;
import com.group3.fesnews.controller.NotificationAdapter;
import com.group3.fesnews.controller.NotificationService;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.Notification;

import java.util.ArrayList;
import java.util.List;

/**
 * Lịch sử thông báo nhắc lịch của tài khoản hiện tại.
 */
public class NotificationsActivity extends AppCompatActivity {

    private final NotificationService notificationService = new NotificationService();

    private NotificationAdapter adapter;
    private RecyclerView rvNotifications;
    private TextView tvEmpty;
    private TextView btnReadAll;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        View root = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        findViewById(R.id.btn_notif_back).setOnClickListener(v -> finish());

        rvNotifications = findViewById(R.id.rv_notifications);
        tvEmpty = findViewById(R.id.tv_notifications_empty);
        btnReadAll = findViewById(R.id.btn_notif_read_all);
        progress = findViewById(R.id.progress_notifications);

        adapter = new NotificationAdapter(new NotificationAdapter.Listener() {
            @Override
            public void onNotificationClick(Notification notification) {
                openNotification(notification);
            }

            @Override
            public void onNotificationDelete(Notification notification) {
                deleteNotification(notification);
            }
        });
        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvNotifications.setAdapter(adapter);

        btnReadAll.setOnClickListener(v -> markAllRead());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNotifications();
    }

    private void loadNotifications() {
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            showEmpty(getString(R.string.notifications_login_required));
            return;
        }

        progress.setVisibility(View.VISIBLE);
        notificationService.getNotifications(user.getUid(), new Callback<List<Notification>>() {
            @Override
            public void onSuccess(List<Notification> list) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                adapter.setData(list != null ? list : new ArrayList<>());
                if (adapter.getItemCount() == 0) {
                    showEmpty(getString(R.string.notifications_empty));
                } else {
                    tvEmpty.setVisibility(View.GONE);
                    rvNotifications.setVisibility(View.VISIBLE);
                    updateReadAllVisibility();
                }
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                showEmpty(getString(R.string.notifications_load_error));
            }
        });
    }

    private void showEmpty(String message) {
        progress.setVisibility(View.GONE);
        tvEmpty.setText(message);
        tvEmpty.setVisibility(View.VISIBLE);
        rvNotifications.setVisibility(View.GONE);
        btnReadAll.setVisibility(View.GONE);
    }

    private void openNotification(Notification notification) {
        if (!notification.isRead()) {
            adapter.markRead(notification);
            notificationService.markAsRead(notification.getId(), null);
            updateReadAllVisibility();
        }

        if (notification.getFesId() != null && !notification.getFesId().trim().isEmpty()) {
            Intent intent = new Intent(this, FestivalDetailActivity.class);
            intent.putExtra(FestivalDetailActivity.EXTRA_FESTIVAL_ID, notification.getFesId());
            startActivity(intent);
        } else {
            Toast.makeText(this, R.string.notification_no_festival, Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteNotification(Notification notification) {
        notificationService.deleteNotification(notification.getId(), new Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                if (isFinishing() || isDestroyed()) return;
                adapter.remove(notification);
                if (adapter.getItemCount() == 0) {
                    showEmpty(getString(R.string.notifications_empty));
                } else {
                    updateReadAllVisibility();
                }
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(NotificationsActivity.this,
                        getString(R.string.notifications_load_error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateReadAllVisibility() {
        boolean hasUnread = false;
        for (Notification notification : adapter.getItems()) {
            if (!notification.isRead()) {
                hasUnread = true;
                break;
            }
        }
        btnReadAll.setVisibility(hasUnread ? View.VISIBLE : View.GONE);
    }

    private void markAllRead() {
        List<Notification> unread = new ArrayList<>();
        for (Notification notification : adapter.getItems()) {
            if (!notification.isRead()) unread.add(notification);
        }
        btnReadAll.setVisibility(View.GONE);
        for (Notification notification : unread) {
            notificationService.markAsRead(notification.getId(), new Callback<Boolean>() {
                @Override
                public void onSuccess(Boolean result) {
                    if (isFinishing() || isDestroyed()) return;
                    adapter.markRead(notification);
                    updateReadAllVisibility();
                }

                @Override
                public void onError(Exception e) {
                    // Giữ nguyên trạng thái chưa đọc nếu cập nhật thất bại.
                }
            });
        }
    }
}
