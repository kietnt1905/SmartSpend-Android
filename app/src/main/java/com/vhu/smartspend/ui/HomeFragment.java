package com.vhu.smartspend.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.vhu.smartspend.R;
import com.vhu.smartspend.database.BudgetDAO;
import com.vhu.smartspend.model.Budget;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.model.Transaction;
import com.vhu.smartspend.utils.BudgetAlertHelper;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;
import com.vhu.smartspend.utils.DateUtils;
import com.vhu.smartspend.utils.SessionManager;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Fragment Trang chủ (Tab 1 trong MainActivity).
 * Hiển thị tổng quan tài chính của người dùng:
 * - Lời chào + ảnh đại diện, Tổng số dư khả dụng (toàn thời gian), Tổng Thu & Chi tháng hiện tại.
 * - Thẻ tiến độ ngân sách tháng cơ bản (số ngày còn lại, đã dùng / hạn mức, thanh ProgressBar, còn lại/vượt).
 * - Danh sách tối đa 10 giao dịch gần đây nhất (đúc bằng LayoutInflater từ `item_recent_transaction.xml`).
 * - Nút nổi (+) thêm giao dịch và tự động gọi BudgetAlertHelper (cảnh báo 1 lần) khi chi vượt 100% hạn mức.
 */
public class HomeFragment extends Fragment {

    // Các thành phần hiển thị thông tin đầu trang và tổng quan tài chính
    private TextView tvUserName, tvTotalBalanceMain, tvHomeIncome, tvHomeExpense;
    // Các thành phần hiển thị thẻ tiến độ ngân sách tháng
    private TextView tvBudgetTitle, tvBudgetDaysLeft, tvBudgetUsed, tvBudgetLimit, tvBudgetRemaining;
    private ProgressBar pbHomeBudget;
    // Khu vực hiển thị gọn ngân sách từng danh mục nằm bên trong thẻ Ngân sách tháng
    private View layoutHomeCategoryBudgetSection;
    private LinearLayout layoutHomeCategoryBudgets;
    // Các thành phần hiển thị danh sách giao dịch gần đây
    private TextView tvRecentCount, tvEmptyRecentTransactions;
    private LinearLayout layoutRecentTransactions;
    private ImageView imgHomeAvatar;

    private BudgetDAO budgetDAO;
    private SessionManager sessionManager;

    /**
     * Nạp file XML giao diện `fragment_home.xml` thành đối tượng View cho Fragment.
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    /**
     * Ánh xạ các view và gắn sự kiện nút nổi thêm giao dịch sau khi View của Fragment được tạo.
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        budgetDAO = new BudgetDAO(requireContext());
        sessionManager = new SessionManager(requireContext());

        NestedScrollView scrollView = view.findViewById(R.id.nestedScrollViewHome);
        imgHomeAvatar = view.findViewById(R.id.imgHomeAvatar);
        tvUserName = view.findViewById(R.id.tvUserName);
        tvTotalBalanceMain = view.findViewById(R.id.tvTotalBalanceMain);
        tvHomeIncome = view.findViewById(R.id.tvHomeIncome);
        tvHomeExpense = view.findViewById(R.id.tvHomeExpense);
        tvBudgetTitle = view.findViewById(R.id.tvBudgetTitle);
        tvBudgetDaysLeft = view.findViewById(R.id.tvBudgetDaysLeft);
        tvBudgetUsed = view.findViewById(R.id.tvBudgetUsed);
        tvBudgetLimit = view.findViewById(R.id.tvBudgetLimit);
        pbHomeBudget = view.findViewById(R.id.pbHomeBudget);
        tvBudgetRemaining = view.findViewById(R.id.tvBudgetRemaining);
        layoutHomeCategoryBudgetSection = view.findViewById(R.id.layoutHomeCategoryBudgetSection);
        layoutHomeCategoryBudgets = view.findViewById(R.id.layoutHomeCategoryBudgets);
        tvRecentCount = view.findViewById(R.id.tvRecentCount);
        tvEmptyRecentTransactions = view.findViewById(R.id.tvEmptyRecentTransactions);
        layoutRecentTransactions = view.findViewById(R.id.layoutRecentTransactions);

        // Nút nổi (+) góc phải dưới -> mở AddEditTransactionActivity ở chế độ Thêm mới (không truyền ID)
        view.findViewById(R.id.fabAddTransaction).setOnClickListener(v ->
                startActivity(new Intent(requireActivity(), AddEditTransactionActivity.class)));

        // Đảm bảo màn hình luôn cuộn lên đầu trang sau khi vẽ xong
        if (scrollView != null) {
            scrollView.post(() -> scrollView.scrollTo(0, 0));
        }
    }

    /**
     * Tự động tải lại toàn bộ số liệu mỗi khi quay lại Trang chủ
     * (sau khi thêm/sửa/xóa giao dịch hoặc đổi tên, avatar, hạn mức bên tab Cài đặt).
     */
    @Override
    public void onResume() {
        super.onResume();
        loadHomeData();
    }

