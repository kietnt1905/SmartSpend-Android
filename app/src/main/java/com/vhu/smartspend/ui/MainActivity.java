package com.vhu.smartspend.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.vhu.smartspend.R;
import com.vhu.smartspend.database.UserDAO;
import com.vhu.smartspend.utils.SessionManager;

/**
 * Màn hình khung chính của ứng dụng sau khi đăng nhập thành công.
 * Chứa thanh điều hướng đáy (BottomNavigationView) để chuyển đổi qua lại giữa 3 Fragment:
 * - Tab 1 (nav_home)     -> HomeFragment (Trang chủ)
 * - Tab 2 (nav_statistic)-> StatisticFragment (Thống kê)
 * - Tab 3 (nav_account)  -> SettingFragment (Tài khoản & Cài đặt)
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        UserDAO userDAO = new UserDAO(this);

        // Kiểm tra bảo vệ 2 lớp: vừa kiểm tra cờ đăng nhập trong SharedPreferences,
        // vừa xác minh userId đó vẫn tồn tại trong bảng users của SQLite (tránh lỗi phiên cũ sau khi reset DB)
        if (!sessionManager.isLoggedIn() || userDAO.getUserById(sessionManager.getUserId()) == null) {
            sessionManager.logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        // Lắng nghe sự kiện bấm chọn các tab trên thanh BottomNavigationView
        BottomNavigationView bottomNav = findViewById(R.id.bottomNavigation);
        bottomNav.setOnItemSelectedListener(item -> {
            Fragment selectedFragment;
            int itemId = item.getItemId();
            if (itemId == R.id.nav_statistic) {
                selectedFragment = new StatisticFragment();
            } else if (itemId == R.id.nav_account) {
                selectedFragment = new SettingFragment();
            } else {
                selectedFragment = new HomeFragment();
            }

            // Thay thế Fragment hiện tại trong FrameLayout `fragment_container`
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, selectedFragment)
                    .commit();
            return true;
        });

        // Chỉ mặc định chọn tab Trang chủ khi mở mới Activity (không ghi đè khi xoay màn hình)
        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }
    }
}
