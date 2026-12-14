package com.group3.fesnews.db;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.Festival;
import com.group3.fesnews.model.FilterCriteria;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FirebaseFesRepo implements FestivalRepository {
    private static final String COLLECTION_FESTIVALS = "festivals";
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    @Override
    public void getFestivals(FilterCriteria crit, Callback<List<Festival>> callback) {
        db.collection(COLLECTION_FESTIVALS)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Festival> results = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Festival fes = doc.toObject(Festival.class);
                        if (fes != null) {
                            if (fes.getId() == null || fes.getId().isEmpty()) {
                                fes.setId(doc.getId());
                            }
                            if (matchesCriteria(fes, crit)) {
                                results.add(fes);
                            }
                        }
                    }
                    callback.onSuccess(results);
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void getFestivalById(String id, Callback<Festival> callback) {
        db.collection(COLLECTION_FESTIVALS).document(id)
                .get()
                .addOnSuccessListener(doc -> {
                    Festival fes = doc.toObject(Festival.class);
                    if (fes != null) {
                        if (fes.getId() == null) fes.setId(doc.getId());
                        callback.onSuccess(fes);
                    } else {
                        callback.onError(new Exception("Không tìm thấy thông tin lễ hội."));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void getRelatedFestivals(Festival festival, Callback<List<Festival>> callback) {
        String cat = festival.getCat() != null ? festival.getCat().name() : CategoryEnum.TRADITIONAL.name();
        String prov = (festival.getLocation() != null && festival.getLocation().getAddress() != null)
                ? festival.getLocation().getAddress().getProvince() : null;
        Map<String, Festival> merged = new LinkedHashMap<>();

        db.collection(COLLECTION_FESTIVALS)
                .whereEqualTo("cat", cat)
                .limit(6)
                .get()
                .addOnSuccessListener(byCat -> {
                    collectRelated(byCat.getDocuments(), festival, merged);
                    if (prov == null || prov.trim().isEmpty()) {
                        callback.onSuccess(new ArrayList<>(merged.values()));
                        return;
                    }
                    // local area fes
                    db.collection(COLLECTION_FESTIVALS)
                            .whereEqualTo("location.address.province", prov)
                            .limit(6)
                            .get()
                            .addOnSuccessListener(byProv -> {
                                collectRelated(byProv.getDocuments(), festival, merged);
                                callback.onSuccess(new ArrayList<>(merged.values()));
                            })
                            .addOnFailureListener(e -> callback.onSuccess(new ArrayList<>(merged.values())));
                })
                .addOnFailureListener(callback::onError);
    }

    private void collectRelated(List<DocumentSnapshot> docs, Festival self, Map<String, Festival> out) {
        for (DocumentSnapshot doc : docs) {
            if (doc.getId().equals(self.getId())) continue;
            Festival item = doc.toObject(Festival.class);
            if (item != null) {
                item.setId(doc.getId());
                out.put(doc.getId(), item);
            }
        }
    }

    @Override
    public void addFestival(Festival festival, Callback<Void> callback) {
        saveFestival(festival, true, callback);
    }

    @Override
    public void updateFestival(Festival festival, Callback<Void> callback) {
        saveFestival(festival, false, callback);
    }

    private void saveFestival(Festival festival, boolean createIfMissing, Callback<Void> callback) {
        String docId = festival.getId();
        if (createIfMissing && (docId == null || docId.isEmpty())) {
            docId = db.collection(COLLECTION_FESTIVALS).document().getId();
            festival.setId(docId);
        }
        festival.setUpdatedAt(System.currentTimeMillis());

        db.collection(COLLECTION_FESTIVALS).document(docId)
                .set(festival)
                .addOnSuccessListener(unused -> {
                    if (callback != null) callback.onSuccess(null);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    @Override
    public void deleteFestival(String id, Callback<Void> callback) {
        db.collection(COLLECTION_FESTIVALS).document(id)
                .delete()
                .addOnSuccessListener(unused -> {
                    if (callback != null) callback.onSuccess(null);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    private boolean matchesCriteria(Festival fes, FilterCriteria crit) {
        if (crit == null) return true;
        if (crit.getCategory() != null && fes.getCat() != crit.getCategory()) {
            return false;
        }
        if (crit.getProvince() != null && !crit.getProvince().trim().isEmpty()) {
            String prov = (fes.getLocation() != null && fes.getLocation().getAddress() != null)
                    ? fes.getLocation().getAddress().getProvince() : "";
            if (prov == null || !prov.toLowerCase(Locale.ROOT).contains(crit.getProvince().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (crit.getKeyword() != null && !crit.getKeyword().trim().isEmpty()) {
            String kw = crit.getKeyword().toLowerCase(Locale.ROOT).trim();
            String name = fes.getName() != null ? fes.getName().toLowerCase(Locale.ROOT) : "";
            String desc = fes.getDescription() != null ? fes.getDescription().toLowerCase(Locale.ROOT) : "";
            String prov = (fes.getLocation() != null && fes.getLocation().getAddress() != null && fes.getLocation().getAddress().getProvince() != null)
                    ? fes.getLocation().getAddress().getProvince().toLowerCase(Locale.ROOT) : "";
            if (!name.contains(kw) && !desc.contains(kw) && !prov.contains(kw)) {
                return false;
            }
        }
        return true;
    }

}
