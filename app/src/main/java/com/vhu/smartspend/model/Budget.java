package com.vhu.smartspend.model;

/**
 * Lớp Model đại diện cho 1 hạn mức ngân sách theo tháng (tương ứng bảng `budgets` trong SQLite).
 * Các trường chỉ có Getter (bất biến sau khi tạo) vì chủ yếu dùng để đọc và hiển thị tiến độ ngân sách.
 */
public class Budget {
    // Mã ngân sách (khóa chính budget_id)
    private int budgetId;
    // Mã người dùng sở hữu ngân sách (khóa ngoại user_id)
    private int userId;
    // Mã danh mục áp dụng ngân sách; dùng kiểu đối tượng Integer (thay vì int) để cho phép giá trị NULL
    // -> Nếu categoryId == null nghĩa là đây là "ngân sách tổng cho cả tháng"
    private Integer categoryId;
    // Tháng/năm áp dụng theo định dạng "yyyy-MM" (ví dụ: "2026-11")
    private String monthYear;
    // Số tiền hạn mức tối đa (VNĐ)
    private double limitAmount;
    // Phần trăm ngưỡng cảnh báo (mặc định 80%)
    private int alertPercent;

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

    // ==================== CÁC HÀM GETTER ====================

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
}
