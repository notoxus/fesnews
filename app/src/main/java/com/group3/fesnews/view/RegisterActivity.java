package com.group3.fesnews.view;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.SessionManager;
import com.group3.fesnews.model.Account;
import java.util.ArrayList;

public class RegisterActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        TextInputEditText edtFullName = findViewById(R.id.edtFullName);
        TextInputEditText edtRegUsername = findViewById(R.id.edtRegUsername);
        TextInputEditText edtRegPassword = findViewById(R.id.edtRegPassword);
        TextInputEditText edtConfirmPassword = findViewById(R.id.edtConfirmPassword);
        Button btnRegister = findViewById(R.id.btnRegister);
        TextView tvBackToLogin = findViewById(R.id.tvBackToLogin);

        btnRegister.setOnClickListener(v -> {
            String fullName = edtFullName.getText() != null ? edtFullName.getText().toString().trim() : "";
            String username = edtRegUsername.getText() != null ? edtRegUsername.getText().toString().trim() : "";
            String pass = edtRegPassword.getText() != null ? edtRegPassword.getText().toString().trim() : "";
            String confirmPass = edtConfirmPassword.getText() != null ? edtConfirmPassword.getText().toString().trim() : "";

            if (fullName.isEmpty() || username.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Vui lòng điền đầy đủ thông tin!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!pass.equals(confirmPass)) {
                Toast.makeText(this, "Mật khẩu nhập lại không khớp!", Toast.LENGTH_SHORT).show();
                return;
            }

            Account newAccount = new Account(
                    "user_" + System.currentTimeMillis(),
                    username,
                    fullName,
                    "USER",
                    new ArrayList<>(),
                    ""
            );
            SessionManager.getInstance().login(newAccount);

            startActivity(new Intent(this, SelectTopicActivity.class));
            finish();
        });

        tvBackToLogin.setOnClickListener(v -> finish());
    }
}
