package com.vhu.smartspend.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.vhu.smartspend.R;

/**
 * Lớp hỗ trợ cảnh báo khi tổng chi tiêu trong tháng chạm hoặc vượt 100% hạn mức đã cài đặt.
 * Phát đồng thời 2 loại cảnh báo: Notification trên thanh trạng thái và AlertDialog trên màn hình.
 */
public class BudgetAlertHelper {

    // Mã định danh kênh thông báo (bắt buộc từ Android 8.0 / API 26 trở lên)
    private static final String CHANNEL_ID = "smart_spend_budget_alert_channel";
    // Mã cố định cho thông báo để lần cảnh báo sau cập nhật đè lên thông báo cũ, tránh spam
    private static final int NOTIFICATION_ID = 2026;

    /**
     * Kiểm tra tổng chi tiêu tháng hiện tại so với hạn mức; nếu vượt ngưỡng thì bật cảnh báo.
     * Được gọi tại HomeFragment.loadHomeData().
     *
     * @param context Context hiện tại để hiển thị AlertDialog và gửi Notification
     * @param spent   Tổng số tiền đã chi trong tháng hiện tại
     * @param limit   Hạn mức chi tiêu tháng người dùng thiết lập
     */
    public static void checkAndAlertMonthlyBudget(Context context, double spent, double limit) {
        // Chỉ cảnh báo khi có thiết lập hạn mức (> 0) và tổng chi đã đạt/vượt 100% hạn mức
        if (context == null || limit <= 0 || spent < limit) return;

        String message = "🚨 BÁO ĐỘNG: Ngân sách tổng tháng đã vượt 100% hạn mức! (Đã chi "
                + CurrencyUtils.formatVND(spent) + " / Hạn mức " + CurrencyUtils.formatVND(limit) + ")";

        // 1. Đẩy thông báo lên thanh trạng thái hệ thống
        sendNotification(context, "🚨 CẢNH BÁO VƯỢT NGÂN SÁCH!", message);

        // 2. Hiển thị hộp thoại cảnh báo trực tiếp trên màn hình Trang chủ
        new AlertDialog.Builder(context)
                .setTitle("🚨 Cảnh Báo Vượt Ngân Sách!")
                .setMessage(message + "\n\nHãy cân đối lại các khoản chi tiêu để đảm bảo kế hoạch tài chính!")
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setPositiveButton("Đã hiểu", null)
                .show();
    }

    /**
     * Tạo NotificationChannel (Android 8+), kiểm tra quyền POST_NOTIFICATIONS (Android 13+)
     * và gửi thông báo hiển thị đầy đủ nội dung (BigTextStyle).
     */
    private static void sendNotification(Context context, String title, String message) {
        // Android 8.0 (Oreo) trở lên bắt buộc đăng ký NotificationChannel trước khi bắn thông báo
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Cảnh báo ngân sách SmartSpend",
                    NotificationManager.IMPORTANCE_HIGH
            );
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        // Android 13 (Tiramisu) trở lên cần kiểm tra quyền runtime POST_NOTIFICATIONS để tránh SecurityException
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ActivityCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        // Dựng nội dung thông báo với BigTextStyle để không bị cắt ngắn chữ dài
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true); // Tự đóng thông báo khi người dùng chạm vào

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }
}
