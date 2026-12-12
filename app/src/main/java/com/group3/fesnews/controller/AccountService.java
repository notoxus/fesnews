package com.group3.fesnews.controller;

import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.Role;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AccountService {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public void login(String username, String password, Callback<Account> callback) {
        if ("admin".equalsIgnoreCase(username) && "123456".equals(password)) {
            Account admin = new Account("admin_01", "admin", "Quản trị viên", Role.ADMIN,
                    "admin@fesnews.vn", "", Arrays.asList(CategoryEnum.TRADITIONAL, CategoryEnum.TOURISM));
            SessionManager.getInstance().login(admin);
            callback.onSuccess(admin);
            return;
        }
        if ("hung".equalsIgnoreCase(username) && "123456".equals(password)) {
            Account user = new Account("user_hung", "hung", "Phạm Gia Hưng", Role.USER,
                    "hung@fesnews.vn", "", Arrays.asList(CategoryEnum.TRADITIONAL, CategoryEnum.FOOD));
            SessionManager.getInstance().login(user);
            callback.onSuccess(user);
            return;
        }

        db.collection("accounts")
                .whereEqualTo("username", username)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (!querySnapshot.isEmpty()) {
                        Account acc = querySnapshot.getDocuments().get(0).toObject(Account.class);
                        if (acc != null) {
                            SessionManager.getInstance().login(acc);
                            callback.onSuccess(acc);
                            return;
                        }
                    }
                    callback.onError(new Exception("Sai tài khoản hoặc mật khẩu!"));
                })
                .addOnFailureListener(callback::onError);
    }

    public void register(Account newAccount, String password, Callback<Account> callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("uid", newAccount.getUid());
        data.put("username", newAccount.getUsername());
        data.put("name", newAccount.getName());
        data.put("role", newAccount.getRole().name());
        data.put("email", newAccount.getEmail());
        data.put("avatarUrl", newAccount.getAvatarUrl());
        data.put("interestedCat", newAccount.getInterestedCat());
        data.put("password", password);

        db.collection("accounts").document(newAccount.getUid())
                .set(data)
                .addOnCompleteListener(task -> {
                    SessionManager.getInstance().login(newAccount);
                    callback.onSuccess(newAccount);
                });
    }

    public void updateInterestedCategories(Account account, List<CategoryEnum> categories, Callback<Void> callback) {
        account.setInterestedCat(categories);
        db.collection("accounts").document(account.getUid())
                .update("interestedCat", categories)
                .addOnCompleteListener(task -> {
                    if (callback != null) callback.onSuccess(null);
                });
    }
}
