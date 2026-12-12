package com.group3.fesnews.view;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import java.util.List;

public class ProfileFragment extends Fragment {
    private ChipGroup chipGroupProfile;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        TextView tvProfileName = view.findViewById(R.id.tvProfileName);
        TextView tvProfileUsername = view.findViewById(R.id.tvProfileUsername);
        TextView tvEditTopics = view.findViewById(R.id.tvEditTopics);
        Button btnLogout = view.findViewById(R.id.btnLogout);
        chipGroupProfile = view.findViewById(R.id.chipGroupProfileTopics);

        Account user = SessionManager.getInstance().getCurrentUser();
        tvProfileName.setText(user != null ? user.getName() : "Khách");
        tvProfileUsername.setText(user != null ? user.getUsername() : "");

        tvEditTopics.setOnClickListener(v -> startActivity(new Intent(requireContext(), SelectTopicActivity.class)));

        btnLogout.setOnClickListener(v -> {
            SessionManager.getInstance().logout();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadSelectedTopics();
    }

    private void loadSelectedTopics() {
        chipGroupProfile.removeAllViews();
        int purpleColor = ContextCompat.getColor(requireContext(), R.color.purple_primary);
        int lightPurple = ContextCompat.getColor(requireContext(), R.color.purple_light_bg);

        Account user = SessionManager.getInstance().getCurrentUser();
        if (user != null) {
            List<CategoryEnum> topics = user.getInterestedCat();
            for (CategoryEnum cat : topics) {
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
}
