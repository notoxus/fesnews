package com.group3.fesnews.controller;

import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.News;

import java.util.List;

public class NewsService {
    private FirebaseFirestore db;
    private RssParser rssParser;

    public void syncRssNews(Callback<List<News>> callback) {
    }

    public void getPendingNews(Callback<List<News>> callback) {
    }
    public void approveNews(String newId, Callback<Void> callback) {
    }


    public void getApprovedNews(Callback<List<News>> callback) {
    }


    public void rejectNews(String newId, Callback<Void> callback){

    }
}


