package com.group3.fesnews.model;

public class FilterCriteria {
    private final String keyword;
    private final CategoryEnum category;
    private final String province;
    private final Long startDate;
    private final Long endDate;

    public String getKeyword() {
        return keyword;
    }

    public CategoryEnum getCategory() {
        return category;
    }

    public String getProvince() {
        return province;
    }

    public Long getStartDate() {
        return startDate;
    }

    public Long getEndDate() {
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
        private Long startDate;
        private Long endDate;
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
        public Builder setStartDate(Long startDate) {
            this.startDate = startDate;
            return this;
        }
        public Builder setEndDate(Long endDate) {
            this.endDate = endDate;
            return this;
        }
        public FilterCriteria build() {
            return new FilterCriteria(this);
        }
    }
}
