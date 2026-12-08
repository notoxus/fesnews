package com.group3.fesnews.db;

import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;

import java.util.List;

public interface FestivalRepository {
    void getFestivals(FilterCriteria crit, Callback<List<Festival>> callback);
    void getFestivalById(String id, Callback<Festival> callback);
    void getRelatedFestivals(Festival festival, Callback<List<Festival>> callback);

    void addFestival(Festival festival, Callback<Void> callback);
    void updateFestival(Festival festival, Callback<Void> callback);
    void deleteFestival(String id, Callback<Void> callback);
}