package com.vhu.smartspend.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.vhu.smartspend.R;
import com.vhu.smartspend.database.BudgetDAO;
import com.vhu.smartspend.database.UserDAO;
import com.vhu.smartspend.model.Budget;
import com.vhu.smartspend.model.User;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;
import com.vhu.smartspend.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Fragment Tài khoản & Cài đặt (Tab 3 trong MainActivity).
 * Cung cấp các chức năng: đổi/xóa ảnh đại diện, đổi tên hiển thị, cài đặt hạn mức tháng
 * (đồng bộ cả bảng `users` và `budgets`), mở màn hình Ngân sách theo danh mục, Quản lý danh mục,
 * đổi mật khẩu (có xác thực BCrypt) và đăng xuất an toàn.
 */
public class SettingFragment extends Fragment {

    private TextView tvUserFullName, tvUsername, tvMonthlyLimit;
    private ImageView imgAvatar;
    private SessionManager sessionManager;
    private UserDAO userDAO;
    private BudgetDAO budgetDAO;
    private double currentMonthlyLimit = 4500000;

    // Launcher chọn ảnh từ bộ nhớ thiết bị theo chuẩn Activity Result API (bắt buộc đăng ký trong onCreate)
    private ActivityResultLauncher<String[]> pickImageLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Dùng OpenDocument (thay vì GetContent) để xin được quyền đọc URI lâu dài sau khi khởi động lại app
        pickImageLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        try {
                            // Xin quyền đọc URI bền vững để ảnh đại diện không bị mất khi tắt/mở lại app
                            requireContext().getContentResolver().takePersistableUriPermission(
                                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (SecurityException ignored) {
                        }

                        // Lưu đồng bộ URI ảnh vào cả SQLite (UserDAO) và phiên hiện tại (SessionManager)
                        String uriString = uri.toString();
                        int userId = sessionManager.getUserId();
                        if (userId > 0) {
                            userDAO.updateAvatarUri(userId, uriString);
                        }
                        sessionManager.updateAvatarUri(uriString);
                        displayAvatar(uriString);
                        Toast.makeText(requireContext(), "Đã cập nhật ảnh đại diện!", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_setting, container, false);

        sessionManager = new SessionManager(requireContext());
        userDAO = new UserDAO(requireContext());
        budgetDAO = new BudgetDAO(requireContext());

        tvUserFullName = view.findViewById(R.id.tvUserFullName);
        tvUsername = view.findViewById(R.id.tvUsername);
        tvMonthlyLimit = view.findViewById(R.id.tvMonthlyLimit);
        imgAvatar = view.findViewById(R.id.imgAvatar);

        // Nạp thông tin hồ sơ (họ tên, @username, avatar) và hạn mức tháng hiện tại
        bindUserInfo();
        loadMonthlyLimit();

        // Gắn sự kiện cho các chức năng trên màn Cài đặt
        view.findViewById(R.id.layoutProfileAvatar).setOnClickListener(v -> showProfileOptionsDialog());
        view.findViewById(R.id.rowMonthlyLimit).setOnClickListener(v -> showEditMonthlyLimitDialog());
        view.findViewById(R.id.btnCategoryBudget).setOnClickListener(v ->
                startActivity(new Intent(requireActivity(), CategoryBudgetActivity.class)));
        view.findViewById(R.id.btnManageCategory).setOnClickListener(v ->
                startActivity(new Intent(requireActivity(), CategoryManageActivity.class)));
        view.findViewById(R.id.btnChangePassword).setOnClickListener(v -> showChangePasswordDialog());
        view.findViewById(R.id.btnLogout).setOnClickListener(v -> showLogoutConfirmDialog());

        return view;
    }

    /**
     * Lấy chuỗi tháng hiện tại theo chuẩn "yyyy-MM" để đồng bộ với bảng `budgets`.
     */
    private String getCurrentMonthYear() {
        Calendar cal = Calendar.getInstance();
        return String.format(Locale.getDefault(), "%04d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1);
    }

    /**
     * Hiển thị họ tên, username và ảnh đại diện.
     * Nếu phiên chưa lưu avatarUri thì đọc bổ sung từ SQLite để đồng bộ lại vào SessionManager.
     */
    private void bindUserInfo() {
        String fullName = sessionManager.getFullName();
        String username = sessionManager.getUsername();
        tvUserFullName.setText(!fullName.isEmpty() ? fullName : "Người dùng");
        tvUsername.setText(!username.isEmpty() ? "@" + username : "@smartspend");

        String avatarUri = sessionManager.getAvatarUri();
        if (avatarUri.isEmpty() && sessionManager.getUserId() > 0) {
            User user = userDAO.getUserById(sessionManager.getUserId());
            if (user != null && user.getAvatarUri() != null) {
                avatarUri = user.getAvatarUri();
                sessionManager.updateAvatarUri(avatarUri);
            }
        }
        displayAvatar(avatarUri);
    }

    /**
     * Vẽ ảnh đại diện từ URI lên ImageView; nếu rỗng hoặc không đọc được thì khôi phục icon mặc định.
     */
    private void displayAvatar(String uriString) {
        if (imgAvatar == null || !isAdded()) return;
        if (uriString != null && !uriString.trim().isEmpty()) {
            try {
                Uri uri = Uri.parse(uriString);
                imgAvatar.setImageURI(uri);
                imgAvatar.setPadding(0, 0, 0, 0);
                imgAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                return;
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        imgAvatar.setImageResource(R.drawable.ic_setting_person);
        int pad = CategoryUiHelper.dp(requireContext(), 14);
        imgAvatar.setPadding(pad, pad, pad, pad);
        imgAvatar.setScaleType(ImageView.ScaleType.CENTER);
    }

    /**
     * Đọc hạn mức chi tiêu tháng hiện tại (ưu tiên từ bảng `budgets`, fallback sang `users`).
     */
    private void loadMonthlyLimit() {
        int userId = sessionManager.getUserId();
        Budget monthlyBudget = budgetDAO.getTotalMonthlyBudget(userId, getCurrentMonthYear());
        if (monthlyBudget != null) {
            currentMonthlyLimit = monthlyBudget.getLimitAmount();
        } else {
            User user = userDAO.getUserById(userId);
            if (user != null) {
                currentMonthlyLimit = user.getMonthlyBudgetLimit();
            }
        }
        tvMonthlyLimit.setText(CurrencyUtils.formatVND(currentMonthlyLimit));
    }

    /**
     * Mở menu tùy chọn hồ sơ (động thêm mục "Xóa ảnh đại diện" nếu người dùng đang có ảnh).
     */
    private void showProfileOptionsDialog() {
        List<String> optionsList = new ArrayList<>();
        optionsList.add("Chọn ảnh đại diện mới");
        optionsList.add("Đổi tên hiển thị");

        String currentAvatar = sessionManager.getAvatarUri();
        boolean hasAvatar = currentAvatar != null && !currentAvatar.trim().isEmpty();
        if (hasAvatar) {
            optionsList.add("Xóa ảnh đại diện");
        }

        String[] options = optionsList.toArray(new String[0]);

        new AlertDialog.Builder(requireContext())
                .setTitle("Cập nhật thông tin hồ sơ")
                .setItems(options, (dialog, which) -> {
                    String selected = options[which];
                    if ("Chọn ảnh đại diện mới".equals(selected)) {
                        pickImageLauncher.launch(new String[]{"image/*"});
                    } else if ("Đổi tên hiển thị".equals(selected)) {
                        showEditFullNameDialog();
                    } else if ("Xóa ảnh đại diện".equals(selected)) {
                        removeAvatar();
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    /**
     * Xóa ảnh đại diện ở cả SQLite lẫn SessionManager và đặt lại icon mặc định.
     */
    private void removeAvatar() {
        int userId = sessionManager.getUserId();
        if (userId > 0) {
            userDAO.updateAvatarUri(userId, null);
        }
        sessionManager.updateAvatarUri(null);
        displayAvatar(null);
        Toast.makeText(requireContext(), "Đã xóa ảnh đại diện", Toast.LENGTH_SHORT).show();
    }

    /**
     * Hiển thị hộp thoại cho phép người dùng đổi họ và tên hiển thị.
     */
    private void showEditFullNameDialog() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setText(sessionManager.getFullName());
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(requireContext())
                .setTitle("Đổi tên hiển thị")
                .setView(wrapDialogInput(input))
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String newName = input.getText().toString().trim();
                    if (newName.isEmpty()) {
                        Toast.makeText(requireContext(), "Tên không được để trống", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    // Cập nhật đồng bộ ở cả SQLite và SessionManager
                    if (sessionManager.getUserId() > 0) {
                        userDAO.updateFullName(sessionManager.getUserId(), newName);
                    }
                    sessionManager.updateFullName(newName);
                    tvUserFullName.setText(newName);
                    Toast.makeText(requireContext(), "Đã cập nhật tên hiển thị!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /**
     * Hiển thị hộp thoại Đổi mật khẩu (inflate từ `dialog_change_password.xml` gồm 3 ô có nút ẩn/hiện mật khẩu).
     * Dùng `setOnShowListener` để tự kiểm soát nút "Cập nhật": chỉ đóng dialog khi đổi mật khẩu thành công,
     * nếu nhập sai sẽ hiện lỗi ngay trên ô tương ứng mà không làm mất hộp thoại.
     */
    private void showChangePasswordDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_change_password, null);
        EditText edtOldPass = dialogView.findViewById(R.id.edtOldPassword);
        EditText edtNewPass = dialogView.findViewById(R.id.edtNewPassword);
        EditText edtConfirmPass = dialogView.findViewById(R.id.edtConfirmNewPassword);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Thay đổi mật khẩu")
                .setView(dialogView)
                .setPositiveButton("Cập nhật", null) // Truyền null để ngăn Dialog tự đóng khi bấm nút
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String oldPass = edtOldPass.getText().toString().trim();
            String newPass = edtNewPass.getText().toString().trim();
            String confirmPass = edtConfirmPass.getText().toString().trim();

            if (oldPass.isEmpty()) {
                edtOldPass.setError("Vui lòng nhập mật khẩu hiện tại");
                edtOldPass.requestFocus();
                return;
            }

            // 1. Kiểm tra mật khẩu hiện tại có khớp với bản lưu trong SQLite (BCrypt) không
            int userId = sessionManager.getUserId();
            if (!userDAO.checkPassword(userId, oldPass)) {
                edtOldPass.setError("Mật khẩu hiện tại không chính xác");
                edtOldPass.requestFocus();
                return;
            }

            // 2. Tái sử dụng đúng quy tắc kiểm tra độ mạnh mật khẩu của RegisterActivity
            String passError = RegisterActivity.getPasswordError(newPass);
            if (passError != null) {
                edtNewPass.setError(passError);
                edtNewPass.requestFocus();
                return;
            }

            // 3. Kiểm tra khớp mật khẩu xác nhận
            if (!newPass.equals(confirmPass)) {
                edtConfirmPass.setError("Mật khẩu xác nhận không trùng khớp");
                edtConfirmPass.requestFocus();
                return;
            }

            // 4. Lưu mật khẩu mới (UserDAO tự băm BCrypt trước khi UPDATE)
            if (userDAO.updatePassword(userId, newPass)) {
                Toast.makeText(requireContext(), "Thay đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            } else {
                Toast.makeText(requireContext(), "Thay đổi mật khẩu thất bại, vui lòng thử lại!", Toast.LENGTH_SHORT).show();
            }
        }));

        dialog.show();
    }

    /**
     * Hiển thị hộp thoại nhập hạn mức chi tiêu tháng mới (chỉ cho nhập số > 0)
     * và lưu đồng bộ vào cả `users` và bảng `budgets` cho tháng hiện tại.
     */
    private void showEditMonthlyLimitDialog() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf((long) currentMonthlyLimit));
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(requireContext())
                .setTitle("Hạn mức chi tiêu tháng")
                .setMessage("Nhập số tiền hạn mức (VNĐ):")
                .setView(wrapDialogInput(input))
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String raw = input.getText().toString().trim();
                    if (raw.isEmpty()) return;
                    try {
                        double newLimit = Double.parseDouble(raw);
                        if (newLimit <= 0) {
                            Toast.makeText(requireContext(), "Hạn mức phải lớn hơn 0", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        int userId = sessionManager.getUserId();
                        if (userId > 0) {
                            userDAO.updateMonthlyLimit(userId, newLimit);
                            budgetDAO.saveOrUpdateBudget(userId, null, getCurrentMonthYear(), newLimit, 80);
                        }
                        currentMonthlyLimit = newLimit;
                        tvMonthlyLimit.setText(CurrencyUtils.formatVND(currentMonthlyLimit));
                        Toast.makeText(requireContext(), "Đã cập nhật hạn mức tháng!", Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Số tiền không hợp lệ", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /**
     * Hộp thoại xác nhận Đăng xuất: xóa phiên trong SessionManager và xóa sạch lịch sử Activity
     * (FLAG_ACTIVITY_CLEAR_TASK) để người dùng không bấm Back quay ngược lại màn chính được.
     */
    private void showLogoutConfirmDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất tài khoản không?")
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    sessionManager.logout();
                    Intent intent = new Intent(requireActivity(), LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    requireActivity().finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /**
     * Hàm tiện ích bọc EditText trong FrameLayout có padding 2 bên (20dp) để hộp thoại nhìn thoáng đẹp.
     */
    private FrameLayout wrapDialogInput(EditText input) {
        int pad = CategoryUiHelper.dp(requireContext(), 20);
        FrameLayout container = new FrameLayout(requireContext());
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);
        return container;
    }
}
