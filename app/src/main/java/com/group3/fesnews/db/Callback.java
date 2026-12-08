package com.group3.fesnews.db;

public interface Callback<T> {
    void onSuccess(T result);
    void onError(Exception e);
}