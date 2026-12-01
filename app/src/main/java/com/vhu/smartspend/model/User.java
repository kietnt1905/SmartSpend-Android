package com.vhu.smartspend.model;

import java.io.Serializable;

/**
 * Lớp Model đại diện cho 1 tài khoản người dùng (tương ứng 1 dòng trong bảng `users` ở SQLite).
 * Triển khai Serializable để có thể đóng gói đối tượng truyền qua Intent/Bundle nếu cần.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    // Mã định danh duy nhất của người dùng (khóa chính tự tăng user_id trong bảng users)
    private int userId;
    // Tên đăng nhập duy nhất (cột username)
    private String username;
    // Mật khẩu đã được băm BCrypt khi lưu trong DB (hoặc mật khẩu gốc lúc mới truyền vào để đăng ký)
    private String password;
    // Họ và tên hiển thị trên Trang chủ và màn Cài đặt (cột full_name)
    private String fullName;
    // Hạn mức chi tiêu tối đa trong 1 tháng của người dùng, tính bằng VNĐ (cột monthly_budget_limit)
    private double monthlyBudgetLimit;
    // Chuỗi URI trỏ tới ảnh đại diện người dùng chọn từ bộ nhớ máy, có thể null (cột avatar_uri)
    private String avatarUri;

    /**
     * Constructor dùng khi ĐĂNG KÝ tài khoản mới ở RegisterActivity
     * (chưa có userId vì SQLite sẽ tự động sinh sau khi INSERT).
     */
    public User(String username, String password, String fullName, double monthlyBudgetLimit) {
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.monthlyBudgetLimit = monthlyBudgetLimit;
    }

    /**
     * Constructor dùng khi ĐỌC dữ liệu người dùng từ SQLite (UserDAO.checkLogin, UserDAO.getUserById).
     */
    public User(int userId, String username, String password, String fullName, double monthlyBudgetLimit) {
        this.userId = userId;
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.monthlyBudgetLimit = monthlyBudgetLimit;
    }

    // ==================== CÁC HÀM GETTER / SETTER ====================

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public double getMonthlyBudgetLimit() {
        return monthlyBudgetLimit;
    }

    public void setMonthlyBudgetLimit(double monthlyBudgetLimit) {
        this.monthlyBudgetLimit = monthlyBudgetLimit;
    }

    public String getAvatarUri() {
        return avatarUri;
    }

    public void setAvatarUri(String avatarUri) {
        this.avatarUri = avatarUri;
    }
}
