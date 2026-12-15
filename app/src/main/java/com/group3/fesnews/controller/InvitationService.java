package com.group3.fesnews.controller;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Invitation;
import com.group3.fesnews.model.Status;
import com.group3.fesnews.util.AsyncHelper;
import com.group3.fesnews.util.TextHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class InvitationService {
    private static final String COLLECTION = "invitations";
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public void sendInvitation(Invitation invitation, Callback<Void> callback) {
        if (invitation.getReceiverEmail() != null) {
            invitation.setReceiverEmail(invitation.getReceiverEmail().trim().toLowerCase(Locale.ROOT));
        }
        AsyncHelper.bindVoidTask(
                db.collection(COLLECTION).document(invitation.getId()).set(invitation),
                callback);
    }

    public void getInvitations(String receiverEmail, Callback<List<Invitation>> callback) {
        if (TextHelper.isBlank(receiverEmail)) {
            AsyncHelper.notifySuccess(callback, new ArrayList<>());
            return;
        }
        db.collection(COLLECTION)
                .whereEqualTo("receiverEmail", receiverEmail.trim().toLowerCase(Locale.ROOT))
                .get()
                .addOnSuccessListener(snap -> {
                    List<Invitation> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        Invitation inv = doc.toObject(Invitation.class);
                        if (inv != null) {
                            inv.setId(doc.getId());
                            list.add(inv);
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        boolean pa = Status.PENDING.name().equals(a.getStatus());
                        boolean pb = Status.PENDING.name().equals(b.getStatus());
                        if (pa != pb) return pa ? -1 : 1;
                        return Long.compare(a.getStartDate(), b.getStartDate());
                    });
                    AsyncHelper.notifySuccess(callback, list);
                })
                .addOnFailureListener(e -> AsyncHelper.notifyError(callback, e));
    }

    public void respondInvitation(String invitationId, Status status, Callback<Void> callback) {
        AsyncHelper.bindVoidTask(
                db.collection(COLLECTION).document(invitationId).update("status", status.name()),
                callback);
    }
}
