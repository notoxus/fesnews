package com.group3.fesnews.db;

import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.List;

public class FirebaseFesRepo implements FestivalRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    @Override
    public void getFestivals(FilterCriteria crit, Callback<List<Festival>> callback) {
        // TODO
    }

    @Override
    public void getFestivalById(String id, Callback<Festival> callback) {
        // TODO
    }

    @Override
    public void getRelatedFestivals(Festival festival, Callback<List<Festival>> callback) {
        // TODO
    }

    @Override
    public void addFestival(Festival festival, Callback<Void> callback) {
        // TODO
    }

    @Override
    public void updateFestival(Festival festival, Callback<Void> callback) {
        // TODO
    }

    @Override
    public void deleteFestival(String id, Callback<Void> callback) {
        // TODO
    }
}