    /**
     * Đọc thông tin phiên, truy vấn tổng hợp từ BudgetDAO và cập nhật toàn bộ giao diện Trang chủ.
     */
    private void loadHomeData() {
        if (budgetDAO == null || getContext() == null) return;

        // 1. Hiển thị tên người dùng và ảnh đại diện từ SessionManager
        int userId = sessionManager.getUserId();
        if (userId <= 0) userId = 1;
        String fullName = sessionManager.getFullName();
        tvUserName.setText(!fullName.isEmpty() ? fullName : "Khách hàng");

        bindHomeAvatar(sessionManager.getAvatarUri());

        // 2. Xác định tháng hiện tại theo định dạng "yyyy-MM" để lọc thu/chi tháng
        Calendar cal = Calendar.getInstance();
        int month = cal.get(Calendar.MONTH) + 1;
        String monthYear = String.format(Locale.getDefault(), "%04d-%02d", cal.get(Calendar.YEAR), month);

        // 3. Truy vấn Tổng Thu tháng, Tổng Chi tháng và Số dư khả dụng toàn thời gian
        double income = budgetDAO.getTotalIncomeByMonth(userId, monthYear);
        double expense = budgetDAO.getTotalExpenseByMonth(userId, monthYear);
        double totalBalance = budgetDAO.getTotalBalance(userId);

        tvTotalBalanceMain.setText(CurrencyUtils.formatVND(totalBalance));
        tvHomeIncome.setText("+" + CurrencyUtils.formatVND(income));
        tvHomeExpense.setText("-" + CurrencyUtils.formatVND(expense));

        // 4. Lấy hạn mức ngân sách tháng và cập nhật thẻ tiến độ ngân sách cơ bản
        Budget monthlyBudget = budgetDAO.getTotalMonthlyBudget(userId, monthYear);
        double budgetLimit = monthlyBudget != null ? monthlyBudget.getLimitAmount() : 0;

        updateBudgetCard(month, expense, budgetLimit > 0 ? budgetLimit : 5000000, cal);

        // 5. Hiển thị tóm tắt gọn các ngân sách theo danh mục ngay trong thẻ Ngân sách tháng
        loadHomeCategoryBudgets(userId, monthYear);

        // 6. Hiển thị 10 giao dịch gần đây nhất
        loadRecentTransactions(userId);

        // 7. Kiểm tra và phát cảnh báo 1 lần duy nhất nếu chi tiêu tháng chạm/vượt 100% hạn mức
        BudgetAlertHelper.checkAndAlertMonthlyBudget(getContext(), userId, monthYear, expense, budgetLimit);
    }

