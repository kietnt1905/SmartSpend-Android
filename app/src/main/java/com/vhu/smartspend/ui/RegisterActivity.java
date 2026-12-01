package com.vhu.smartspend.ui;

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

/**
 * Màn hình Đăng ký tài khoản mới.
 * Kiểm tra đầy đủ hợp lệ đầu vào (rỗng, độ mạnh mật khẩu, xác nhận mật khẩu, trùng username),
 * sau đó gọi UserDAO.registerUser() để lưu tài khoản (băm BCrypt) và tạo sẵn 6 danh mục mặc định.
 */
public class RegisterActivity extends AppCompatActivity {

    // Các thành phần giao diện trên activity_register.xml
    private EditText edtFullName, edtUsername, edtPassword, edtConfirmPassword;
    private Button btnRegister;
    private TextView btnToLogin;

    private UserDAO userDAO;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        userDAO = new UserDAO(this);

        // Ánh xạ các view từ layout
        edtFullName = findViewById(R.id.edtFullName);
        edtUsername = findViewById(R.id.edtUsername);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirmPassword = findViewById(R.id.edtConfirmPassword);
        btnRegister = findViewById(R.id.btnRegister);
        btnToLogin = findViewById(R.id.btnToLogin);

        btnRegister.setOnClickListener(v -> handleRegister());

        // Bấm "Đăng nhập" -> đóng màn hình hiện tại để quay về LoginActivity
        btnToLogin.setOnClickListener(v -> finish());
    }

    /**
     * Kiểm tra hợp lệ qua 6 bước rồi tạo tài khoản mới trong SQLite.
     */
    private void handleRegister() {
        String fullName = edtFullName.getText().toString().trim();
        String username = edtUsername.getText().toString().trim();
        String password = edtPassword.getText().toString().trim();
        String confirmPassword = edtConfirmPassword.getText().toString().trim();

        // 1. Kiểm tra các trường bắt buộc không được bỏ trống
        if (TextUtils.isEmpty(fullName)) {
            edtFullName.setError("Vui lòng nhập họ và tên");
            edtFullName.requestFocus();
            return;
        }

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

        // 2. Kiểm tra ràng buộc độ mạnh mật khẩu (>= 8 ký tự, chữ hoa, chữ số, ký tự đặc biệt)
        String passwordError = getPasswordError(password);
        if (passwordError != null) {
            edtPassword.setError(passwordError);
            edtPassword.requestFocus();
            return;
        }

        // 3. Kiểm tra mật khẩu nhập lại có trùng khớp không
        if (!password.equals(confirmPassword)) {
            edtConfirmPassword.setError("Mật khẩu xác nhận không trùng khớp");
            edtConfirmPassword.requestFocus();
            return;
        }

        // 4. Kiểm tra tên đăng nhập đã có người dùng trước đó chưa
        if (userDAO.checkUsernameExists(username)) {
            edtUsername.setError("Tên đăng nhập đã tồn tại trong hệ thống");
            edtUsername.requestFocus();
            return;
        }

        // 5. Tạo User mới với hạn mức tháng mặc định 5,000,000 VNĐ và lưu xuống SQLite
        User newUser = new User(username, password, fullName, 5000000);
        boolean isSuccess = userDAO.registerUser(newUser);

        if (isSuccess) {
            Toast.makeText(this, "Đăng ký thành công! Vui lòng đăng nhập.", Toast.LENGTH_SHORT).show();
            finish(); // Quay về LoginActivity
        } else {
            Toast.makeText(this, "Đăng ký thất bại, vui lòng thử lại!", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Kiểm tra độ mạnh mật khẩu bằng vòng lặp cơ bản (public static để SettingFragment tái sử dụng khi đổi mật khẩu).
     * Yêu cầu: >= 8 ký tự, có ít nhất 1 chữ hoa, 1 chữ số và 1 ký tự đặc biệt.
     *
     * @return chuỗi thông báo lỗi nếu chưa đạt, hoặc null nếu mật khẩu hợp lệ
     */
    public static String getPasswordError(String password) {
        if (password == null || password.length() < 8) {
            return "Mật khẩu phải từ 8 ký tự trở lên";
        }
        boolean hasUpper = false, hasDigit = false, hasSpecial = false;
        // Duyệt từng ký tự trong chuỗi để kiểm tra 3 điều kiện
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isDigit(c)) hasDigit = true;
            else if (!Character.isLetterOrDigit(c)) hasSpecial = true;
        }
        if (!hasUpper) return "Mật khẩu phải chứa ít nhất 1 chữ cái viết hoa";
        if (!hasDigit) return "Mật khẩu phải chứa ít nhất 1 chữ số";
        if (!hasSpecial) return "Mật khẩu phải chứa ít nhất 1 ký tự đặc biệt";
        return null;
    }
}
