package com.vhu.smartspend.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vhu.smartspend.model.Budget;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.model.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Lớp DAO chuyên thực hiện các truy vấn tổng hợp, tính toán thống kê Thu/Chi và ngân sách
 * phục vụ cho HomeFragment, StatisticFragment và CategoryTransactionsActivity.
 */
public class BudgetDAO {

    // Câu SELECT cơ sở dùng chung: lấy giao dịch kèm thông tin danh mục qua LEFT JOIN
    private static final String SELECT_TX =
            "SELECT t.*, c.name AS category_name, c.type AS category_type, " +
            "c.icon_name AS category_icon_name, c.color_code AS category_color_code " +
            "FROM transactions t LEFT JOIN categories c ON t.category_id = c.category_id ";

    private final DatabaseHelper dbHelper;

    public BudgetDAO(Context context) {
        this.dbHelper = new DatabaseHelper(context);
    }

    /**
     * Lấy hạn mức ngân sách tổng của tháng cho người dùng:
     * - Ưu tiên tìm bản ghi tháng đó trong bảng `budgets` (có category_id IS NULL).
     * - Nếu chưa có, tự động fallback sang cột `monthly_budget_limit` trong bảng `users`
     *   (nơi SettingFragment lưu hạn mức tháng người dùng cài đặt).
     */
    public Budget getTotalMonthlyBudget(int userId, String monthYear) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase()) {
            // Bước 1: Kiểm tra bảng budgets theo tháng cụ thể
            try (Cursor c = db.rawQuery(
                    "SELECT budget_id, user_id, month_year, limit_amount, alert_percent " +
                    "FROM budgets WHERE user_id = ? AND month_year = ? AND category_id IS NULL",
                    new String[]{String.valueOf(userId), monthYear})) {
                if (c.moveToFirst()) {
                    return new Budget(c.getInt(0), c.getInt(1), null, c.getString(2), c.getDouble(3), c.getInt(4));
                }
            }
            // Bước 2: Fallback sang hạn mức mặc định trong bảng users
            try (Cursor c = db.rawQuery(
                    "SELECT monthly_budget_limit FROM users WHERE user_id = ?",
                    new String[]{String.valueOf(userId)})) {
                if (c.moveToFirst()) {
                    return new Budget(userId, null, monthYear, c.getDouble(0), 80);
                }
            }
        }
        return null;
    }

    /**
     * Tính tổng Thu nhập trong 1 tháng (monthYear dạng "yyyy-MM").
     */
    public double getTotalIncomeByMonth(int userId, String monthYear) {
        return getTotalAmountByDatePrefix(userId, Category.TYPE_INCOME, monthYear);
    }

    /**
     * Tính tổng Chi tiêu trong 1 tháng (monthYear dạng "yyyy-MM").
     */
    public double getTotalExpenseByMonth(int userId, String monthYear) {
        return getTotalAmountByDatePrefix(userId, Category.TYPE_EXPENSE, monthYear);
    }

    /**
     * Tính tổng tiền Thu hoặc Chi theo tiền tố ngày:
     * - "yyyy-MM-dd" -> lọc đúng 1 ngày
     * - "yyyy-MM"    -> lọc cả 1 tháng
     * - "yyyy"       -> lọc cả 1 năm
     * Dùng COALESCE(..., 0) để khi chưa có giao dịch SQL trả 0 thay vì NULL.
     */
    public double getTotalAmountByDatePrefix(int userId, String type, String datePrefix) {
        String sql = "SELECT COALESCE(SUM(t.amount), 0) " +
                "FROM transactions t INNER JOIN categories c ON t.category_id = c.category_id " +
                "WHERE t.user_id = ? AND c.type = ? AND t.transaction_date LIKE ? || '%'";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), type, datePrefix})) {
            return c.moveToFirst() ? c.getDouble(0) : 0;
        }
    }

    /**
     * Tính tổng số dư khả dụng toàn thời gian = Tổng Thu - Tổng Chi của người dùng.
     * Dùng biểu thức SQL CASE WHEN: khoản INCOME cộng (+amount), khoản EXPENSE trừ (-amount).
     */
    public double getTotalBalance(int userId) {
        String sql = "SELECT COALESCE(SUM(CASE WHEN c.type = 'INCOME' THEN t.amount ELSE -t.amount END), 0) " +
                "FROM transactions t INNER JOIN categories c ON t.category_id = c.category_id " +
                "WHERE t.user_id = ?";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() ? c.getDouble(0) : 0;
        }
    }

    /**
     * Thống kê tổng tiền và số lượng giao dịch gom nhóm (GROUP BY) theo từng danh mục trong khoảng thời gian.
     * Kết quả sắp xếp theo tổng tiền giảm dần (danh mục chi/thu nhiều nhất lên đầu).
     */
    public List<CategorySummary> getCategorySummaryByDatePrefix(int userId, String type, String datePrefix) {
        List<CategorySummary> list = new ArrayList<>();
        String sql = "SELECT c.category_id, c.name, c.icon_name, c.color_code, " +
                "COUNT(t.transaction_id) AS tx_count, COALESCE(SUM(t.amount), 0) AS total_amount " +
                "FROM transactions t INNER JOIN categories c ON t.category_id = c.category_id " +
                "WHERE t.user_id = ? AND c.type = ? AND t.transaction_date LIKE ? || '%' " +
                "GROUP BY c.category_id, c.name, c.icon_name, c.color_code " +
                "ORDER BY total_amount DESC";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), type, datePrefix})) {
            while (c.moveToNext()) {
                CategorySummary item = new CategorySummary();
                item.categoryId = c.getInt(0);
                item.name = c.getString(1);
                item.iconName = c.getString(2);
                item.colorCode = c.getString(3);
                item.transactionCount = c.getInt(4);
                item.totalAmount = c.getDouble(5);
                list.add(item);
            }
        }
        return list;
    }

    /**
     * Lấy danh sách giao dịch của 1 danh mục cụ thể trong 1 khoảng thời gian (phục vụ CategoryTransactionsActivity).
     * Sắp xếp theo ngày giảm dần rồi tới ID giảm dần để các giao dịch cùng ngày luôn đứng liền kề nhau.
     */
    public List<Transaction> getTransactionsByCategoryAndDatePrefix(int userId, int categoryId, String datePrefix) {
        return queryTransactions(
                SELECT_TX + "WHERE t.user_id = ? AND t.category_id = ? AND t.transaction_date LIKE ? || '%' " +
                "ORDER BY t.transaction_date DESC, t.transaction_id DESC",
                new String[]{String.valueOf(userId), String.valueOf(categoryId), datePrefix});
    }

    /**
     * Lấy tối đa `limit` giao dịch mới nhất toàn thời gian để hiển thị ở Trang chủ (HomeFragment).
     */
    public List<Transaction> getRecentTransactions(int userId, int limit) {
        return queryTransactions(
                SELECT_TX + "WHERE t.user_id = ? ORDER BY t.transaction_date DESC, t.transaction_id DESC LIMIT ?",
                new String[]{String.valueOf(userId), String.valueOf(limit)});
    }

    /**
     * Hàm nội bộ dùng chung để thực thi truy vấn giao dịch và ánh xạ Cursor thành List<Transaction>.
     */
    private List<Transaction> queryTransactions(String sql, String[] args) {
        List<Transaction> list = new ArrayList<>();
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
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
                t.setCategoryName(c.getString(c.getColumnIndexOrThrow("category_name")));
                t.setCategoryType(c.getString(c.getColumnIndexOrThrow("category_type")));
                t.setCategoryIconName(c.getString(c.getColumnIndexOrThrow("category_icon_name")));
                t.setCategoryColorCode(c.getString(c.getColumnIndexOrThrow("category_color_code")));
                list.add(t);
            }
        }
        return list;
    }

    /**
     * Lớp DTO chứa kết quả thống kê gom nhóm của 1 danh mục (dùng cho StatisticFragment & StatisticCategoryAdapter).
     */
    public static class CategorySummary {
        public int categoryId;       // Mã danh mục
        public String name;          // Tên danh mục
        public String iconName;      // Mã tên icon (đổi sang emoji bằng CategoryUiHelper.getEmoji)
        public String colorCode;     // Mã màu Hex
        public int transactionCount; // Tổng số giao dịch trong kỳ
        public double totalAmount;   // Tổng số tiền trong kỳ
    }
}
