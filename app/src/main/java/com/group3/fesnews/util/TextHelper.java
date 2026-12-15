package com.group3.fesnews.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Shared text normalization and search-matching helpers.
 */
public final class TextHelper {
    private TextHelper() {}

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    public static String trimOrDefault(String value, String fallback) {
        return isBlank(value) ? fallback : value.trim();
    }

    public static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .trim();
    }

    public static boolean containsWholeTerm(String normalizedText, String term) {
        for (String word : normalizedText.split("[^a-z0-9]+")) {
            if (word.equals(term)) return true;
        }
        return false;
    }

    /**
     * Matches space-separated normalized terms against a primary field (title/name)
     * and full searchable text. Short terms (< 3 chars) only match prefixes in the
     * primary field or whole words in the full text to avoid noisy substring hits.
     */
    public static boolean matchesSearchTerms(String keyword, String normalizedPrimary, String normalizedSearchable) {
        if (isBlank(keyword)) return true;
        for (String term : normalize(keyword).split("\\s+")) {
            if (term.isEmpty()) continue;
            boolean matches = term.length() < 3
                    ? normalizedPrimary.contains(term) || containsWholeTerm(normalizedSearchable, term)
                    : normalizedSearchable.contains(term);
            if (!matches) return false;
        }
        return true;
    }
}
