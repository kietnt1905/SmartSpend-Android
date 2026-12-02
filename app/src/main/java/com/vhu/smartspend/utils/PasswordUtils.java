package com.vhu.smartspend.utils;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Lớp tiện ích bảo mật mật khẩu bằng thuật toán băm một chiều BCrypt (thư viện jbcrypt).
 * BCrypt tự động sinh chuỗi muối (salt) ngẫu nhiên cho mỗi mật khẩu và làm chậm tốc độ băm
 * để chống dò mật khẩu (brute-force) cũng như bảng tra sẵn (Rainbow Table).
 */
public class PasswordUtils {

    /**
     * Băm mật khẩu gốc thành chuỗi BCrypt dài 60 ký tự (dạng "$2a$10$<salt><hash>") để lưu vào SQLite.
     * Mỗi lần gọi tạo 1 salt ngẫu nhiên mới nên 2 người đặt cùng mật khẩu vẫn có mã băm khác nhau.
     */
    public static String hashPassword(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    /**
     * Kiểm tra chuỗi mật khẩu đọc từ SQLite đã ở định dạng băm BCrypt hay chưa
     * (dựa trên 3 tiền tố chuẩn của BCrypt: $2a$, $2b$, $2y$).
     */
    public static boolean isHashed(String storedPassword) {
        return storedPassword != null
                && (storedPassword.startsWith("$2a$")
                || storedPassword.startsWith("$2b$")
                || storedPassword.startsWith("$2y$"));
    }

    /**
     * Đối chiếu mật khẩu người dùng vừa nhập với mật khẩu lưu trong SQLite.
     * - Nếu đã băm BCrypt: dùng BCrypt.checkpw() (tự tách salt từ storedPassword để băm lại và so sánh).
     * - Nếu chưa băm (tài khoản cũ trước khi nâng cấp): so sánh trực tiếp để tương thích ngược,
     *   sau đó UserDAO sẽ tự động băm và cập nhật lại vào DB.
     */
    public static boolean verifyPassword(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        if (isHashed(storedPassword)) {
            try {
                return BCrypt.checkpw(rawPassword, storedPassword);
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        return storedPassword.equals(rawPassword);
    }
}
