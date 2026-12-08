package com.group3.fesnews.controller;

import android.content.Context;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.db.FestivalRepository;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.group3.fesnews.model.Invitation;
import com.group3.fesnews.model.News;

import java.util.List;

public class FesService {
    private final FestivalRepository fesRepo;

    public FesService(FestivalRepository fesRepo) {
        this.fesRepo = fesRepo;
    }

    // Forward to repo
    public void getFestivals(FilterCriteria crit, Callback<List<Festival>> callback) {
        fesRepo.getFestivals(crit, callback);
    }

    public void getFestivalById(String id, Callback<Festival> callback) {
        fesRepo.getFestivalById(id, callback);
    }

    public void getRelatedFestivals(Festival festival, Callback<List<Festival>> callback) {
        fesRepo.getRelatedFestivals(festival, callback);
    }

    public void addFestival(Festival festival, Callback<Void> callback) {
        fesRepo.addFestival(festival, callback);
    }

    public void updateFestival(Festival festival, Callback<Void> callback) {
        fesRepo.updateFestival(festival, callback);
    }

    public void deleteFestival(String id, Callback<Void> callback) {
        fesRepo.deleteFestival(id, callback);
    }

    // News
    public void syncRssNews(Callback<List<News>> callback) {
        // TODO
    }

    public void getPendingNews(Callback<List<News>> callback) {
        // TODO
    }

    public void approveNews(String newsId, Callback<Void> callback) {
        // TODO
    }

    public void shareFestival(Context context, Festival festival) {
        // TODO
    }

    public void sendInvitation(Invitation invitation, Callback<Void> callback) {
        // TODO
    }

    public void getInvitations(String receiverEmail, Callback<List<Invitation>> callback) {
        // TODO
    }
}