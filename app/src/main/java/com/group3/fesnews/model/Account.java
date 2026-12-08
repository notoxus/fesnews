package com.group3.fesnews.model;

import java.util.List;

public class Account {
    private String uid;
    private String username;
    private String name;
    private String role;
    private List<CategoryEnum> interestedCat;
    private String avatarUrl;
    public boolean isAdmin(){
        return false;
    }
}
