package com.group3.fesnews.view;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.group3.fesnews.R;
import com.group3.fesnews.controller.AccountService;
import com.group3.fesnews.db.Callback;
import com.group3.fesnews.model.Account;
import com.group3.fesnews.model.Role;
import java.util.ArrayList;

public class RegisterActivity extends AppCompatActivity {
    private final AccountService accountService = new AccountService();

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
                    Role.USER,
                    username + "@fesnews.vn",
                    "",
                    new ArrayList<>()
            );

            accountService.register(newAccount, pass, new Callback<Account>() {
                @Override
                public void onSuccess(Account result) {
                    Toast.makeText(RegisterActivity.this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(RegisterActivity.this, SelectTopicActivity.class));
                    finish();
                }

                @Override
                public void onError(Exception e) {
                    Toast.makeText(RegisterActivity.this, "Lỗi đăng ký: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        });

        tvBackToLogin.setOnClickListener(v -> finish());
    }
}
