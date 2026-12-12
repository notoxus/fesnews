package com.group3.fesnews.model;

public class FilterCriteria {
    private final String keyword;
    private final CategoryEnum category;
    private final String province;
    private final long startDate;
    private final long endDate;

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

    public FilterCriteria(Builder builder) {
        this.keyword = builder.keyword;
        this.category = builder.category;
        this.province = builder.province;
        this.startDate = builder.startDate;
        this.endDate = builder.endDate;
    }

    public static class Builder {
        private String keyword;
        private CategoryEnum category;
        private String province;
        private long startDate = 0;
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
        public FilterCriteria build() {
            return new FilterCriteria(this);
        }
    }
}
