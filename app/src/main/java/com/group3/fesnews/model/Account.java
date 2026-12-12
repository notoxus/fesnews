package com.group3.fesnews.model;

import java.util.ArrayList;
import java.util.List;

public class Account {
    private String uid;
    private String username;
    private String name;
    private String role;
    private List<CategoryEnum> interestedCat;
    private String avatarUrl;

    public Account() {
        this.interestedCat = new ArrayList<>();
    }

    public Account(String uid, String username, String name, String role, List<CategoryEnum> interestedCat, String avatarUrl) {
        this.uid = uid;
        this.username = username;
        this.name = name;
        this.role = role;
        this.interestedCat = interestedCat != null ? interestedCat : new ArrayList<>();
        this.avatarUrl = avatarUrl;
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public List<CategoryEnum> getInterestedCat() {
        if (interestedCat == null) interestedCat = new ArrayList<>();
        return interestedCat;
    }
    public void setInterestedCat(List<CategoryEnum> interestedCat) { this.interestedCat = interestedCat; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
