package com.group3.fesnews;

import android.app.Application;
import com.group3.fesnews.db.DatabaseClient;

public class FestivalApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        DatabaseClient.initialize(this);
    }
}