    /**
     * Hiển thị ảnh đại diện người dùng trên thanh chào; nếu chưa chọn ảnh hoặc lỗi URI thì hiện icon mặc định.
     */
    private void bindHomeAvatar(String avatarUri) {
        if (imgHomeAvatar == null) return;
        if (!TextUtils.isEmpty(avatarUri)) {
            try {
                imgHomeAvatar.setImageURI(Uri.parse(avatarUri));
                imgHomeAvatar.setPadding(0, 0, 0, 0);
                imgHomeAvatar.setImageTintList(null);
                imgHomeAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                return;
            } catch (Exception ignored) {
            }
        }
        // Trạng thái mặc định khi chưa có ảnh đại diện
        imgHomeAvatar.setImageResource(R.drawable.ic_account);
        imgHomeAvatar.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        int pad = CategoryUiHelper.dp(requireContext(), 10);
        imgHomeAvatar.setPadding(pad, pad, pad, pad);
    }

    /**
     * Tính toán số ngày còn lại trong tháng, phần trăm đã dùng (chặn trần 100%) và trạng thái còn lại/vượt ngân sách.
     */
    private void updateBudgetCard(int month, double expense, double limit, Calendar cal) {
        int daysLeft = cal.getActualMaximum(Calendar.DAY_OF_MONTH) - cal.get(Calendar.DAY_OF_MONTH);
        double remaining = limit - expense;
        int percent = limit > 0 ? (int) Math.min(100, Math.round((expense * 100.0) / limit)) : 0;

        tvBudgetTitle.setText("Ngân sách tháng " + month);
        tvBudgetDaysLeft.setText("Còn " + daysLeft + " ngày");
        tvBudgetUsed.setText("Đã dùng: " + CurrencyUtils.formatVND(expense));
        tvBudgetLimit.setText("Hạn mức: " + CurrencyUtils.formatVND(limit));
        pbHomeBudget.setProgress(percent);

        if (remaining >= 0) {
            tvBudgetRemaining.setText("Còn lại " + CurrencyUtils.formatVND(remaining));
            tvBudgetRemaining.setTextColor(Color.parseColor("#1565C0"));
        } else {
            tvBudgetRemaining.setText("Vượt ngân sách " + CurrencyUtils.formatVND(Math.abs(remaining)));
            tvBudgetRemaining.setTextColor(Color.parseColor("#C62828"));
        }
    }

    /**
     * Hiển thị tóm tắt gọn các ngân sách theo danh mục ngay bên trong thẻ Ngân sách tháng (không dùng icon).
     * Ẩn hoàn toàn khu vực này nếu tháng hiện tại chưa đặt hạn mức cho danh mục nào.
     */
    private void loadHomeCategoryBudgets(int userId, String monthYear) {
        List<Budget> list = budgetDAO.getCategoryBudgetsWithSpent(userId, monthYear);
        layoutHomeCategoryBudgets.removeAllViews();

        if (list.isEmpty()) {
            layoutHomeCategoryBudgetSection.setVisibility(View.GONE);
            return;
        }
        layoutHomeCategoryBudgetSection.setVisibility(View.VISIBLE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < list.size(); i++) {
            Budget b = list.get(i);
            View row = inflater.inflate(R.layout.item_home_category_budget, layoutHomeCategoryBudgets, false);
            if (i == list.size() - 1) {
                ((ViewGroup.MarginLayoutParams) row.getLayoutParams()).bottomMargin = 0;
            }

            TextView tvName = row.findViewById(R.id.tvHomeCatBudgetName);
            TextView tvInfo = row.findViewById(R.id.tvHomeCatBudgetInfo);
            ProgressBar pb = row.findViewById(R.id.pbHomeCatBudget);

            double spent = b.getSpentAmount();
            double limit = b.getLimitAmount();
            int alertPercent = b.getAlertPercent() > 0 ? b.getAlertPercent() : 80;
            int rawPercent = limit > 0 ? (int) Math.round((spent * 100.0) / limit) : 0;

            tvName.setText(b.getCategoryName() != null ? b.getCategoryName() : "Danh mục");
            tvInfo.setText(CurrencyUtils.formatVND(spent) + " / " + CurrencyUtils.formatVND(limit) + " (" + rawPercent + "%)");
            pb.setProgress(Math.min(100, Math.max(0, rawPercent)));

            int barColor;
            int textColor;
            if (rawPercent >= 100) {
                barColor = Color.parseColor("#DC2626");
                textColor = Color.parseColor("#C62828");
            } else if (rawPercent >= alertPercent) {
                barColor = Color.parseColor("#D97706");
                textColor = Color.parseColor("#B45309");
            } else {
                barColor = Color.parseColor("#0B5A4B");
                textColor = Color.parseColor("#475569");
            }
            pb.setProgressTintList(ColorStateList.valueOf(barColor));
            tvInfo.setTextColor(textColor);

            layoutHomeCategoryBudgets.addView(row);
        }
    }

