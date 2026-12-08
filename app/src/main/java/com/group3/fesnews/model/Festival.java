package com.group3.fesnews.model;

import java.util.List;

public class Festival {
    private String id;
    private String name;
    private List<CategoryEnum> cat;
    private String province;
    private String address;
    private double latitude;
    private double longitude;
    private long startDate;
    private long endDate;
    private String description;
    private String imageUrl;
    private List<String> activities;
    private long updatedAt;
    public boolean isGoingOn(){
        return false;
    }
    public boolean isUpComing(){
        return false;
    }
}
