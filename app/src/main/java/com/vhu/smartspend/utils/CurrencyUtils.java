package com.vhu.smartspend.utils;

import java.text.DecimalFormat;

/**
 * Lớp tiện ích dùng chung để định dạng số tiền sang chuẩn tiền tệ Việt Nam (VNĐ).
 */
public class CurrencyUtils {

    /**
     * Định dạng số tiền VNĐ có dấu phân cách hàng nghìn và hậu tố " đ".
     * Ví dụ: 50000.0 -> "50,000 đ", 4500000.0 -> "4,500,000 đ".
     *
     * @param amount Số tiền dạng double cần định dạng
     * @return Chuỗi tiền tệ đã định dạng để hiển thị lên TextView
     */
    public static String formatVND(double amount) {
        return new DecimalFormat("#,### đ").format(amount);
    }
}
