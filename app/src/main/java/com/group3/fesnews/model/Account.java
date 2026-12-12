package com.group3.fesnews.model;

import java.util.ArrayList;
import java.util.List;

public class Account {
    private String uid;
    private String username;
    private String name;
    private Role role;
    private String email;
    private String avatarUrl;
    private List<CategoryEnum> interestedCat;

    public Account() {
        this.interestedCat = new ArrayList<>();
    }

    public Account(String uid, String username, String name, Role role,
                   String email, String avatarUrl, List<CategoryEnum> interestedCat) {
        this.uid = uid;
        this.username = username;
        this.name = name;
        this.role = role;
        this.email = email;
        this.avatarUrl = avatarUrl;
        this.interestedCat = interestedCat != null ? interestedCat : new ArrayList<>();
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public List<CategoryEnum> getInterestedCat() {
        if (interestedCat == null) interestedCat = new ArrayList<>();
        return interestedCat;
    }

    public void setInterestedCat(List<CategoryEnum> interestedCat) {
        this.interestedCat = interestedCat;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
