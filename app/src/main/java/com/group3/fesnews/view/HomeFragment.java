package com.group3.fesnews.view;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.FesService;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.Invitation;
import com.group3.fesnews.model.Reminder;

public class HomeFragment extends Fragment {
    private final FesService fesService = new FesService();
    private Reminder currentReminder;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        Account currentUser = SessionManager.getInstance().getCurrentUser();
        TextView tvWelcomeUser = view.findViewById(R.id.tvWelcomeUser);
        ImageButton btnFavorite = view.findViewById(R.id.btnFavorite);
        Button btnJoinEvent = view.findViewById(R.id.btnJoinEvent);
        Button btnInviteFriend = view.findViewById(R.id.btnInviteFriend);

        tvWelcomeUser.setText("Xin chào, " + (currentUser != null ? currentUser.getName() : "Bạn") + "!");

        currentReminder = new Reminder(
                "fes_kate_01",
                "Lễ hội Katê Ninh Thuận",
                "Khánh Hòa",
                System.currentTimeMillis() + 86400000L * 7,
                currentUser != null ? currentUser.getUid() : "guest"
        );

        int purpleColor = ContextCompat.getColor(requireContext(), R.color.purple_primary);
        int lightPurple = ContextCompat.getColor(requireContext(), R.color.purple_light_bg);
        int whiteColor = ContextCompat.getColor(requireContext(), R.color.white);

        btnFavorite.setOnClickListener(v -> {
            currentReminder.setFavorite(!currentReminder.isFavorite());
            if (currentReminder.isFavorite()) {
                btnFavorite.setImageResource(android.R.drawable.btn_star_big_on);
                Toast.makeText(requireContext(), "Đã thêm vào danh sách yêu thích", Toast.LENGTH_SHORT).show();
            } else {
                btnFavorite.setImageResource(android.R.drawable.btn_star_big_off);
                Toast.makeText(requireContext(), "Đã bỏ khỏi danh sách yêu thích", Toast.LENGTH_SHORT).show();
            }
            fesService.saveOrUpdateReminder(currentReminder);
        });

        btnJoinEvent.setOnClickListener(v -> {
            currentReminder.setJoined(!currentReminder.isJoined());
            if (currentReminder.isJoined()) {
                btnJoinEvent.setText("Đã tham gia ✓");
                btnJoinEvent.setBackgroundTintList(ColorStateList.valueOf(lightPurple));
                btnJoinEvent.setTextColor(purpleColor);
                currentReminder.scheduleNotification(requireContext());
            } else {
                btnJoinEvent.setText("Tham gia");
                btnJoinEvent.setBackgroundTintList(ColorStateList.valueOf(purpleColor));
                btnJoinEvent.setTextColor(whiteColor);
                currentReminder.cancelNotification(requireContext());
            }
            fesService.saveOrUpdateReminder(currentReminder);
        });

        btnInviteFriend.setOnClickListener(v -> {
            EditText inputEmail = new EditText(requireContext());
            inputEmail.setHint("Nhập email bạn bè muốn mời...");
            inputEmail.setTextColor(purpleColor);
            inputEmail.setPadding(48, 32, 48, 32);

            new AlertDialog.Builder(requireContext())
                    .setTitle("Mời bạn bè tham gia lễ hội")
                    .setMessage("Gửi lời mời tham gia Lễ hội Katê Ninh Thuận qua email:")
                    .setView(inputEmail)
                    .setPositiveButton("Gửi lời mời", (dialog, which) -> {
                        String friendEmail = inputEmail.getText().toString().trim();
                        if (friendEmail.isEmpty()) {
                            Toast.makeText(requireContext(), "Vui lòng nhập email!", Toast.LENGTH_SHORT).show();
                        } else {
                            Invitation invitation = new Invitation(
                                    "inv_" + System.currentTimeMillis(),
                                    "fes_kate_01",
                                    "Lễ hội Katê Ninh Thuận",
                                    System.currentTimeMillis() + 86400000L * 7,
                                    currentUser != null ? currentUser.getUid() : "",
                                    currentUser != null ? currentUser.getName() : "",
                                    friendEmail,
                                    "PENDING"
                            );
                            fesService.sendInvitation(invitation, null);
                            Toast.makeText(requireContext(), "Đã gửi lời mời tới " + friendEmail, Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });

        return view;
    }
}
