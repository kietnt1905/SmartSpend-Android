package com.vhu.smartspend.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.vhu.smartspend.model.Budget;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.model.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Lớp DAO chuyên thực hiện các truy vấn tổng hợp, tính toán thống kê Thu/Chi và quản lý bảng `budgets`
 * phục vụ cho HomeFragment, StatisticFragment, SettingFragment, CategoryBudgetActivity và CategoryTransactionsActivity.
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
     * - Nếu chưa có, tự động fallback sang cột `monthly_budget_limit` trong bảng `users`.
     */
    public Budget getTotalMonthlyBudget(int userId, String monthYear) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase()) {
            try (Cursor c = db.rawQuery(
                    "SELECT budget_id, user_id, month_year, limit_amount, alert_percent " +
                    "FROM budgets WHERE user_id = ? AND month_year = ? AND category_id IS NULL",
                    new String[]{String.valueOf(userId), monthYear})) {
                if (c.moveToFirst()) {
                    return new Budget(c.getInt(0), c.getInt(1), null, c.getString(2), c.getDouble(3), c.getInt(4));
                }
            }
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
     * Thêm mới hoặc cập nhật 1 bản ghi ngân sách vào bảng `budgets` (thử UPDATE trước, chưa có mới INSERT).
     * - categoryId == null: ngân sách tổng tháng.
     * - categoryId != null: ngân sách riêng cho từng danh mục.
     */
    public boolean saveOrUpdateBudget(int userId, Integer categoryId, String monthYear,
                                      double limitAmount, int alertPercent) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("limit_amount", limitAmount);
            cv.put("alert_percent", alertPercent);

            String where = categoryId == null
                    ? "user_id = ? AND month_year = ? AND category_id IS NULL"
                    : "user_id = ? AND month_year = ? AND category_id = ?";
            String[] args = categoryId == null
                    ? new String[]{String.valueOf(userId), monthYear}
                    : new String[]{String.valueOf(userId), monthYear, String.valueOf(categoryId)};

            if (db.update("budgets", cv, where, args) > 0) {
                return true;
            }
            cv.put("user_id", userId);
            if (categoryId != null) cv.put("category_id", categoryId);
            else cv.putNull("category_id");
            cv.put("month_year", monthYear);
            return db.insert("budgets", null, cv) != -1;
        }
    }

    /**
     * Xóa 1 bản ghi ngân sách danh mục khỏi bảng `budgets` theo budget_id và user_id.
     */
    public int deleteBudget(int budgetId, int userId) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.delete("budgets", "budget_id = ? AND user_id = ?",
                    new String[]{String.valueOf(budgetId), String.valueOf(userId)});
        }
    }

    /**
     * Lấy danh sách toàn bộ ngân sách riêng theo từng danh mục trong tháng `monthYear`,
     * kèm thông tin danh mục (JOIN `categories`) và tổng số tiền đã chi của danh mục đó trong tháng.
     */
    public List<Budget> getCategoryBudgetsWithSpent(int userId, String monthYear) {
        List<Budget> list = new ArrayList<>();
        String sql = "SELECT b.budget_id, b.user_id, b.category_id, b.month_year, b.limit_amount, b.alert_percent, " +
                "c.name, c.icon_name, c.color_code, " +
                "COALESCE((SELECT SUM(t.amount) FROM transactions t " +
                "          WHERE t.user_id = b.user_id AND t.category_id = b.category_id " +
                "          AND t.transaction_date LIKE b.month_year || '%'), 0) AS spent_amount " +
                "FROM budgets b INNER JOIN categories c ON b.category_id = c.category_id " +
                "WHERE b.user_id = ? AND b.month_year = ? AND b.category_id IS NOT NULL " +
                "ORDER BY (spent_amount * 1.0 / CASE WHEN b.limit_amount > 0 THEN b.limit_amount ELSE 1 END) DESC, b.budget_id DESC";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), monthYear})) {
            while (c.moveToNext()) {
                Budget budget = new Budget(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3), c.getDouble(4), c.getInt(5));
                budget.setCategoryName(c.getString(6));
                budget.setCategoryIconName(c.getString(7));
                budget.setCategoryColorCode(c.getString(8));
                budget.setSpentAmount(c.getDouble(9));
                list.add(budget);
            }
        }
        return list;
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
     * Tính tổng tiền Thu hoặc Chi theo tiền tố ngày ("yyyy-MM-dd", "yyyy-MM" hoặc "yyyy").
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
