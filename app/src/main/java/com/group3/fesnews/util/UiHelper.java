package com.group3.fesnews.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.EditText;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.group3.fesnews.R;
import com.group3.fesnews.model.CategoryEnum;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared UI helpers for window insets, input extraction, and category chips.
 */
public final class UiHelper {
    private UiHelper() {}

    public static void applySystemBarInsets(View root, boolean includeTop) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, includeTop ? bars.top : 0, bars.right, bars.bottom);
            return insets;
        });
    }

    public static String textOf(EditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    public static List<Chip> populateCategoryTopicChips(
            Context context, ChipGroup group, List<CategoryEnum> selectedCategories) {
        group.removeAllViews();
        List<Chip> chips = new ArrayList<>();
        int purple = ContextCompat.getColor(context, R.color.purple_primary);
        int lightPurple = ContextCompat.getColor(context, R.color.purple_light_bg);
        int border = ContextCompat.getColor(context, R.color.purple_border);
        int textPrimary = ContextCompat.getColor(context, R.color.text_primary);
        int white = ContextCompat.getColor(context, R.color.white);

        ColorStateList bgStates = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{lightPurple, white}
        );
        ColorStateList strokeStates = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{purple, border}
        );
        ColorStateList textStates = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{purple, textPrimary}
        );

        for (CategoryEnum cat : CategoryEnum.values()) {
            Chip chip = new Chip(context);
            chip.setText(cat.getDisplayName());
            chip.setTag(cat);
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setCheckedIconVisible(true);
            chip.setCheckedIconTint(ColorStateList.valueOf(purple));
            chip.setChipBackgroundColor(bgStates);
            chip.setChipStrokeColor(strokeStates);
            chip.setChipStrokeWidth(2f);
            chip.setTextColor(textStates);
            chip.setChecked(selectedCategories != null && selectedCategories.contains(cat));
            group.addView(chip);
            chips.add(chip);
        }
        return chips;
    }

    public static List<CategoryEnum> collectSelectedCategories(List<Chip> chips) {
        List<CategoryEnum> selected = new ArrayList<>();
        for (Chip c : chips) {
            if (c.isChecked() && c.getTag() instanceof CategoryEnum) {
                selected.add((CategoryEnum) c.getTag());
            }
        }
        return selected;
    }
}
