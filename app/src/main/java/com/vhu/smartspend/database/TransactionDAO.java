package com.vhu.smartspend.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.model.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Lớp DAO phụ trách CRUD giao dịch trên bảng `transactions` và lấy danh mục cho màn hình
 * Thêm/Sửa giao dịch (AddEditTransactionActivity) và Chi tiết giao dịch (TransactionDetailActivity).
 */
public class TransactionDAO {

    // Câu SELECT dùng chung: LEFT JOIN với bảng categories để lấy kèm tên, loại, icon và màu danh mục trong 1 lần truy vấn
    private static final String SELECT_TX =
            "SELECT t.*, c.name AS category_name, c.type AS category_type, " +
            "c.icon_name AS category_icon_name, c.color_code AS category_color_code " +
            "FROM transactions t LEFT JOIN categories c ON t.category_id = c.category_id ";

    private final DatabaseHelper dbHelper;

    public TransactionDAO(Context context) {
        this.dbHelper = new DatabaseHelper(context);
    }

    /**
     * Thêm mới 1 giao dịch vào bảng `transactions`.
     *
     * @return transaction_id vừa tạo (> 0 là thành công, -1 là lỗi)
     */
    public long insertTransaction(Transaction t) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues cv = toValues(t);
            cv.put("user_id", t.getUserId());
            return db.insert("transactions", null, cv);
        }
    }

    /**
     * Cập nhật thông tin 1 giao dịch đã có theo transaction_id.
     */
    public int updateTransaction(Transaction t) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.update("transactions", toValues(t), "transaction_id = ?",
                    new String[]{String.valueOf(t.getTransactionId())});
        }
    }

    /**
     * Xóa 1 giao dịch khỏi bảng `transactions` theo transaction_id.
     */
    public int deleteTransaction(int transactionId) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.delete("transactions", "transaction_id = ?", new String[]{String.valueOf(transactionId)});
        }
    }

    /**
     * Lấy chi tiết 1 giao dịch (kèm 4 thông tin mở rộng của danh mục) theo transaction_id.
     * Trả về null nếu giao dịch không tồn tại hoặc đã bị xóa.
     */
    public Transaction getTransactionById(int transactionId) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(SELECT_TX + "WHERE t.transaction_id = ?",
                     new String[]{String.valueOf(transactionId)})) {
            if (c.moveToFirst()) {
                Transaction t = new Transaction(
                        c.getInt(c.getColumnIndexOrThrow("transaction_id")),
                        c.getInt(c.getColumnIndexOrThrow("user_id")),
                        c.getInt(c.getColumnIndexOrThrow("category_id")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getDouble(c.getColumnIndexOrThrow("amount")),
                        c.getString(c.getColumnIndexOrThrow("transaction_date")),
                        c.getString(c.getColumnIndexOrThrow("note")),
                        c.getString(c.getColumnIndexOrThrow("receipt_uri"))
                );
                // Gán thêm 4 trường đọc được từ LEFT JOIN bảng categories
                t.setCategoryName(c.getString(c.getColumnIndexOrThrow("category_name")));
                t.setCategoryType(c.getString(c.getColumnIndexOrThrow("category_type")));
                t.setCategoryIconName(c.getString(c.getColumnIndexOrThrow("category_icon_name")));
                t.setCategoryColorCode(c.getString(c.getColumnIndexOrThrow("category_color_code")));
                return t;
            }
        }
        return null;
    }

    /**
     * Lấy danh sách danh mục của người dùng lọc theo loại ("EXPENSE" hoặc "INCOME"),
     * sắp xếp tăng dần theo category_id để giữ đúng thứ tự các danh mục mặc định.
     */
    public List<Category> getCategoriesByType(int userId, String type) {
        return queryCategories(
                "SELECT category_id, name, type, icon_name, color_code FROM categories WHERE user_id = ? AND type = ? ORDER BY category_id ASC",
                new String[]{String.valueOf(userId), type});
    }

    /**
     * Lấy toàn bộ danh mục của người dùng (dùng làm phương án dự phòng nếu loại đang chọn chưa có danh mục nào).
     */
    public List<Category> getAllCategories(int userId) {
        return queryCategories(
                "SELECT category_id, name, type, icon_name, color_code FROM categories WHERE user_id = ? ORDER BY category_id ASC",
                new String[]{String.valueOf(userId)});
    }

    /**
     * Hàm nội bộ đóng gói các cột chung của Transaction vào ContentValues cho cả INSERT và UPDATE.
     */
    private ContentValues toValues(Transaction t) {
        ContentValues cv = new ContentValues();
        cv.put("category_id", t.getCategoryId());
        cv.put("title", t.getTitle());
        cv.put("amount", t.getAmount());
        cv.put("transaction_date", t.getTransactionDate());
        cv.put("note", t.getNote());
        cv.put("receipt_uri", t.getReceiptUri());
        return cv;
    }

    /**
     * Hàm nội bộ dùng chung để thực thi câu SELECT danh mục và ánh xạ Cursor thành List<Category>.
     */
    private List<Category> queryCategories(String sql, String[] args) {
        List<Category> list = new ArrayList<>();
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                list.add(new Category(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)));
            }
        }
        return list;
    }
}
