package com.vhu.smartspend.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.vhu.smartspend.model.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * Lớp DAO phụ trách CRUD (Thêm, Sửa, Xóa, Truy vấn, Kiểm tra trùng/đang sử dụng)
 * trên bảng `categories`, phục vụ màn hình Quản lý danh mục (CategoryManageActivity).
 */
public class CategoryDAO {
    private final DatabaseHelper dbHelper;

    public CategoryDAO(Context context) {
        this.dbHelper = new DatabaseHelper(context);
    }

    /**
     * Thêm 1 danh mục mới gắn với user_id của người dùng hiện tại.
     *
     * @return rowId vừa chèn (> 0 nếu thành công, -1 nếu lỗi)
     */
    public long insertCategory(Category category) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("user_id", category.getUserId());
            values.put("name", category.getName());
            values.put("type", category.getType());
            values.put("icon_name", category.getIconName());
            values.put("color_code", category.getColorCode());
            return db.insert("categories", null, values);
        }
    }

    /**
     * Cập nhật tên, loại, icon và màu của 1 danh mục (ràng buộc đúng cả category_id và user_id).
     *
     * @return số dòng bị ảnh hưởng (> 0 là thành công)
     */
    public int updateCategory(Category category) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("name", category.getName());
            values.put("type", category.getType());
            values.put("icon_name", category.getIconName());
            values.put("color_code", category.getColorCode());
            return db.update("categories", values, "category_id = ? AND user_id = ?",
                    new String[]{String.valueOf(category.getCategoryId()), String.valueOf(category.getUserId())});
        }
    }

    /**
     * Kiểm tra tên danh mục đã tồn tại trong cùng loại (Thu hoặc Chi) của user hay chưa.
     * - Dùng LOWER(TRIM(...)) để không phân biệt chữ hoa/thường và khoảng trắng thừa.
     * - excludeCategoryId: khi tạo mới truyền -1; khi sửa truyền ID hiện tại để không tự báo trùng với chính nó.
     */
    public boolean existsCategoryName(int userId, String name, String type, int excludeCategoryId) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(
                     "SELECT COUNT(*) FROM categories WHERE user_id = ? AND LOWER(TRIM(name)) = LOWER(TRIM(?)) AND type = ? AND category_id != ?",
                     new String[]{String.valueOf(userId), name, type, String.valueOf(excludeCategoryId)})) {
            return c.moveToFirst() && c.getInt(0) > 0;
        }
    }

    /**
     * Kiểm tra danh mục đã có giao dịch nào sử dụng hay chưa (lớp bảo vệ thứ 1 trước khi xóa).
     */
    public boolean isCategoryInUse(int categoryId) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery("SELECT COUNT(*) FROM transactions WHERE category_id = ?",
                     new String[]{String.valueOf(categoryId)})) {
            return c.moveToFirst() && c.getInt(0) > 0;
        }
    }

    /**
     * Xóa 1 danh mục theo category_id và user_id.
     * Bắt SQLiteConstraintException (lớp bảo vệ thứ 2 từ khóa ngoại SQLite) và trả về -1 nếu danh mục đang có giao dịch.
     */
    public int deleteCategory(int categoryId, int userId) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.delete("categories", "category_id = ? AND user_id = ?",
                    new String[]{String.valueOf(categoryId), String.valueOf(userId)});
        } catch (SQLiteConstraintException e) {
            return -1;
        }
    }

    /**
     * Lấy toàn bộ danh mục của người dùng, sắp xếp mới tạo nhất lên đầu (ORDER BY category_id DESC).
     */
    public List<Category> getAllCategories(int userId) {
        List<Category> list = new ArrayList<>();
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(
                     "SELECT category_id, user_id, name, type, icon_name, color_code FROM categories WHERE user_id = ? ORDER BY category_id DESC",
                     new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                list.add(new Category(c.getInt(0), c.getInt(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)));
            }
        }
        return list;
    }
}
