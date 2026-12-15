package com.group3.fesnews.view;

import android.Manifest;
import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.BookmarkService;
import com.group3.fesnews.controller.FeaturedFestivalAdapter;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.controller.InvitationService;
import com.group3.fesnews.controller.NotificationHelper;
import com.group3.fesnews.controller.NotificationService;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.DatabaseClient;
import com.group3.fesnews.db.FirebaseFesRepo;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.group3.fesnews.model.Invitation;
import com.group3.fesnews.model.Status;
import com.group3.fesnews.util.DateTimeHelper;

import java.util.ArrayList;
import java.util.List;

public class EventFragment extends Fragment {
    private LinearLayout layoutInvitations;
    private TextView tvInvitationsEmpty, tvBookmarksEmpty;
    private RecyclerView rvBookmarked;
    private Invitation pendingReminderInvitation;
    private Account pendingReminderAccount;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && isAdded() && pendingReminderInvitation != null && pendingReminderAccount != null) {
                    scheduleInvitationReminder(pendingReminderInvitation, pendingReminderAccount);
                }
                pendingReminderInvitation = null;
                pendingReminderAccount = null;
            });

    private final InvitationService invitationService = new InvitationService();
    private final BookmarkService bookmarkService = DatabaseClient.getBookmarkService();
    private final NotificationService notificationService = new NotificationService();
    private final FesService fesService = new FesService(new FirebaseFesRepo());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_event, container, false);
        layoutInvitations = view.findViewById(R.id.layout_invitations_container);
        tvInvitationsEmpty = view.findViewById(R.id.tv_invitations_empty);
        tvBookmarksEmpty = view.findViewById(R.id.tv_bookmarks_empty);
        rvBookmarked = view.findViewById(R.id.rv_bookmarked_festivals);
        rvBookmarked.setLayoutManager(new LinearLayoutManager(requireContext()));
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) refresh();
    }

    private void refresh() {
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            layoutInvitations.removeAllViews();
            rvBookmarked.setAdapter(null);
            showMessage(tvInvitationsEmpty, "Đăng nhập để xem lời mời từ bạn bè.");
            showMessage(tvBookmarksEmpty, "Đăng nhập để lưu lễ hội yêu thích và nhận nhắc lịch.");
            return;
        }
        loadInvitations(user);
        loadBookmarks(user);
    }

    private void showMessage(TextView tv, String msg) {
        tv.setText(msg);
        tv.setVisibility(View.VISIBLE);
    }

    private void loadInvitations(Account user) {
        invitationService.getInvitations(user.getEmail(), new Callback<List<Invitation>>() {
            @Override
            public void onSuccess(List<Invitation> list) {
                if (!isAdded()) return;
                layoutInvitations.removeAllViews();
                if (list.isEmpty()) {
                    showMessage(tvInvitationsEmpty, "Bạn chưa có lời mời nào.");
                    return;
                }
                tvInvitationsEmpty.setVisibility(View.GONE);
                for (Invitation inv : list) addInvitationView(inv, user);
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                showMessage(tvInvitationsEmpty, "Không tải được lời mời: " + e.getMessage());
            }
        });
    }

    @SuppressLint("SetTextI18n")
    private void addInvitationView(Invitation inv, Account user) {
        View item = LayoutInflater.from(requireContext()).inflate(R.layout.item_invitation, layoutInvitations, false);
        TextView tvTitle = item.findViewById(R.id.tv_inv_title);
        TextView tvSender = item.findViewById(R.id.tv_inv_sender);
        TextView tvStatus = item.findViewById(R.id.tv_inv_status);
        View actions = item.findViewById(R.id.layout_inv_actions);

        tvTitle.setText(inv.getFesName());
        tvSender.setText(inv.getSenderName() + " mời bạn tham gia · Khởi đầu "
                + DateTimeHelper.formatDate(inv.getStartDate()));

        boolean pending = Status.PENDING.name().equals(inv.getStatus());
        if (pending) {
            actions.setVisibility(View.VISIBLE);
            tvStatus.setVisibility(View.GONE);
            item.findViewById(R.id.btn_inv_accept).setOnClickListener(v -> respond(inv, user, Status.ACCEPTED));
            item.findViewById(R.id.btn_inv_decline).setOnClickListener(v -> respond(inv, user, Status.DECLINED));
        } else {
            actions.setVisibility(View.GONE);
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setText(Status.ACCEPTED.name().equals(inv.getStatus()) ? "✔ Đã tham gia" : "✖ Đã từ chối");
        }
        item.setOnClickListener(v -> openDetail(inv.getFesId()));
        layoutInvitations.addView(item);
    }

    // Accepted invite -> Saving to fav
    private void respond(Invitation inv, Account user, Status status) {
        invitationService.respondInvitation(inv.getId(), status, new Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (!isAdded()) return;
                if (status == Status.ACCEPTED) {
                    if (!bookmarkService.isBookmarked(user.getUid(), inv.getFesId())) {
                        saveInvitationFestival(inv, user.getUid());
                    }
                    if (!notificationService.isJoined(requireContext(), user.getUid(), inv.getFesId())) {
                        requestInvitationReminder(inv, user);
                    }
                }
                refresh();
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "ERROR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveInvitationFestival(Invitation invitation, String accountId) {
        fesService.getFestivalById(invitation.getFesId(), new Callback<Festival>() {
            @Override
            public void onSuccess(Festival festival) {
                bookmarkService.addBookmark(accountId, festival, null);
            }

            @Override
            public void onError(Exception error) {
                Festival fallback = new Festival(invitation.getFesId(), invitation.getFesName(),
                        null, invitation.getStartDate(), invitation.getStartDate(),
                        null, null, null, 0, null);
                bookmarkService.addBookmark(accountId, fallback, null);
            }
        });
    }

    private void requestInvitationReminder(Invitation invitation, Account user) {
        if (!NotificationHelper.hasPostNotificationPermission(requireContext())) {
            pendingReminderInvitation = invitation;
            pendingReminderAccount = user;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        scheduleInvitationReminder(invitation, user);
    }

    private void scheduleInvitationReminder(Invitation invitation, Account user) {
        if (!notificationService.isJoined(requireContext(), user.getUid(), invitation.getFesId())) {
            notificationService.toggleEventReminder(requireContext(), user.getUid(), invitation.getFesId(),
                    invitation.getFesName(), invitation.getStartDate());
        }
    }

    private void loadBookmarks(Account user) {
        bookmarkService.whenCacheReady(() -> {
            if (!isAdded()) return;
            loadBookmarksAfterCacheReady(user);
        });
    }

    private void loadBookmarksAfterCacheReady(Account user) {
        List<Festival> saved = bookmarkService.getBookmarkedFestivals(user.getUid());
        if (saved.isEmpty()) {
            rvBookmarked.setAdapter(null);
            showMessage(tvBookmarksEmpty, "Bạn chưa lưu lễ hội nào. Bấm vào biểu tượng ☆ để lưu.");
            return;
        }
        tvBookmarksEmpty.setVisibility(View.GONE);
        rvBookmarked.setAdapter(new FeaturedFestivalAdapter(saved, bookmarkService,
                fes -> openDetail(fes.getId())));
        for (Festival festival : saved) {
            if (festival.getName() != null && !festival.getName().isEmpty()) continue;
            fesService.getFestivalById(festival.getId(), new Callback<Festival>() {
                @Override
                public void onSuccess(Festival refreshed) {
                    bookmarkService.addBookmark(user.getUid(), refreshed, new Callback<Boolean>() {
                        @Override
                        public void onSuccess(Boolean ignored) {
                            if (isAdded()) loadBookmarksAfterCacheReady(user);
                        }

                        @Override
                        public void onError(Exception ignored) { }
                    });
                }

                @Override
                public void onError(Exception ignored) { }
            });
        }
    }

    private void openDetail(String fesId) {
        FestivalDetailActivity.open(requireContext(), fesId);
    }
}
