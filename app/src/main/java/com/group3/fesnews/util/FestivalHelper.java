package com.group3.fesnews.util;

import com.group3.fesnews.model.Festival;

/**
 * Shared helpers for extracting display fields from Festival models without
 * polluting POJO Firestore serialization.
 */
public final class FestivalHelper {
    public static final String DEFAULT_PROVINCE = "Việt Nam";

    private FestivalHelper() {}

    public static String getProvince(Festival festival) {
        if (festival == null || festival.getLocation() == null
                || festival.getLocation().getAddress() == null) {
            return null;
        }
        return festival.getLocation().getAddress().getProvince();
    }

    public static String getProvinceOrDefault(Festival festival, String fallback) {
        return TextHelper.trimOrDefault(getProvince(festival), fallback);
    }
}
