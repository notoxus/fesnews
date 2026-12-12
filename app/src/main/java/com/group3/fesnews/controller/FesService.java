package com.group3.fesnews.controller;

import android.content.Context;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.FestivalRepository;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.group3.fesnews.model.Invitation;
import com.group3.fesnews.model.News;
import com.group3.fesnews.model.Reminder;
import java.util.ArrayList;
import java.util.List;

public class FesService {
    private final FestivalRepository fesRepo;
    private static final List<Invitation> localInvitations = new ArrayList<>();
    private static final List<Reminder> localReminders = new ArrayList<>();

    public FesService() {
        this.fesRepo = null;
    }

    public FesService(FestivalRepository fesRepo) {
        this.fesRepo = fesRepo;
    }

    public void getFestivals(FilterCriteria crit, Callback<List<Festival>> callback) {
        if (fesRepo != null) fesRepo.getFestivals(crit, callback);
    }

    public void getFestivalById(String id, Callback<Festival> callback) {
        if (fesRepo != null) fesRepo.getFestivalById(id, callback);
    }

    public void getRelatedFestivals(Festival festival, Callback<List<Festival>> callback) {
        if (fesRepo != null) fesRepo.getRelatedFestivals(festival, callback);
    }

    public void addFestival(Festival festival, Callback<Void> callback) {
        if (fesRepo != null) fesRepo.addFestival(festival, callback);
    }

    public void updateFestival(Festival festival, Callback<Void> callback) {
        if (fesRepo != null) fesRepo.updateFestival(festival, callback);
    }

    public void deleteFestival(String id, Callback<Void> callback) {
        if (fesRepo != null) fesRepo.deleteFestival(id, callback);
    }

    public void syncRssNews(Callback<List<News>> callback) {}
    public void getPendingNews(Callback<List<News>> callback) {}
    public void approveNews(String newsId, Callback<Void> callback) {}
    public void shareFestival(Context context, Festival festival) {}

    public void sendInvitation(Invitation invitation, Callback<Void> callback) {
        localInvitations.add(invitation);
        if (callback != null) callback.onSuccess(null);
    }

    public void getInvitations(String receiverEmail, Callback<List<Invitation>> callback) {
        List<Invitation> result = new ArrayList<>();
        for (Invitation inv : localInvitations) {
            if (receiverEmail != null && receiverEmail.equalsIgnoreCase(inv.getReceiverEmail())) {
                result.add(inv);
            }
        }
        if (callback != null) callback.onSuccess(result);
    }

    public void saveOrUpdateReminder(Reminder reminder) {
        for (int i = 0; i < localReminders.size(); i++) {
            Reminder r = localReminders.get(i);
            if (r.getFesId().equals(reminder.getFesId()) && r.getAccountId().equals(reminder.getAccountId())) {
                localReminders.set(i, reminder);
                return;
            }
        }
        localReminders.add(reminder);
    }
}
