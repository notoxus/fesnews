package com.group3.fesnews.util;

import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.tasks.Task;
import com.group3.fesnews.db.Callback;

/**
 * Shared helpers for Firebase Task and async Callback delivery.
 */
public final class AsyncHelper {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AsyncHelper() {}

    public static void bindVoidTask(Task<Void> task, Callback<Void> callback) {
        task.addOnSuccessListener(unused -> notifySuccess(callback, null))
                .addOnFailureListener(e -> notifyError(callback, e));
    }

    public static <T> void notifySuccess(Callback<T> callback, T result) {
        if (callback != null) callback.onSuccess(result);
    }

    public static <T> void notifyError(Callback<T> callback, Exception error) {
        if (callback != null) callback.onError(error);
    }

    public static <T> void deliver(Callback<T> callback, T result, Exception error) {
        if (callback == null) return;
        MAIN.post(() -> {
            if (error == null) callback.onSuccess(result);
            else callback.onError(error);
        });
    }

    public static void post(Runnable action) {
        if (action != null) MAIN.post(action);
    }
}
