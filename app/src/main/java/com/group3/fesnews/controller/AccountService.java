package com.group3.fesnews.controller;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import android.util.Patterns;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.Role;
import com.group3.fesnews.util.AsyncHelper;
import com.group3.fesnews.util.TextHelper;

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

    public void restoreSession(Callback<Account> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onSuccess(null);
            return;
        }

        Account cachedAccount = getOrCreateLocalAccount(user, null, null);
        cachedAccount.setRole(Role.USER);
        finishAuthentication(cachedAccount, null);

        db.collection(COLLECTION_USERS).document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    Account account = doc.exists()
                            ? parseAccount(doc, user)
                            : getOrCreateLocalAccount(user, null, null);
                    if (!doc.exists()) {
                        // grant permissions only on Firestore
                        account.setRole(Role.USER);
                        db.collection(COLLECTION_USERS).document(user.getUid()).set(account);
                    }
                    finishAuthentication(account, callback);
                })
                .addOnFailureListener(error -> {
                    // Cache: in role user otherwise we don't have access to firestore
                    Account account = getOrCreateLocalAccount(user, null, null);
                    account.setRole(Role.USER);
                    finishAuthentication(account, callback);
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

    public static class ProfileUpdateResult {
        private final Account account;
        private final String notice;

        public ProfileUpdateResult(Account account, String notice) {
            this.account = account;
            this.notice = notice;
        }

        public Account getAccount() {
            return account;
        }

        public String getNotice() {
            return notice;
        }
    }

    public void updateProfile(String newName, String newAvatarUrl, Callback<Account> callback) {
        Account current = SessionManager.getInstance().getCurrentUser();
        if (current == null) {
            AsyncHelper.notifyError(callback, new Exception("Bạn chưa đăng nhập!"));
            return;
        }
        updateFullProfile(
                newName,
                current.getUsername(),
                current.getEmail(),
                newAvatarUrl != null ? newAvatarUrl : current.getAvatarUrl(),
                current.getInterestedCat(),
                new Callback<ProfileUpdateResult>() {
                    @Override
                    public void onSuccess(ProfileUpdateResult result) {
                        AsyncHelper.notifySuccess(callback, result.getAccount());
                    }

                    @Override
                    public void onError(Exception e) {
                        AsyncHelper.notifyError(callback, e);
                    }
                });
    }

    /**
     * Updates all editable Account attributes except role (name, username, email, avatarUrl, interestedCat).
     */
    public void updateFullProfile(
            String newName,
            String newUsername,
            String newEmail,
            String newAvatarUrl,
            List<CategoryEnum> interestedCategories,
            Callback<ProfileUpdateResult> callback) {
        FirebaseUser user = auth.getCurrentUser();
        Account current = SessionManager.getInstance().getCurrentUser();
        if (user == null || current == null) {
            AsyncHelper.notifyError(callback, new Exception("Bạn chưa đăng nhập!"));
            return;
        }

        String cleanName = TextHelper.trimOrEmpty(newName);
        String cleanUsername = TextHelper.trimOrEmpty(newUsername).toLowerCase(Locale.ROOT);
        String cleanEmail = TextHelper.trimOrEmpty(newEmail);
        String cleanAvatar = TextHelper.trimOrEmpty(newAvatarUrl);
        List<CategoryEnum> cleanCategories = interestedCategories != null
                ? new ArrayList<>(interestedCategories) : new ArrayList<>();

        if (cleanName.isEmpty()) {
            AsyncHelper.notifyError(callback, new Exception("Vui lòng nhập họ và tên!"));
            return;
        }
        if (cleanUsername.isEmpty() || cleanUsername.contains("@") || cleanUsername.matches(".*\\s+.*")) {
            AsyncHelper.notifyError(callback, new Exception("Tên đăng nhập không hợp lệ (không chứa khoảng trắng hoặc @)!"));
            return;
        }
        if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            AsyncHelper.notifyError(callback, new Exception("Địa chỉ email không hợp lệ!"));
            return;
        }
        if (cleanCategories.isEmpty()) {
            AsyncHelper.notifyError(callback, new Exception("Vui lòng chọn ít nhất 1 chủ đề quan tâm!"));
            return;
        }

        if (cleanUsername.equals(current.getUsername())) {
            persistFullProfile(user, current, cleanName, cleanUsername, cleanEmail, cleanAvatar, cleanCategories, callback);
            return;
        }

        db.collection(COLLECTION_USERS)
                .whereEqualTo("username", cleanUsername)
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    if (!snap.isEmpty() && !snap.getDocuments().get(0).getId().equals(current.getUid())) {
                        AsyncHelper.notifyError(callback, new Exception("Tên đăng nhập đã được sử dụng!"));
                        return;
                    }
                    persistFullProfile(user, current, cleanName, cleanUsername, cleanEmail, cleanAvatar, cleanCategories, callback);
                })
                .addOnFailureListener(e -> AsyncHelper.notifyError(callback, new Exception("Lỗi kiểm tra tên đăng nhập: " + e.getMessage())));
    }

    private void persistFullProfile(
            FirebaseUser user,
            Account current,
            String cleanName,
            String cleanUsername,
            String cleanEmail,
            String cleanAvatar,
            List<CategoryEnum> cleanCategories,
            Callback<ProfileUpdateResult> callback) {
        UserProfileChangeRequest.Builder builder = new UserProfileChangeRequest.Builder()
                .setDisplayName(cleanName);
        if (cleanAvatar.isEmpty()) {
            builder.setPhotoUri(null);
        } else if ((cleanAvatar.startsWith("http://") || cleanAvatar.startsWith("https://"))
                && cleanAvatar.length() < 1024) {
            builder.setPhotoUri(Uri.parse(cleanAvatar));
        }

        user.updateProfile(builder.build())
                .addOnSuccessListener(unused -> {
                    current.setName(cleanName);
                    current.setUsername(cleanUsername);
                    current.setAvatarUrl(cleanAvatar);
                    current.setInterestedCat(cleanCategories);

                    db.collection(COLLECTION_USERS).document(current.getUid()).set(current)
                            .addOnSuccessListener(saved -> {
                                saveLocalAccount(current);
                                SessionManager.getInstance().login(current);
                                handleEmailUpdateIfChanged(user, current, cleanEmail, callback);
                            })
                            .addOnFailureListener(e -> AsyncHelper.notifyError(callback, e));
                })
                .addOnFailureListener(e -> AsyncHelper.notifyError(callback, e));
    }

    private void handleEmailUpdateIfChanged(
            FirebaseUser user,
            Account current,
            String cleanEmail,
            Callback<ProfileUpdateResult> callback) {
        String currentEmail = !TextHelper.isBlank(user.getEmail())
                ? user.getEmail().trim()
                : TextHelper.trimOrEmpty(current.getEmail());
        if (cleanEmail.equalsIgnoreCase(currentEmail)) {
            AsyncHelper.notifySuccess(callback, new ProfileUpdateResult(current, null));
            return;
        }

        user.verifyBeforeUpdateEmail(cleanEmail)
                .addOnSuccessListener(unused -> AsyncHelper.notifySuccess(callback, new ProfileUpdateResult(
                        current,
                        "Đã lưu hồ sơ! Đã gửi email xác nhận đổi địa chỉ tới " + cleanEmail
                                + ". Email đăng nhập sẽ cập nhật sau khi bạn xác nhận.")))
                .addOnFailureListener(e -> {
                    String notice = e instanceof FirebaseAuthRecentLoginRequiredException
                            ? "Các thông tin khác đã được lưu, nhưng để đổi email bạn cần đăng xuất và đăng nhập lại gần đây."
                            : "Các thông tin khác đã được lưu, nhưng chưa thể đổi email: " + e.getMessage();
                    AsyncHelper.notifySuccess(callback, new ProfileUpdateResult(current, notice));
                });
    }

    public void updateInterestedCategories(Account account, List<CategoryEnum> categories, Callback<Void> callback) {
        account.setInterestedCat(categories);
        saveLocalAccount(account);
        db.collection(COLLECTION_USERS).document(account.getUid()).set(account);
        if (callback != null) callback.onSuccess(null);
    }

    public void sendPasswordReset(String email, Callback<Void> callback) {
        AsyncHelper.bindVoidTask(auth.sendPasswordResetEmail(email), callback);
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
                    // Just use admin role if had permit from Firestore.
                    Account fallback = getOrCreateLocalAccount(user, customName, customUsername);
                    fallback.setRole(Role.USER);
                    finishAuthentication(fallback, callback);
                });
    }

    private void finishAuthentication(Account account, Callback<Account> callback) {
        saveLocalAccount(account);
        SessionManager.getInstance().login(account);
        AsyncHelper.notifySuccess(callback, account);
    }

    private Account parseAccount(DocumentSnapshot doc, FirebaseUser user) {
        String uid = doc.getId();
        String authEmail = user.getEmail() != null ? user.getEmail().trim() : "";
        String docEmail = doc.getString("email");
        String email = !authEmail.isEmpty() ? authEmail : TextHelper.trimOrEmpty(docEmail);
        if (!authEmail.isEmpty() && !authEmail.equalsIgnoreCase(TextHelper.trimOrEmpty(docEmail))) {
            db.collection(COLLECTION_USERS).document(uid).update("email", authEmail);
        }
        String username = TextHelper.trimOrDefault(doc.getString("username"), defaultUsername(email));
        String name = resolveDisplayName(user, doc.getString("name"), username);

        String avatarUrl = doc.getString("avatarUrl");
        if (avatarUrl == null) {
            avatarUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";
        }

        Role role = parseRole(doc.getString("role"));
        List<CategoryEnum> cats = new ArrayList<>();
        Object rawCats = doc.get("interestedCat");
        if (rawCats instanceof List<?>) {
            for (Object item : (List<?>) rawCats) {
                if (item != null) addCategoryIfValid(cats, item.toString());
            }
        }

        return new Account(uid, username, name, role, email, avatarUrl, cats);
    }

    private Account buildNewAccount(FirebaseUser user, String customName, String customUsername) {
        String uid = user.getUid();
        String email = user.getEmail() != null ? user.getEmail() : "";
        String username = TextHelper.isBlank(customUsername)
                ? defaultUsername(email)
                : customUsername.trim().toLowerCase(Locale.ROOT);
        String name = resolveDisplayName(user, customName, username);
        String avatarUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";
        return new Account(uid, username, name, Role.USER, email, avatarUrl, new ArrayList<>());
    }

    private String defaultUsername(String email) {
        return email.contains("@")
                ? email.substring(0, email.indexOf("@")).toLowerCase(Locale.ROOT)
                : "user";
    }

    private String resolveDisplayName(FirebaseUser user, String preferredName, String fallbackUsername) {
        if (!TextHelper.isBlank(preferredName)) return preferredName;
        if (!TextHelper.isBlank(user.getDisplayName())) return user.getDisplayName();
        return fallbackUsername;
    }

    private Role parseRole(String roleStr) {
        if (roleStr == null) return Role.USER;
        try {
            return Role.valueOf(roleStr.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ignored) {
            return Role.USER;
        }
    }

    private void addCategoryIfValid(List<CategoryEnum> out, String raw) {
        try {
            out.add(CategoryEnum.valueOf(raw));
        } catch (Exception ignored) {}
    }

    // Save and read account - SharedPreferences
    private Account getOrCreateLocalAccount(FirebaseUser user, String customName, String customUsername) {
        String uid = user.getUid();
        String email = user.getEmail() != null ? user.getEmail() : "";

        if (prefs.contains(uid + "_username")) {
            String username = prefs.getString(uid + "_username", "");
            String name = prefs.getString(uid + "_name", "");
            Role role = parseRole(prefs.getString(uid + "_role", Role.USER.name()));
            String avatarUrl = prefs.getString(uid + "_avatar", "");
            List<CategoryEnum> cats = decodeCategories(prefs.getString(uid + "_cats", ""));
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
            addCategoryIfValid(list, item);
        }
        return list;
    }
}
