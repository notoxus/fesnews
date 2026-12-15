package com.group3.fesnews.controller;

import android.annotation.SuppressLint;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Base RecyclerView adapter holding a mutable list with common setData/getItemCount logic.
 */
public abstract class BaseListAdapter<T, VH extends RecyclerView.ViewHolder> extends RecyclerView.Adapter<VH> {
    protected final List<T> items = new ArrayList<>();

    @SuppressLint("NotifyDataSetChanged")
    public void setData(List<T> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
