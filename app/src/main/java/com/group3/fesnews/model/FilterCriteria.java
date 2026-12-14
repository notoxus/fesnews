package com.group3.fesnews.model;

import java.text.Normalizer;
import java.util.Locale;

public class FilterCriteria {
    
    private final String keyword;
    private final CategoryEnum category;
    private final String province;
    private final long startDate;
    private final long endDate;

    // Constructor chỉ được gọi thông qua Builder
    private FilterCriteria(Builder builder) {

        this.keyword = builder.keyword;
        this.category = builder.category;
        this.province = builder.province;
        this.startDate = builder.startDate;
        this.endDate = builder.endDate;
    }

    // Getters
    public String getKeyword() {
        return keyword;
    }

    public CategoryEnum getCategory() {
        return category;
    }

    public String getProvince() {
        return province;
    }

    public long getStartDate() {
        return startDate;
    }

    public long getEndDate() {
        return endDate;
    }

    // Kiểm tra khoảng thời gian
    public boolean isValidDateRange() {
        return startDate <= endDate;
    }

    /** Higher scores mean a closer keyword match; filter fields remain conjunctive. */
    public int relevanceScore(Festival festival) {
        if (festival == null || keyword == null || keyword.trim().isEmpty()) return 0;

        String query = normalize(keyword);
        String name = normalize(festival.getName() == null ? "" : festival.getName());
        String description = normalize(festival.getDescription() == null ? "" : festival.getDescription());
        String searchable = buildSearchableText(festival);
        String[] terms = query.split("\\s+");

        int score = 0;
        if (name.equals(query)) score += 10000;
        else if (name.contains(query)) score += 5000;

        for (String term : terms) {
            if (term.isEmpty()) continue;
            if (name.contains(term) || containsWholeTerm(name, term)) {
                score += 1000;
            } else if (description.contains(term)) {
                score += 300;
            } else if (containsWholeTerm(searchable, term)) {
                score += 100;
            } else if (searchable.contains(term)) {
                score += 50;
            }
        }
        return score;
    }

    // Kiểm tra lễ hội có thỏa mãn điều kiện lọc không
    public boolean matches(Festival festival) {

        if (festival == null) {
            return false;
        }

        // Lọc theo từ khóa trên tên, mô tả, địa điểm, danh mục và hoạt động.
        if (keyword != null && !keyword.trim().isEmpty()) {
            String searchableText = buildSearchableText(festival);
            String festivalName = normalize(festival.getName() == null ? "" : festival.getName());
            String[] terms = normalize(keyword).split("\\s+");
            for (String term : terms) {
                // Allow a short prefix in the festival name, but only a whole word
                // elsewhere. This keeps "cu" from matching the common word "của"
                // while still allowing terms such as "lễ" from the description.
                boolean matches = term.length() < 3
                        ? festivalName.contains(term) || containsWholeTerm(searchableText, term)
                        : searchableText.contains(term);
                if (!term.isEmpty() && !matches) {
                    return false;
                }
            }
        }

        // Lọc theo danh mục
        if (category != null &&
                festival.getCat() != category) {
            return false;
        }

        // Lọc theo tỉnh/thành phố
        if (province != null && !province.trim().isEmpty()) {

            if (festival.getLocation() == null ||
                    festival.getLocation().getAddress() == null) {
                return false;
            }

            String festivalProvince =
                    festival.getLocation()
                            .getAddress()
                            .getProvince();

            if (festivalProvince == null ||
                    !normalize(festivalProvince).contains(normalize(province))) {
                return false;
            }
        }

        // Lọc theo khoảng thời gian:
        // Festival giao với khoảng ngày tìm kiếm
        if (festival.getStartDate() > endDate ||
                festival.getEndDate() < startDate) {
            return false;
        }

        return true;
    }

    private String buildSearchableText(Festival festival) {
        StringBuilder text = new StringBuilder();
        append(text, festival.getName());
        append(text, festival.getDescription());

        if (festival.getCat() != null) {
            append(text, festival.getCat().name());
            append(text, festival.getCat().getDisplayName());
        }

        if (festival.getLocation() != null) {
            append(text, festival.getLocation().getGgPlace());
            if (festival.getLocation().getAddress() != null) {
                Address address = festival.getLocation().getAddress();
                append(text, address.getHouseNum());
                append(text, address.getStreet());
                append(text, address.getWard());
                append(text, address.getDistrict());
                append(text, address.getProvince());
            }
        }

        if (festival.getActivities() != null) {
            for (FesActivity activity : festival.getActivities()) {
                if (activity != null) {
                    append(text, activity.getName());
                    append(text, activity.getDescription());
                }
            }
        }
        return normalize(text.toString());
    }

    private void append(StringBuilder text, String value) {
        if (value != null && !value.trim().isEmpty()) {
            text.append(value).append(' ');
        }
    }

    private String normalize(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replace('đ', 'd');
        return normalized.trim();
    }

    private boolean containsWholeTerm(String text, String term) {
        for (String word : text.split("[^a-z0-9]+")) {
            if (word.equals(term)) return true;
        }
        return false;
    }

    // Builder Design Pattern
    public static class Builder {

        private String keyword;
        private CategoryEnum category;
        private String province;

        private long startDate = 0L;
        private long endDate = Long.MAX_VALUE;

        public Builder setKeyword(String keyword) {
            this.keyword = keyword;
            return this;
        }

        public Builder setCategory(CategoryEnum category) {
            this.category = category;
            return this;
        }

        public Builder setProvince(String province) {
            this.province = province;
            return this;
        }

        public Builder setStartDate(long startDate) {
            this.startDate = startDate;
            return this;
        }

        public Builder setEndDate(long endDate) {
            this.endDate = endDate;
            return this;
        }

        public Builder setDateRange(
                long startDate,
                long endDate
        ) {
            this.startDate = startDate;
            this.endDate = endDate;
            return this;
        }

        public FilterCriteria build() {

            if (startDate > endDate) {
                throw new IllegalArgumentException(
                        "Ngày bắt đầu phải nhỏ hơn hoặc bằng ngày kết thúc"
                );
            }

            return new FilterCriteria(this);
        }
    }
}
