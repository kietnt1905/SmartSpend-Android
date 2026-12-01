package com.vhu.smartspend.model;

import java.io.Serializable;

/**
 * Lớp Model đại diện cho 1 giao dịch Thu hoặc Chi (tương ứng bảng `transactions` trong SQLite).
 * Ngoài 8 cột gốc trong bảng transactions, lớp còn chứa 4 trường thông tin danh mục
 * được điền sẵn khi SQL thực hiện LEFT JOIN với bảng categories.
 */
public class Transaction implements Serializable {
    private static final long serialVersionUID = 1L;

    // ==================== 8 CỘT GỐC TRONG BẢNG `transactions` ====================
    // Mã giao dịch (khóa chính tự tăng transaction_id)
    private int transactionId;
    // Mã người dùng tạo giao dịch (khóa ngoại user_id)
    private int userId;
    // Mã danh mục mà giao dịch này thuộc về (khóa ngoại category_id)
    private int categoryId;
    // Tiêu đề giao dịch (nếu người dùng không nhập ghi chú, app tự lấy tên danh mục làm title)
    private String title;
    // Số tiền giao dịch (luôn lưu số dương > 0; dấu + hay - phụ thuộc vào categoryType)
    private double amount;
    // Ngày giao dịch lưu chuẩn "yyyy-MM-dd" (ví dụ "2026-11-26") để SQL sắp xếp và lọc LIKE chính xác
    private String transactionDate;
    // Ghi chú chi tiết của giao dịch (có thể rỗng)
    private String note;
    // Chuỗi URI ảnh hóa đơn người dùng đính kèm từ bộ nhớ máy (có thể null)
    private String receiptUri;

    // ==================== 4 TRƯỜNG MỞ RỘNG KHI LEFT JOIN VỚI `categories` ====================
    // Giúp màn hình UI hiển thị ngay tên, loại, icon, màu danh mục mà không cần truy vấn DB thêm lần nữa
    private String categoryName;
    private String categoryType;
    private String categoryIconName;
    private String categoryColorCode;

    /**
     * Constructor rỗng mặc định.
     */
    public Transaction() {
    }

    /**
     * Constructor 7 tham số dùng khi THÊM MỚI giao dịch (chưa có transactionId).
     */
    public Transaction(int userId, int categoryId, String title, double amount,
                       String transactionDate, String note, String receiptUri) {
        this.userId = userId;
        this.categoryId = categoryId;
        this.title = title;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.note = note;
        this.receiptUri = receiptUri;
    }

    /**
     * Constructor 8 tham số dùng khi SỬA giao dịch hoặc ĐỌC từ SQLite (đã có transactionId).
     */
    public Transaction(int transactionId, int userId, int categoryId, String title, double amount,
                       String transactionDate, String note, String receiptUri) {
        this.transactionId = transactionId;
        this.userId = userId;
        this.categoryId = categoryId;
        this.title = title;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.note = note;
        this.receiptUri = receiptUri;
    }

    // ==================== CÁC HÀM GETTER / SETTER ====================

    public int getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(int transactionId) {
        this.transactionId = transactionId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(int categoryId) {
        this.categoryId = categoryId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(String transactionDate) {
        this.transactionDate = transactionDate;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getReceiptUri() {
        return receiptUri;
    }

    public void setReceiptUri(String receiptUri) {
        this.receiptUri = receiptUri;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCategoryType() {
        return categoryType;
    }

    public void setCategoryType(String categoryType) {
        this.categoryType = categoryType;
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
}
