package com.group3.fesnews.view;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.AccountService;
import com.group3.fesnews.controller.ImageLoader;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.util.UiHelper;

public class ProfileFragment extends Fragment {
    private LinearLayout layoutGuestProfile, layoutUserProfile;
    private TextView tvProfileName, tvProfileUsername, tvProfileRole;
    private ChipGroup chipGroupProfile;
    private AccountService accountService;
    private ImageView imgAvatar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        accountService = new AccountService(requireContext());

        layoutGuestProfile = view.findViewById(R.id.layout_guest_profile);
        layoutUserProfile = view.findViewById(R.id.layout_user_profile);
        tvProfileName = view.findViewById(R.id.tv_profile_name);
        tvProfileUsername = view.findViewById(R.id.tv_profile_username);
        tvProfileRole = view.findViewById(R.id.tv_profile_role);
        chipGroupProfile = view.findViewById(R.id.chip_group_profile_topics);
        imgAvatar = view.findViewById(R.id.img_profile_avatar);

        view.findViewById(R.id.layout_avatar_picker).setOnClickListener(v -> openEditProfile(false));
        view.findViewById(R.id.tv_edit_topics).setOnClickListener(v -> openEditProfile(true));

        Button btnProfileGoLogin = view.findViewById(R.id.btn_profile_go_login);
        Button btnEditProfile = view.findViewById(R.id.btn_edit_profile);
        Button btnChangePassword = view.findViewById(R.id.btn_change_password);
        Button btnLogout = view.findViewById(R.id.btn_logout);

        btnProfileGoLogin.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LoginActivity.class))
        );

        btnEditProfile.setOnClickListener(v -> openEditProfile(false));
        btnChangePassword.setOnClickListener(v -> showChangePasswordDialog());

        btnLogout.setOnClickListener(v -> {
            accountService.logout();
            Toast.makeText(requireContext(), "Đã đăng xuất về chế độ Khách", Toast.LENGTH_SHORT).show();
            refreshUI();
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).onResume(); // Hide admin
            }
        });

        return view;
    }

    private void openEditProfile(boolean focusTopics) {
        if (!SessionManager.getInstance().isLoggedIn()) return;
        Intent intent = new Intent(requireContext(), EditProfileActivity.class);
        intent.putExtra(EditProfileActivity.EXTRA_FOCUS_TOPICS, focusTopics);
        startActivity(intent);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshUI();
    }

    @SuppressLint("SetTextI18n")
    private void refreshUI() {
        Account user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            layoutGuestProfile.setVisibility(View.VISIBLE);
            layoutUserProfile.setVisibility(View.GONE);
        } else {
            layoutGuestProfile.setVisibility(View.GONE);
            layoutUserProfile.setVisibility(View.VISIBLE);
            tvProfileName.setText(user.getName());
            tvProfileUsername.setText("@" + user.getUsername() + " • " + user.getEmail());
            tvProfileRole.setText(user.isAdmin() ? R.string.role_admin : R.string.role_user);
            loadSelectedTopics(user);
            ImageLoader.load(user.getAvatarUrl(), imgAvatar, R.drawable.baseline_account_circle_24);
        }
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).updateProfileTabIcon();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) refreshUI();
    }

    private void loadSelectedTopics(Account user) {
        chipGroupProfile.removeAllViews();
        int purpleColor = ContextCompat.getColor(requireContext(), R.color.purple_primary);
        int lightPurple = ContextCompat.getColor(requireContext(), R.color.purple_light_bg);

        if (user.getInterestedCat() != null) {
            for (CategoryEnum cat : user.getInterestedCat()) {
                Chip chip = new Chip(requireContext());
                chip.setText(cat.getDisplayName());
                chip.setClickable(false);
                chip.setTextColor(purpleColor);
                chip.setChipBackgroundColor(ColorStateList.valueOf(lightPurple));
                chip.setChipStrokeColor(ColorStateList.valueOf(purpleColor));
                chip.setChipStrokeWidth(2f);
                chipGroupProfile.addView(chip);
            }
        }
    }

    private void showChangePasswordDialog() {
        FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fbUser == null) return;

        EditText edtNewPass = new EditText(requireContext());
        edtNewPass.setHint("Nhập mật khẩu mới (tối thiểu 6 ký tự)");

        new AlertDialog.Builder(requireContext())
                .setTitle("Đổi mật khẩu")
                .setView(edtNewPass)
                .setPositiveButton("Xác nhận", (dialog, which) -> {
                    String newPass = UiHelper.textOf(edtNewPass);
                    if (newPass.length() < 6) {
                        Toast.makeText(requireContext(), "Mật khẩu phải từ 6 ký tự!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    fbUser.updatePassword(newPass)
                            .addOnSuccessListener(unused ->
                                    Toast.makeText(requireContext(), "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(e ->
                                    Toast.makeText(requireContext(), "Lỗi (hoặc tài khoản Google không dùng mật khẩu): " + e.getMessage(), Toast.LENGTH_LONG).show());
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