    /**
     * Nạp tối đa 10 giao dịch mới nhất và dùng LayoutInflater đúc mẫu `item_recent_transaction.xml`
     * thêm vào LinearLayout `layoutRecentTransactions`. Bấm vào từng dòng sẽ mở TransactionDetailActivity.
     */
    private void loadRecentTransactions(int userId) {
        List<Transaction> list = budgetDAO.getRecentTransactions(userId, 10);
        tvRecentCount.setText(String.valueOf(list.size()));
        layoutRecentTransactions.removeAllViews();

        // Hiển thị thông báo rỗng nếu người dùng chưa có giao dịch nào
        if (list.isEmpty()) {
            tvEmptyRecentTransactions.setVisibility(View.VISIBLE);
            return;
        }
        tvEmptyRecentTransactions.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < list.size(); i++) {
            Transaction tx = list.get(i);
            boolean isIncome = Category.TYPE_INCOME.equalsIgnoreCase(tx.getCategoryType());

            View row = inflater.inflate(R.layout.item_recent_transaction, layoutRecentTransactions, false);
            // Bỏ khoảng cách dưới của phần tử cuối để khung danh sách gọn đẹp
            if (i == list.size() - 1) {
                ((ViewGroup.MarginLayoutParams) row.getLayoutParams()).bottomMargin = 0;
            }

            TextView tvIcon = row.findViewById(R.id.tvTxIcon);
            TextView tvTitle = row.findViewById(R.id.tvTxTitle);
            TextView tvSub = row.findViewById(R.id.tvTxSub);
            TextView tvAmount = row.findViewById(R.id.tvTxAmount);

            // Vẽ vòng tròn màu + emoji của danh mục
            int borderColor = CategoryUiHelper.parseColor(tx.getCategoryColorCode(), isIncome ? "#0A5C36" : "#C62828");
            tvIcon.setBackground(CategoryUiHelper.createCircleBg(requireContext(), borderColor, 2));
            tvIcon.setText(CategoryUiHelper.getEmoji(tx.getCategoryIconName()));

            // Tiêu đề giao dịch và dòng phụ "Tên danh mục • dd/MM/yyyy"
            tvTitle.setText(!TextUtils.isEmpty(tx.getTitle()) ? tx.getTitle() : tx.getCategoryName());
            String cat = !TextUtils.isEmpty(tx.getCategoryName()) ? tx.getCategoryName() : "Khác";
            tvSub.setText(cat + " • " + DateUtils.formatToDisplay(tx.getTransactionDate()));

            // Số tiền kèm dấu +/- và nền màu xanh/đỏ
            tvAmount.setText((isIncome ? "+" : "-") + CurrencyUtils.formatVND(tx.getAmount()));
            tvAmount.setTextColor(Color.parseColor(isIncome ? "#047857" : "#B91C1C"));
            tvAmount.setBackgroundResource(isIncome ? R.drawable.bg_tx_amount_income : R.drawable.bg_tx_amount_expense);

            // Chạm vào 1 dòng -> mở màn hình Chi tiết giao dịch kèm transaction_id
            row.setOnClickListener(v -> {
                Intent intent = new Intent(requireActivity(), TransactionDetailActivity.class);
                intent.putExtra("transaction_id", tx.getTransactionId());
                startActivity(intent);
            });

            layoutRecentTransactions.addView(row);
        }
    }
}
