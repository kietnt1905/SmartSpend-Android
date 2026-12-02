package com.vhu.smartspend.model;

/**
 * Lớp Model đại diện cho 1 hạn mức ngân sách theo tháng (tương ứng bảng `budgets` trong SQLite).
 * - Nếu categoryId == null: đây là ngân sách tổng cho cả tháng.
 * - Nếu categoryId != null: đây là ngân sách riêng cho 1 danh mục cụ thể trong tháng đó.
 */
public class Budget {
    // Mã ngân sách (khóa chính budget_id)
    private int budgetId;
    // Mã người dùng sở hữu ngân sách (khóa ngoại user_id)
    private int userId;
    // Mã danh mục áp dụng ngân sách; dùng kiểu đối tượng Integer để cho phép giá trị NULL (ngân sách tổng tháng)
    private Integer categoryId;
    // Tháng/năm áp dụng theo định dạng "yyyy-MM" (ví dụ: "2026-12")
    private String monthYear;
    // Số tiền hạn mức tối đa (VNĐ)
    private double limitAmount;
    // Phần trăm ngưỡng cảnh báo sớm (mặc định 80%)
    private int alertPercent;

    // ==================== CÁC TRƯỜNG MỞ RỘNG HIỂN THỊ NGÂN SÁCH DANH MỤC ====================
    // Được điền sẵn khi JOIN bảng `categories` và tính tổng chi từ bảng `transactions`
    private String categoryName;
    private String categoryIconName;
    private String categoryColorCode;
    private double spentAmount;

    /**
     * Constructor 5 tham số dùng khi tạo đối tượng ngân sách tổng từ hạn mức mặc định trong bảng `users`.
     */
    public Budget(int userId, Integer categoryId, String monthYear, double limitAmount, int alertPercent) {
        this.userId = userId;
        this.categoryId = categoryId;
        this.monthYear = monthYear;
        this.limitAmount = limitAmount;
        this.alertPercent = alertPercent;
    }

    /**
     * Constructor 6 tham số dùng khi đọc bản ghi có sẵn từ bảng `budgets` (đã có budgetId).
     */
    public Budget(int budgetId, int userId, Integer categoryId, String monthYear, double limitAmount, int alertPercent) {
        this(userId, categoryId, monthYear, limitAmount, alertPercent);
        this.budgetId = budgetId;
    }

    // ==================== CÁC HÀM GETTER / SETTER ====================

    public int getBudgetId() {
        return budgetId;
    }

    public int getUserId() {
        return userId;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public String getMonthYear() {
        return monthYear;
    }

    public double getLimitAmount() {
        return limitAmount;
    }

    public int getAlertPercent() {
        return alertPercent;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCategoryIconName() {
        return categoryIconName;
    }

    public void setCategoryIconName(String categoryIconName) {
        this.categoryIconName = categoryIconName;
    }

    public String getCategoryColorCode() {
        return categoryColorCode;
    }

    public void setCategoryColorCode(String categoryColorCode) {
        this.categoryColorCode = categoryColorCode;
    }

    public double getSpentAmount() {
        return spentAmount;
    }

    public void setSpentAmount(double spentAmount) {
        this.spentAmount = spentAmount;
    }
}
