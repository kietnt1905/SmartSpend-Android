package com.vhu.smartspend.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.vhu.smartspend.utils.PasswordUtils;

/**
 * Lớp quản lý khởi tạo, cấu hình và nâng cấp cơ sở dữ liệu cục bộ SQLite (`smart_spend.db`).
 * Gồm 4 bảng có ràng buộc khóa ngoại: `users`, `categories`, `transactions`, `budgets`.
 */
public class DatabaseHelper extends SQLiteOpenHelper {
    // Tên file cơ sở dữ liệu lưu trong bộ nhớ riêng của ứng dụng
    public static final String DB_NAME = "smart_spend.db";
    // Phiên bản schema CSDL hiện tại (v3 bổ sung cột avatar_uri trong bảng users)
    public static final int DB_VERSION = 3;

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    /**
     * Được Android tự động gọi trước khi mở DB.
     * Bắt buộc bật Foreign Key Constraints (mặc định SQLite tắt) để:
     * - ON DELETE CASCADE tự động xóa dữ liệu con khi xóa user.
     * - Chặn xóa category đang được bảng transactions tham chiếu.
     */
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    /**
     * Chạy 1 lần duy nhất khi cài app lần đầu và mở DB lần đầu tiên:
     * tạo cấu trúc 4 bảng và chèn sẵn 1 tài khoản demo + 6 danh mục mẫu.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        // 1. Bảng Users (Tài khoản, mật khẩu đã băm BCrypt, họ tên, hạn mức tháng & ảnh đại diện)
        db.execSQL("CREATE TABLE users (" +
                "user_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT UNIQUE NOT NULL, " +
                "password TEXT NOT NULL, " +
                "full_name TEXT NOT NULL, " +
                "monthly_budget_limit REAL DEFAULT 5000000, " +
                "avatar_uri TEXT)");

        // 2. Bảng Categories (Danh mục Thu/Chi riêng theo từng người dùng)
        db.execSQL("CREATE TABLE categories (" +
                "category_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "name TEXT NOT NULL, " +
                "type TEXT NOT NULL, " +
                "icon_name TEXT, " +
                "color_code TEXT, " +
                "FOREIGN KEY(user_id) REFERENCES users(user_id) ON DELETE CASCADE)");

        // 3. Bảng Transactions (Khoản Thu/Chi)
        // Lưu ý: Khóa ngoại category_id cố tình KHÔNG có ON DELETE CASCADE để bảo vệ lịch sử giao dịch
        db.execSQL("CREATE TABLE transactions (" +
                "transaction_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "category_id INTEGER NOT NULL, " +
                "title TEXT NOT NULL, " +
                "amount REAL NOT NULL, " +
                "transaction_date TEXT NOT NULL, " +
                "note TEXT, " +
                "receipt_uri TEXT, " +
                "FOREIGN KEY(user_id) REFERENCES users(user_id) ON DELETE CASCADE, " +
                "FOREIGN KEY(category_id) REFERENCES categories(category_id))");

        // 4. Bảng Budgets (Ngân sách theo tháng; category_id = NULL biểu thị ngân sách tổng cả tháng)
        db.execSQL("CREATE TABLE budgets (" +
                "budget_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "category_id INTEGER, " +
                "month_year TEXT NOT NULL, " +
                "limit_amount REAL NOT NULL, " +
                "alert_percent INTEGER DEFAULT 80, " +
                "FOREIGN KEY(user_id) REFERENCES users(user_id) ON DELETE CASCADE, " +
                "FOREIGN KEY(category_id) REFERENCES categories(category_id) ON DELETE CASCADE)");

        // Chèn dữ liệu mẫu (Seed data) tài khoản demo kietvhu / Kiet12345@ (mật khẩu đã băm BCrypt)
        String demoPasswordHash = PasswordUtils.hashPassword("Kiet12345@");
        db.execSQL("INSERT INTO users (username, password, full_name, monthly_budget_limit) " +
                "VALUES (?, ?, ?, ?)",
                new Object[]{"kietvhu", demoPasswordHash, "Nguyễn Tuấn Kiệt", 4500000});
        // Tạo sẵn 6 danh mục mặc định cho tài khoản demo (user_id = 1)
        seedDefaultCategoriesForUser(db, 1);
        // Tạo sẵn bản ghi ngân sách tổng tháng hiện tại trong bảng `budgets` cho tài khoản demo
        db.execSQL("INSERT INTO budgets (user_id, category_id, month_year, limit_amount, alert_percent) " +
                "VALUES (1, NULL, strftime('%Y-%m', 'now', 'localtime'), 4500000, 80)");
    }

    /**
     * Chèn 6 danh mục cơ bản (4 Chi tiêu + 2 Thu nhập) cho một người dùng mới.
     * Được gọi tại 2 nơi: DatabaseHelper.onCreate() (user demo) và UserDAO.registerUser() (user đăng ký mới).
     */
    public static void seedDefaultCategoriesForUser(SQLiteDatabase db, long userId) {
        db.execSQL("INSERT INTO categories (user_id, name, type, icon_name, color_code) VALUES " +
                "(" + userId + ", 'Ăn uống', 'EXPENSE', 'ic_food', '#FF5722'), " +
                "(" + userId + ", 'Học phí', 'EXPENSE', 'ic_school', '#2196F3'), " +
                "(" + userId + ", 'Mua sắm', 'EXPENSE', 'ic_shopping', '#9C27B0'), " +
                "(" + userId + ", 'Di chuyển', 'EXPENSE', 'ic_transport', '#009688'), " +
                "(" + userId + ", 'Học bổng', 'INCOME', 'ic_award', '#4CAF50'), " +
                "(" + userId + ", 'Làm thêm', 'INCOME', 'ic_work', '#FFC107')");
    }

    /**
     * Chạy tự động khi DB_VERSION tăng lên so với phiên bản DB đang có trên thiết bị.
     * Nếu nâng từ bản < 3 lên 3: thử giữ dữ liệu cũ bằng cách chỉ ALTER TABLE thêm cột avatar_uri;
     * nếu thất bại mới xóa 4 bảng theo thứ tự bảng con trước rồi tạo lại từ đầu.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE users ADD COLUMN avatar_uri TEXT");
            } catch (Exception e) {
                db.execSQL("DROP TABLE IF EXISTS budgets");
                db.execSQL("DROP TABLE IF EXISTS transactions");
                db.execSQL("DROP TABLE IF EXISTS categories");
                db.execSQL("DROP TABLE IF EXISTS users");
                onCreate(db);
            }
        } else {
            db.execSQL("DROP TABLE IF EXISTS budgets");
            db.execSQL("DROP TABLE IF EXISTS transactions");
            db.execSQL("DROP TABLE IF EXISTS categories");
            db.execSQL("DROP TABLE IF EXISTS users");
            onCreate(db);
        }
    }
}
