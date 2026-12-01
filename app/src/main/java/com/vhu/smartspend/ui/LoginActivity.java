package com.vhu.smartspend.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.vhu.smartspend.R;
import com.vhu.smartspend.database.UserDAO;
import com.vhu.smartspend.model.User;
import com.vhu.smartspend.utils.SessionManager;

/**
 * Màn hình Đăng nhập — là màn hình khởi chạy đầu tiên (LAUNCHER) khai báo trong AndroidManifest.xml.
 * Xác thực tài khoản qua UserDAO (BCrypt), lưu phiên vào SessionManager rồi chuyển sang MainActivity.
 */
public class LoginActivity extends AppCompatActivity {

    // Các thành phần giao diện trên activity_login.xml
    private EditText edtUsername, edtPassword;
    private Button btnLogin;
    private TextView btnToRegister;

    // Đối tượng thao tác SQLite (bảng users) và lưu phiên đăng nhập (SharedPreferences)
    private UserDAO userDAO;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        sessionManager = new SessionManager(this);
        userDAO = new UserDAO(this);

        // Ánh xạ các view từ activity_login.xml
        edtUsername = findViewById(R.id.edtUsername);
        edtPassword = findViewById(R.id.edtPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnToRegister = findViewById(R.id.btnToRegister);

        // Bấm nút Đăng nhập -> gọi hàm xác thực tài khoản
        btnLogin.setOnClickListener(v -> handleLogin());

        // Bấm dòng "Đăng ký" -> mở màn hình RegisterActivity (không finish() để quay lại được)
        btnToRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
    }

    /**
     * Kiểm tra dữ liệu nhập, đối chiếu tài khoản với SQLite và khởi tạo phiên đăng nhập.
     */
    private void handleLogin() {
        String username = edtUsername.getText().toString().trim();
        String password = edtPassword.getText().toString().trim();

        // 1. Kiểm tra dữ liệu rỗng
        if (TextUtils.isEmpty(username)) {
            edtUsername.setError("Vui lòng nhập tên đăng nhập");
            edtUsername.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            edtPassword.setError("Vui lòng nhập mật khẩu");
            edtPassword.requestFocus();
            return;
        }

        // 2. Xác thực tài khoản trong SQLite (bên trong UserDAO tự đối chiếu BCrypt)
        User user = userDAO.checkLogin(username, password);
        if (user != null) {
            // 3. Lưu thông tin phiên đăng nhập vào SharedPreferences
            sessionManager.createLoginSession(user);

            Toast.makeText(this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();

            // 4. Chuyển sang màn hình chính MainActivity
            navigateToMain();
        } else {
            Toast.makeText(this, "Tên đăng nhập hoặc mật khẩu không chính xác!", Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Mở MainActivity kèm thông tin cơ bản qua Intent Extra và đóng LoginActivity
     * để người dùng bấm nút Back từ Trang chủ sẽ không quay ngược lại màn Đăng nhập.
     */
    private void navigateToMain() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.putExtra("user_id", sessionManager.getUserId());
        intent.putExtra("username", sessionManager.getUsername());
        intent.putExtra("full_name", sessionManager.getFullName());
        startActivity(intent);
        finish();
    }
}
