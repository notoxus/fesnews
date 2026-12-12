package com.group3.fesnews.model;

import androidx.annotation.NonNull;
import androidx.room.PrimaryKey;

public class BookMark {
    @PrimaryKey
    @NonNull
    private String accountId;
    private String fesId;

    private long createdAt;
    private long latestUpdate;
}
