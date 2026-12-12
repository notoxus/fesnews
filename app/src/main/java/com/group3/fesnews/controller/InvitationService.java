package com.group3.fesnews.controller;

import com.google.firebase.firestore.FirebaseFirestore;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Invitation;

public class InvitationService {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public void sendInvitation(Invitation invitation, Callback<Void> callback) {
        db.collection("invitations").document(invitation.getId())
                .set(invitation)
                .addOnCompleteListener(task -> {
                    if (callback != null) callback.onSuccess(null);
                });
    }
}
