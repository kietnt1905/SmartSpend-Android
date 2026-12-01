package com.vhu.smartspend.utils;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

/**
 * Lớp tiện ích giao diện dùng chung cho toàn bộ ứng dụng:
 * - Cung cấp bộ 20 biểu tượng (iconName <-> emoji) và 12 màu sắc chuẩn cho danh mục.
 * - Hỗ trợ chuyển đổi mã màu Hex an toàn, điều chỉnh độ trong suốt (alpha).
 * - Vẽ nền hình tròn, khung bo góc bằng GradientDrawable và quy đổi đơn vị dp -> px.
 */
public class CategoryUiHelper {

    // 20 mã tên icon lưu trong cột `icon_name` của bảng `categories` (khớp theo chỉ số với ICON_EMOJIS)
    public static final String[] ICON_NAMES = {
            "ic_food", "ic_coffee", "ic_school", "ic_shopping", "ic_transport",
            "ic_home", "ic_bill", "ic_entertainment", "ic_health", "ic_beauty",
            "ic_travel", "ic_pet", "ic_sport", "ic_phone", "ic_gift",
            "ic_award", "ic_work", "ic_savings", "ic_invest", "ic_other"
    };

    // 20 emoji hiển thị tương ứng với từng mã tên trong ICON_NAMES
    public static final String[] ICON_EMOJIS = {
            "🍔", "☕", "📚", "🛒", "🚗",
            "🏠", "⚡", "🎮", "💊", "💄",
            "✈️", "🐾", "🏋️", "📱", "🎁",
            "🎓", "💼", "💰", "📈", "⭐"
    };

    // 12 mã màu Hex dùng cho bảng chọn màu trong màn hình Quản lý danh mục
    public static final String[] COLORS = {
            "#0A5C36", "#FF5722", "#2196F3", "#9C27B0",
            "#009688", "#4CAF50", "#FFC107", "#E91E63",
            "#3F51B5", "#FF9800", "#795548", "#00BCD4"
    };

    /**
     * Đổi mã tên icon lưu trong SQLite (ví dụ "ic_food") sang emoji hiển thị ("🍔").
     * Nếu không tìm thấy hoặc null thì trả về biểu tượng ngôi sao mặc định "⭐".
     */
    public static String getEmoji(String iconName) {
        if (iconName != null) {
            for (int i = 0; i < ICON_NAMES.length; i++) {
                if (ICON_NAMES[i].equalsIgnoreCase(iconName)) {
                    return ICON_EMOJIS[i];
                }
            }
        }
        return "⭐";
    }

    /**
     * Chuyển chuỗi mã màu Hex (ví dụ "#FF5722") sang mã màu int của Android.
     * Bọc try-catch để nếu dữ liệu DB bị trống hoặc sai cú pháp sẽ dùng màu dự phòng fallbackHex.
     */
    public static int parseColor(String colorCode, String fallbackHex) {
        if (colorCode != null && !colorCode.trim().isEmpty()) {
            try {
                return Color.parseColor(colorCode.trim());
            } catch (Exception ignored) {
            }
        }
        return Color.parseColor(fallbackHex);
    }

    /**
     * Tạo màu mới giữ nguyên RGB của màu gốc nhưng thay đổi độ mờ alpha (0 = trong suốt, 255 = đục hoàn toàn).
     * Thường dùng để tạo màu nền pastel nhạt cùng tông với màu viền đậm.
     */
    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    /**
     * Vẽ nền hình tròn (OVAL) có nền trong mờ (alpha = 36) và viền đậm độ dày strokeDp.
     * Dùng bao quanh emoji danh mục ở Trang chủ, Thống kê, Chi tiết và Quản lý danh mục.
     */
    public static GradientDrawable createCircleBg(Context context, int borderColor, int strokeDp) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(withAlpha(borderColor, 36));
        circle.setStroke(dp(context, strokeDp), borderColor);
        return circle;
    }

    /**
     * Vẽ nền hình chữ nhật tô màu fillColor và bo tròn 4 góc bán kính radiusDp.
     * Dùng cho tab đang chọn, nhãn phần trăm và khung chọn danh mục.
     */
    public static GradientDrawable createRoundedBg(Context context, int fillColor, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        bg.setCornerRadius(dp(context, radiusDp));
        return bg;
    }

    /**
     * Quy đổi kích thước từ đơn vị dp sang pixel (px) theo mật độ điểm ảnh màn hình thiết bị.
     * Cần thiết vì các API giao diện trong Java (setStroke, setPadding, setCornerRadius...) nhận px.
     */
    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
