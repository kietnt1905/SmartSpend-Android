package com.vhu.smartspend.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.vhu.smartspend.model.User;

/**
 * Lớp quản lý phiên đăng nhập người dùng bằng SharedPreferences (lưu trữ cặp key-value cục bộ).
 * Giúp các Activity và Fragment nhanh chóng biết ai đang đăng nhập (userId, họ tên, avatar)
 * mà không phải truy vấn SQLite liên tục.
 */
public class SessionManager {
    // Tên file SharedPreferences nằm trong bộ nhớ riêng của ứng dụng
    private static final String PREF_NAME = "SmartSpendPrefs";

    // Các khóa (key) lưu thông tin phiên đăng nhập
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_AVATAR_URI = "avatar_uri";

    private final SharedPreferences sharedPreferences;
    private final SharedPreferences.Editor editor;

    /**
     * Khởi tạo SharedPreferences ở chế độ MODE_PRIVATE (chỉ ứng dụng SmartSpend được phép đọc/ghi).
     */
    public SessionManager(Context context) {
        sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = sharedPreferences.edit();
    }

    /**
     * Tạo và lưu phiên đăng nhập mới sau khi LoginActivity xác thực tài khoản thành công.
     */
    public void createLoginSession(User user) {
        if (user == null) return;
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putInt(KEY_USER_ID, user.getUserId());
        editor.putString(KEY_USERNAME, user.getUsername());
        editor.putString(KEY_FULL_NAME, user.getFullName());
        editor.putString(KEY_AVATAR_URI, user.getAvatarUri());
        editor.apply(); // Lưu bất đồng bộ xuống bộ nhớ máy (không làm đơ giao diện)
    }

    /**
     * Kiểm tra xem người dùng đã đăng nhập chưa (mặc định false nếu chưa từng đăng nhập).
     */
    public boolean isLoggedIn() {
        return sharedPreferences.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    /**
     * Lấy ID người dùng hiện tại (trả về -1 nếu chưa có phiên).
     */
    public int getUserId() {
        return sharedPreferences.getInt(KEY_USER_ID, -1);
    }

    /**
     * Lấy tên đăng nhập của người dùng hiện tại.
     */
    public String getUsername() {
        return sharedPreferences.getString(KEY_USERNAME, "");
    }

    /**
     * Lấy họ và tên hiển thị của người dùng hiện tại.
     */
    public String getFullName() {
        return sharedPreferences.getString(KEY_FULL_NAME, "");
    }

    /**
     * Cập nhật lại họ và tên trong phiên khi người dùng đổi tên ở SettingFragment,
     * để HomeFragment tự đồng bộ tên mới ngay lập tức.
     */
    public void updateFullName(String fullName) {
        editor.putString(KEY_FULL_NAME, fullName);
        editor.apply();
    }

    /**
     * Lấy chuỗi URI ảnh đại diện của người dùng hiện tại.
     */
    public String getAvatarUri() {
        return sharedPreferences.getString(KEY_AVATAR_URI, "");
    }

    /**
     * Cập nhật hoặc xóa (truyền null -> lưu "") URI ảnh đại diện trong phiên đăng nhập.
     */
    public void updateAvatarUri(String avatarUri) {
        editor.putString(KEY_AVATAR_URI, avatarUri != null ? avatarUri : "");
        editor.apply();
    }

    /**
     * Đăng xuất người dùng: xóa sạch toàn bộ dữ liệu phiên trong SharedPreferences.
     */
    public void logout() {
        editor.clear();
        editor.apply();
    }
}
