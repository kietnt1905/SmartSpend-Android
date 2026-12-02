package com.vhu.smartspend.utils;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Lớp tiện ích chuyển đổi qua lại giữa định dạng ngày lưu trong SQLite ("yyyy-MM-dd")
 * và định dạng ngày hiển thị cho người Việt ("dd/MM/yyyy").
 * <p>
 * Lưu trong DB dạng "yyyy-MM-dd" giúp SQL sắp xếp ORDER BY DESC đúng thứ tự thời gian
 * và dễ dàng lọc theo ngày/tháng/năm bằng toán tử LIKE.
 */
public class DateUtils {

    // Định dạng chuẩn lưu trong cột transaction_date của SQLite (ví dụ: "2026-11-26")
    private static final String DB_FORMAT = "yyyy-MM-dd";
    // Định dạng hiển thị trên giao diện người dùng (ví dụ: "26/11/2026")
    private static final String UI_FORMAT = "dd/MM/yyyy";

    /**
     * Chuyển chuỗi ngày từ SQLite ("yyyy-MM-dd") sang chuỗi hiển thị ("dd/MM/yyyy").
     * Nếu dữ liệu không parse được thì trả lại nguyên chuỗi gốc (hoặc chuỗi rỗng) để tránh crash.
     */
    public static String formatToDisplay(String dbDate) {
        Date date = parseDbDate(dbDate);
        return date != null ? toDisplayString(date) : (dbDate != null ? dbDate : "");
    }

    /**
     * Chuyển đối tượng Date (từ Calendar / DatePickerDialog) thành chuỗi "yyyy-MM-dd" để lưu vào SQLite.
     */
    public static String toDbString(Date date) {
        if (date == null) return "";
        return new SimpleDateFormat(DB_FORMAT, Locale.getDefault()).format(date);
    }

    /**
     * Chuyển đối tượng Date thành chuỗi "dd/MM/yyyy" để hiển thị lên giao diện.
     */
    public static String toDisplayString(Date date) {
        if (date == null) return "";
        return new SimpleDateFormat(UI_FORMAT, Locale.getDefault()).format(date);
    }

    /**
     * Phân tích chuỗi ngày "yyyy-MM-dd" đọc từ SQLite ngược lại thành đối tượng Date.
     * Trả về null nếu chuỗi rỗng hoặc sai định dạng.
     */
    public static Date parseDbDate(String dbDate) {
        if (dbDate == null || dbDate.trim().isEmpty()) return null;
        try {
            return new SimpleDateFormat(DB_FORMAT, Locale.getDefault()).parse(dbDate.trim());
        } catch (ParseException e) {
            return null;
        }
    }
}
