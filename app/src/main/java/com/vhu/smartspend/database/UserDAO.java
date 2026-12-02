package com.vhu.smartspend.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vhu.smartspend.model.User;
import com.vhu.smartspend.utils.PasswordUtils;

/**
 * Lớp DAO (Data Access Object) phụ trách toàn bộ thao tác đọc/ghi trên bảng `users`:
 * đăng ký, đăng nhập, kiểm tra trùng username, đổi tên, đổi avatar, đổi hạn mức và đổi mật khẩu.
 * Tất cả mật khẩu được băm/xác thực thông qua PasswordUtils (BCrypt) và dùng truy vấn tham số (?) chống SQL Injection.
 */
public class UserDAO {
    private final DatabaseHelper dbHelper;

    public UserDAO(Context context) {
        this.dbHelper = new DatabaseHelper(context);
    }

    /**
     * Đăng ký tài khoản mới vào bảng `users`.
     * Mật khẩu được băm bằng BCrypt trước khi lưu; nếu chèn thành công sẽ tự tạo thêm 6 danh mục mặc định.
     *
     * @return true nếu đăng ký thành công, false nếu thất bại
     */
    public boolean registerUser(User user) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("username", user.getUsername());
            // Băm mật khẩu bằng BCrypt kèm salt ngẫu nhiên trước khi lưu xuống SQLite
            values.put("password", PasswordUtils.hashPassword(user.getPassword()));
            values.put("full_name", user.getFullName());
            double initialLimit = user.getMonthlyBudgetLimit() > 0 ? user.getMonthlyBudgetLimit() : 5000000;
            // Nếu chưa truyền hạn mức hợp lệ thì mặc định 5,000,000 VNĐ
            values.put("monthly_budget_limit", initialLimit);
            if (user.getAvatarUri() != null) {
                values.put("avatar_uri", user.getAvatarUri());
            }

            long userId = db.insert("users", null, values);
            if (userId != -1) {
                // Khởi tạo sẵn 6 danh mục Thu/Chi cơ bản và ngân sách tổng tháng hiện tại cho người dùng mới
                DatabaseHelper.seedDefaultCategoriesForUser(db, userId);
                db.execSQL("INSERT INTO budgets (user_id, category_id, month_year, limit_amount, alert_percent) " +
                                "VALUES (?, NULL, strftime('%Y-%m', 'now', 'localtime'), ?, 80)",
                        new Object[]{userId, initialLimit});
                return true;
            }
        }
        return false;
    }

    /**
     * Xác thực đăng nhập theo username và password.
     * Chỉ truy vấn theo username rồi đối chiếu mật khẩu bằng PasswordUtils.verifyPassword().
     * Nếu gặp tài khoản cũ chưa băm (plaintext) mà đăng nhập đúng -> tự động băm BCrypt và lưu cập nhật lại DB.
     *
     * @return đối tượng User nếu đăng nhập hợp lệ, ngược lại trả về null
     */
    public User checkLogin(String username, String password) {
        User matchedUser = null;
        boolean needsHashUpgrade = false;
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(
                     "SELECT user_id, username, password, full_name, monthly_budget_limit, avatar_uri FROM users WHERE username = ?",
                     new String[]{username})) {
            if (c.moveToFirst()) {
                String storedPassword = c.getString(2);
                if (PasswordUtils.verifyPassword(password, storedPassword)) {
                    matchedUser = new User(c.getInt(0), c.getString(1), storedPassword, c.getString(3), c.getDouble(4));
                    matchedUser.setAvatarUri(c.getString(5));
                    // Đánh dấu nâng cấp ngầm sang BCrypt nếu mật khẩu cũ đang lưu dạng chữ thường
                    needsHashUpgrade = !PasswordUtils.isHashed(storedPassword);
                }
            }
        }
        // Thực hiện UPDATE sau khi đã đóng kết nối đọc ở trên
        if (matchedUser != null && needsHashUpgrade) {
            String newHash = PasswordUtils.hashPassword(password);
            updatePasswordHash(matchedUser.getUserId(), newHash);
            matchedUser.setPassword(newHash);
        }
        return matchedUser;
    }

    /**
     * Kiểm tra tên đăng nhập đã tồn tại trong bảng `users` hay chưa (dùng khi Đăng ký).
     */
    public boolean checkUsernameExists(String username) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery("SELECT user_id FROM users WHERE username = ?", new String[]{username})) {
            return c.getCount() > 0;
        }
    }

    /**
     * Lấy thông tin đầy đủ của người dùng theo userId.
     * Dùng ở MainActivity (xác thực phiên còn tồn tại) và SettingFragment (nạp hạn mức, avatar).
     */
    public User getUserById(int userId) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(
                     "SELECT user_id, username, password, full_name, monthly_budget_limit, avatar_uri FROM users WHERE user_id = ?",
                     new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                User user = new User(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getDouble(4));
                user.setAvatarUri(c.getString(5));
                return user;
            }
        }
        return null;
    }

    /**
     * Cập nhật họ và tên hiển thị (`full_name`) của người dùng.
     */
    public void updateFullName(int userId, String fullName) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("full_name", fullName);
            db.update("users", cv, "user_id = ?", new String[]{String.valueOf(userId)});
        }
    }

    /**
     * Cập nhật hạn mức chi tiêu tháng (`monthly_budget_limit`) của người dùng.
     */
    public void updateMonthlyLimit(int userId, double limit) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("monthly_budget_limit", limit);
            db.update("users", cv, "user_id = ?", new String[]{String.valueOf(userId)});
        }
    }

    /**
     * Cập nhật đường dẫn URI ảnh đại diện (`avatar_uri`); truyền null để xóa ảnh đại diện.
     */
    public void updateAvatarUri(int userId, String avatarUri) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("avatar_uri", avatarUri);
            db.update("users", cv, "user_id = ?", new String[]{String.valueOf(userId)});
        }
    }

    /**
     * Xác minh mật khẩu hiện tại trước khi cho phép đổi mật khẩu ở SettingFragment.
     * Tự động nâng cấp sang mã băm BCrypt nếu tài khoản cũ vẫn đang lưu dạng plaintext.
     */
    public boolean checkPassword(int userId, String password) {
        String storedPassword = null;
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery("SELECT password FROM users WHERE user_id = ?",
                     new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                storedPassword = c.getString(0);
            }
        }
        if (!PasswordUtils.verifyPassword(password, storedPassword)) {
            return false;
        }
        if (!PasswordUtils.isHashed(storedPassword)) {
            updatePassword(userId, password);
        }
        return true;
    }

    /**
     * Đổi mật khẩu mới: băm mật khẩu mới bằng BCrypt rồi ghi vào cột `password`.
     */
    public boolean updatePassword(int userId, String newPassword) {
        return updatePasswordHash(userId, PasswordUtils.hashPassword(newPassword));
    }

    /**
     * Hàm nội bộ thực hiện lệnh SQL UPDATE chuỗi mật khẩu đã băm vào bảng `users`.
     */
    private boolean updatePasswordHash(int userId, String hashedPassword) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("password", hashedPassword);
            int rows = db.update("users", cv, "user_id = ?", new String[]{String.valueOf(userId)});
            return rows > 0;
        }
    }
}
