package com.group3.fesnews.model;

public class RssSource {
    private final String name;
    private final String url;
    private final boolean strictFilter;

    public RssSource(String name, String url, boolean strictFilter) {
        this.name = name;
        this.url = url;
        this.strictFilter = strictFilter;
    }

    public String getName() { return name; }
    public String getUrl() { return url; }
    public boolean isStrictFilter() { return strictFilter; }
}