package com.group3.fesnews.controller;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.Role;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AccountService {
    private static final String COLLECTION_USERS = "users";

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final SharedPreferences prefs;

    public AccountService(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences("user_profiles", Context.MODE_PRIVATE);
    }

    public void restoreSession() {
        restoreSession(null);
    }

    public void restoreSession(Callback<Account> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onSuccess(null);
            return;
        }

        Account cachedAccount = getOrCreateLocalAccount(user, null, null);
        cachedAccount.setRole(Role.USER);
        saveLocalAccount(cachedAccount);
        SessionManager.getInstance().login(cachedAccount);

        db.collection(COLLECTION_USERS).document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    Account account = doc.exists()
                            ? parseAccount(doc, user)
                            : getOrCreateLocalAccount(user, null, null);
                    if (!doc.exists()) {
                        // Chỉ role trong document Firestore mới được phép cấp quyền admin.
                        account.setRole(Role.USER);
                        db.collection(COLLECTION_USERS).document(user.getUid()).set(account);
                    }
                    saveLocalAccount(account);
                    SessionManager.getInstance().login(account);
                    if (callback != null) callback.onSuccess(account);
                })
                .addOnFailureListener(error -> {
                    // Cache chỉ dùng để vào app ở quyền USER nếu Firestore chưa truy cập được.
                    Account account = getOrCreateLocalAccount(user, null, null);
                    account.setRole(Role.USER);
                    saveLocalAccount(account);
                    SessionManager.getInstance().login(account);
                    if (callback != null) callback.onSuccess(account);
                });
    }

    // Đăng nhập bằng Email HOẶC Username
    public void login(String emailOrUsername, String password, Callback<Account> callback) {
        String input = emailOrUsername != null ? emailOrUsername.trim() : "";
        if (input.isEmpty()) {
            callback.onError(new Exception("Vui lòng nhập email hoặc tên đăng nhập!"));
            return;
        }

        if (input.contains("@")) {
            signInWithEmail(input, password, callback);
        } else {
            String cleanUsername = input.toLowerCase(Locale.ROOT);
            db.collection(COLLECTION_USERS)
                    .whereEqualTo("username", cleanUsername)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(snap -> {
                        if (snap.isEmpty()) {
                            callback.onError(new Exception("Tên đăng nhập hoặc mật khẩu không đúng!"));
                            return;
                        }
                        String email = snap.getDocuments().get(0).getString("email");
                        if (email == null || email.isEmpty()) {
                            callback.onError(new Exception("Tài khoản chưa liên kết email!"));
                            return;
                        }
                        signInWithEmail(email, password, callback);
                    })
                    .addOnFailureListener(e -> callback.onError(new Exception("Lỗi kết nối máy chủ!")));
        }
    }

    private void signInWithEmail(String email, String password, Callback<Account> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult ->
                        completeAuthentication(authResult.getUser(), null, null, callback, "Đăng nhập thất bại!"))
                .addOnFailureListener(e ->
                        callback.onError(new Exception("Tài khoản hoặc mật khẩu không đúng!")));
    }

    // Đăng ký (kiểm tra trùng username trên Firestore trước)
    public void register(String fullName, String username, String email, String password, Callback<Account> callback) {
        String cleanUsername = username != null ? username.trim().toLowerCase(Locale.ROOT) : "";
        String cleanEmail = email != null ? email.trim() : "";
        if (cleanUsername.isEmpty()) {
            callback.onError(new Exception("Vui lòng nhập tên đăng nhập!"));
            return;
        }
        if (cleanEmail.isEmpty()) {
            callback.onError(new Exception("Vui lòng nhập email!"));
            return;
        }

        db.collection(COLLECTION_USERS)
                .whereEqualTo("username", cleanUsername)
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    if (!snap.isEmpty()) {
                        callback.onError(new Exception("Tên đăng nhập đã được sử dụng!"));
                        return;
                    }
                    createFirebaseUser(fullName, cleanUsername, cleanEmail, password, callback);
                })
                .addOnFailureListener(callback::onError);
    }

    private void createFirebaseUser(String fullName, String cleanUsername, String email,
                                    String password, Callback<Account> callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user == null) {
                        callback.onError(new Exception("Tạo tài khoản không thành công!"));
                        return;
                    }
                    UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                            .setDisplayName(fullName)
                            .build();
                    user.updateProfile(profileUpdates);
                    completeAuthentication(user, fullName, cleanUsername, callback, "Tạo tài khoản không thành công!");
                })
                .addOnFailureListener(callback::onError);
    }

    // Đăng nhập Google
    public void loginWithGoogle(String idToken, Callback<Account> callback) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        auth.signInWithCredential(credential)
                .addOnSuccessListener(authResult ->
                        completeAuthentication(authResult.getUser(), null, null, callback, "Đăng nhập Google thất bại!"))
                .addOnFailureListener(callback::onError);
    }

    public void updateProfile(String newName, String newAvatarUrl, Callback<Account> callback) {
        FirebaseUser user = auth.getCurrentUser();
        Account current = SessionManager.getInstance().getCurrentUser();
        if (user == null || current == null) {
            if (callback != null) callback.onError(new Exception("Bạn chưa đăng nhập!"));
            return;
        }

        UserProfileChangeRequest.Builder builder = new UserProfileChangeRequest.Builder()
                .setDisplayName(newName);
        if (newAvatarUrl != null && !newAvatarUrl.isEmpty()) {
            builder.setPhotoUri(Uri.parse(newAvatarUrl));
        }

        user.updateProfile(builder.build())
                .addOnSuccessListener(unused -> {
                    current.setName(newName);
                    if (newAvatarUrl != null && !newAvatarUrl.isEmpty()) {
                        current.setAvatarUrl(newAvatarUrl);
                    }
                    saveLocalAccount(current);
                    db.collection(COLLECTION_USERS).document(current.getUid()).set(current);
                    if (callback != null) callback.onSuccess(current);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    public void updateInterestedCategories(Account account, List<CategoryEnum> categories, Callback<Void> callback) {
        account.setInterestedCat(categories);
        saveLocalAccount(account);
        db.collection(COLLECTION_USERS).document(account.getUid()).set(account);
        if (callback != null) callback.onSuccess(null);
    }

    public void sendPasswordReset(String email, Callback<Void> callback) {
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }

    public void logout() {
        auth.signOut();
        SessionManager.getInstance().logout();
    }

    private void completeAuthentication(FirebaseUser user, String customName, String customUsername,
                                        Callback<Account> callback, String missingUserMessage) {
        if (user == null) {
            callback.onError(new Exception(missingUserMessage));
            return;
        }

        String uid = user.getUid();
        db.collection(COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        finishAuthentication(parseAccount(doc, user), callback);
                        return;
                    }

                    Account account = buildNewAccount(user, customName, customUsername);
                    db.collection(COLLECTION_USERS).document(uid).set(account)
                            .addOnSuccessListener(unused -> finishAuthentication(account, callback))
                            .addOnFailureListener(error -> {
                                account.setRole(Role.USER);
                                finishAuthentication(account, callback);
                            });
                })
                .addOnFailureListener(e -> {
                    // Không dùng role admin trong cache nếu chưa xác nhận được từ Firestore.
                    Account fallback = getOrCreateLocalAccount(user, customName, customUsername);
                    fallback.setRole(Role.USER);
                    saveLocalAccount(fallback);
                    SessionManager.getInstance().login(fallback);
                    callback.onSuccess(fallback);
                });
    }

    private void finishAuthentication(Account account, Callback<Account> callback) {
        saveLocalAccount(account);
        SessionManager.getInstance().login(account);
        callback.onSuccess(account);
    }

    private Account parseAccount(DocumentSnapshot doc, FirebaseUser user) {
        String uid = doc.getId();
        String email = doc.getString("email");
        if (email == null || email.isEmpty()) {
            email = user.getEmail() != null ? user.getEmail() : "";
        }

        String defaultUsername = email.contains("@")
                ? email.substring(0, email.indexOf("@")).toLowerCase(Locale.ROOT)
                : "user";
        String username = doc.getString("username");
        if (username == null || username.isEmpty()) username = defaultUsername;

        String name = doc.getString("name");
        if (name == null || name.isEmpty()) {
            name = (user.getDisplayName() != null && !user.getDisplayName().isEmpty())
                    ? user.getDisplayName() : username;
        }

        String avatarUrl = doc.getString("avatarUrl");
        if (avatarUrl == null) {
            avatarUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";
        }

        Role role = Role.USER;
        String roleStr = doc.getString("role");
        if (roleStr != null) {
            try {
                role = Role.valueOf(roleStr.trim().toUpperCase(Locale.ROOT));
            } catch (Exception ignored) {}
        }

        List<CategoryEnum> cats = new ArrayList<>();
        Object rawCats = doc.get("interestedCat");
        if (rawCats instanceof List<?>) {
            for (Object item : (List<?>) rawCats) {
                if (item != null) {
                    try {
                        cats.add(CategoryEnum.valueOf(item.toString()));
                    } catch (Exception ignored) {}
                }
            }
        }

        return new Account(uid, username, name, role, email, avatarUrl, cats);
    }

    private Account buildNewAccount(FirebaseUser user, String customName, String customUsername) {
        String uid = user.getUid();
        String email = user.getEmail() != null ? user.getEmail() : "";
        String defaultUsername = email.contains("@")
                ? email.substring(0, email.indexOf("@")).toLowerCase(Locale.ROOT)
                : "user";

        String username = (customUsername != null && !customUsername.isEmpty())
                ? customUsername.trim().toLowerCase(Locale.ROOT)
                : defaultUsername;

        String name = (customName != null && !customName.isEmpty())
                ? customName
                : (user.getDisplayName() != null && !user.getDisplayName().isEmpty() ? user.getDisplayName() : username);

        String avatarUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";
        return new Account(uid, username, name, Role.USER, email, avatarUrl, new ArrayList<>());
    }

    // --- Save and read account - SharedPreferences ---
    private Account getOrCreateLocalAccount(FirebaseUser user, String customName, String customUsername) {
        String uid = user.getUid();
        String email = user.getEmail() != null ? user.getEmail() : "";

        if (prefs.contains(uid + "_username")) {
            String username = prefs.getString(uid + "_username", "");
            String name = prefs.getString(uid + "_name", "");
            String roleStr = prefs.getString(uid + "_role", Role.USER.name());
            String avatarUrl = prefs.getString(uid + "_avatar", "");
            List<CategoryEnum> cats = decodeCategories(prefs.getString(uid + "_cats", ""));

            Role role;
            try {
                role = Role.valueOf(roleStr);
            } catch (Exception e) {
                role = Role.USER;
            }
            return new Account(uid, username, name, role, email, avatarUrl, cats);
        }

        Account newAcc = buildNewAccount(user, customName, customUsername);
        saveLocalAccount(newAcc);
        return newAcc;
    }

    private void saveLocalAccount(Account acc) {
        String uid = acc.getUid();
        prefs.edit()
                .putString(uid + "_username", acc.getUsername())
                .putString(uid + "_name", acc.getName())
                .putString(uid + "_role", acc.getRole() != null ? acc.getRole().name() : Role.USER.name())
                .putString(uid + "_avatar", acc.getAvatarUrl() != null ? acc.getAvatarUrl() : "")
                .putString(uid + "_cats", encodeCategories(acc.getInterestedCat()))
                .apply();
    }

    private String encodeCategories(List<CategoryEnum> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i).name());
        }
        return sb.toString();
    }

    private List<CategoryEnum> decodeCategories(String raw) {
        List<CategoryEnum> list = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return list;
        for (String item : raw.split(",")) {
            try {
                list.add(CategoryEnum.valueOf(item));
            } catch (Exception ignored) {}
        }
        return list;
    }
}
