package com.vhu.smartspend.model;

import java.io.Serializable;

/**
 * Lớp Model đại diện cho 1 danh mục Thu nhập hoặc Chi tiêu (tương ứng bảng `categories` trong SQLite).
 * Mỗi người dùng có bộ danh mục riêng biệt phân tách theo `userId`.
 */
public class Category implements Serializable {
    private static final long serialVersionUID = 1L;

    // 2 hằng số quy ước loại danh mục dùng chung toàn dự án (tránh gõ nhầm chuỗi chữ hoa/thường)
    public static final String TYPE_EXPENSE = "EXPENSE"; // Khoản chi tiêu
    public static final String TYPE_INCOME = "INCOME";   // Khoản thu nhập

    // Mã danh mục (khóa chính tự tăng category_id)
    private int categoryId;
    // Mã người dùng sở hữu danh mục này (khóa ngoại user_id)
    private int userId;
    // Tên hiển thị của danh mục (ví dụ: "Ăn uống", "Học phí", "Học bổng")
    private String name;
    // Loại danh mục: nhận giá trị TYPE_EXPENSE ("EXPENSE") hoặc TYPE_INCOME ("INCOME")
    private String type;
    // Mã tên biểu tượng lưu trong DB (ví dụ: "ic_food") -> CategoryUiHelper.getEmoji() đổi sang emoji "🍔"
    private String iconName;
    // Mã màu Hex của danh mục (ví dụ: "#FF5722") dùng vẽ viền tròn và thanh tiến trình thống kê
    private String colorCode;

    /**
     * Constructor rỗng mặc định.
     */
    public Category() {
    }

    /**
     * Constructor dùng khi TẠO MỚI danh mục ở CategoryManageActivity (chưa có categoryId).
     */
    public Category(String name, String type, String iconName, String colorCode) {
        this.name = name;
        this.type = type;
        this.iconName = iconName;
        this.colorCode = colorCode;
    }

    /**
     * Constructor 5 tham số dùng khi truy vấn nhanh danh mục trong TransactionDAO (không cần đọc userId).
     */
    public Category(int categoryId, String name, String type, String iconName, String colorCode) {
        this.categoryId = categoryId;
        this.name = name;
        this.type = type;
        this.iconName = iconName;
        this.colorCode = colorCode;
    }

    /**
     * Constructor đầy đủ 6 tham số dùng trong CategoryDAO.getAllCategories().
     */
    public Category(int categoryId, int userId, String name, String type, String iconName, String colorCode) {
        this.categoryId = categoryId;
        this.userId = userId;
        this.name = name;
        this.type = type;
        this.iconName = iconName;
        this.colorCode = colorCode;
    }

    // ==================== CÁC HÀM GETTER / SETTER ====================

    public int getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(int categoryId) {
        this.categoryId = categoryId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getIconName() {
        return iconName;
    }

    public void setIconName(String iconName) {
        this.iconName = iconName;
    }

    public String getColorCode() {
        return colorCode;
    }

    public void setColorCode(String colorCode) {
        this.colorCode = colorCode;
    }
}
