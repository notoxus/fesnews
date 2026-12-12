package com.group3.fesnews.view;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.AccountService;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import java.util.ArrayList;
import java.util.List;

public class SelectTopicActivity extends AppCompatActivity {
    private final AccountService accountService = new AccountService();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_select_topic);

        ChipGroup chipGroup = findViewById(R.id.chipGroupTopics);
        Button btnFinish = findViewById(R.id.btnFinishTopics);

        int purpleColor = ContextCompat.getColor(this, R.color.purple_primary);
        int lightPurpleBg = ContextCompat.getColor(this, R.color.purple_light_bg);

        Account currentUser = SessionManager.getInstance().getCurrentUser();
        List<CategoryEnum> currentSelected = currentUser != null ? currentUser.getInterestedCat() : new ArrayList<>();

        for (CategoryEnum category : CategoryEnum.values()) {
            Chip chip = new Chip(this);
            chip.setText(category.getDisplayName());
            chip.setTag(category);
            chip.setCheckable(true);
            chip.setChecked(currentSelected.contains(category));
            chip.setTextColor(purpleColor);
            chip.setChipBackgroundColor(ColorStateList.valueOf(lightPurpleBg));
            chip.setCheckedIconTint(ColorStateList.valueOf(purpleColor));
            chip.setChipStrokeColor(ColorStateList.valueOf(purpleColor));
            chip.setChipStrokeWidth(2f);
            chipGroup.addView(chip);
        }

        btnFinish.setOnClickListener(v -> {
            List<CategoryEnum> selectedCategories = new ArrayList<>();
            for (int i = 0; i < chipGroup.getChildCount(); i++) {
                Chip chip = (Chip) chipGroup.getChildAt(i);
                if (chip.isChecked()) {
                    selectedCategories.add((CategoryEnum) chip.getTag());
                }
            }

            if (selectedCategories.isEmpty()) {
                Toast.makeText(this, "Vui lòng chọn ít nhất 1 chủ đề lễ hội!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (currentUser != null) {
                accountService.updateInterestedCategories(currentUser, selectedCategories, null);
            }

            Toast.makeText(this, "Đã lưu " + selectedCategories.size() + " chủ đề yêu thích!", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, MainActivity.class));
            finishAffinity();
        });
    }
}
