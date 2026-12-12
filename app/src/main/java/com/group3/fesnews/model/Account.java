package com.group3.fesnews.model;

import java.util.List;

public class Account {
    private String uid;
    private String username;
    private String name;
    private Role role;
    private String email;
    private String avatarUrl;
    private List<CategoryEnum> interestedCat;

    public Account(String uid, String username, String name, Role role,
                   String email, String avatarUrl, List<CategoryEnum> interestedCat) {
        this.uid = uid;
        this.username = username;
        this.name = name;
        this.role = role;
        this.email = email;
        this.avatarUrl = avatarUrl;
        this.interestedCat = interestedCat;
    }
}
