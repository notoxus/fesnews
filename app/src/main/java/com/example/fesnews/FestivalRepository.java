package com.example.fesnews;

import java.util.List;

public interface FestivalRepository {
    void getFestivals(FilterCriteria crit, Callback<List<Festival>> callback);
    void getFestivalById(String id, Callback<Festival> callback);
    void getRelatedFestivals(Festival festival, Callback<List<Festival>> callback);

    void addFestival(Festival festival, Callback<Void> callback);
    void updateFestival(Festival festival, Callback<Void> callback);
    void deleteFestival(String id, Callback<Void> callback);
}