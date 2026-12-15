package com.group3.fesnews.model;

import com.group3.fesnews.util.DateTimeHelper;

import java.util.Calendar;

public class FesActivity {
    private String id;
    private String name;
    private String description;
    private String venue;
    private long startTime;
    private long endTime;

    public FesActivity() {}

    public FesActivity(String id, String name, String description, long startTime, long endTime) {
        this(id, name, description, null, startTime, endTime);
    }

    public FesActivity(String id, String name, String description, String venue,
                       long startTime, long endTime) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.venue = venue;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }

    public long getStartTime() { return startTime; }
    public void setStartTime(long startTime) { this.startTime = startTime; }

    public long getEndTime() { return endTime; }
    public void setEndTime(long endTime) { this.endTime = endTime; }

    /** Hoạt động diễn ra cả ngày: bắt đầu 00:00 và kết thúc hết ngày. */
    public boolean isAllDay() {
        if (startTime <= 0 || !DateTimeHelper.isSameDay(startTime, endTime)) return false;
        Calendar start = Calendar.getInstance();
        start.setTimeInMillis(startTime);
        Calendar end = Calendar.getInstance();
        end.setTimeInMillis(endTime);
        return start.get(Calendar.HOUR_OF_DAY) == 0
                && start.get(Calendar.MINUTE) == 0
                && end.get(Calendar.HOUR_OF_DAY) >= 23;
    }
}
