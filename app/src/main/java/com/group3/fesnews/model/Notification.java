package com.group3.fesnews.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity
public class Notification {
   @PrimaryKey
   @NonNull
    private String id;

    private String accountId;
    private String fesId;
    private String title;
    private String message;
    private long scheduleAt;
    private boolean isSent;

}
