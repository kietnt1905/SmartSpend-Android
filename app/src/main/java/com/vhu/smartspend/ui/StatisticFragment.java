package com.vhu.smartspend.ui;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SearchView;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.vhu.smartspend.R;
import com.vhu.smartspend.adapter.StatisticCategoryAdapter;
import com.vhu.smartspend.database.BudgetDAO;
import com.vhu.smartspend.database.BudgetDAO.CategorySummary;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;
import com.vhu.smartspend.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Fragment Thống kê Thu / Chi (Tab 2 trong MainActivity).
 * Hỗ trợ:
 * - Lọc linh hoạt theo 3 mốc thời gian: Ngày / Tháng / Năm (có nút tiến/lùi kỳ & hộp thoại chọn ngày/tháng/năm).
 * - Chuyển đổi giữa 2 chế độ Chi tiêu và Thu nhập, tự tính Tổng thu, Tổng chi, Chênh lệch ròng (Net Balance)
 *   và badge % so sánh với kỳ liền trước.
 * - Tìm kiếm danh mục theo thời gian thực (SearchView), sắp xếp 4 tiêu chí (PopupMenu)
 *   và bấm vào từng danh mục để xem chi tiết giao dịch theo ngày (CategoryTransactionsActivity).
 */
public class StatisticFragment extends Fragment {

    // Hằng số 3 tab lọc thời gian
    private static final int TAB_DAY = 0;
    private static final int TAB_MONTH = 1;
    private static final int TAB_YEAR = 2;

    // Hằng số 4 chế độ sắp xếp danh sách danh mục
    private static final int SORT_PERCENT_DESC = 0;  // % cao nhất (tổng tiền giảm dần)
    private static final int SORT_PERCENT_ASC = 1;   // % thấp nhất (tổng tiền tăng dần)
    private static final int SORT_TX_COUNT_DESC = 2; // Nhiều giao dịch nhất
    private static final int SORT_NAME_ASC = 3;      // Tên danh mục A-Z

    // Các thành phần giao diện trên fragment_statistic.xml
    private TextView tabDay, tabMonth, tabYear, tabExpense, tabIncome;
    private TextView tvDateRangeDisplay, tvOverviewTitle, tvComparisonBadge, tvTotalExpenseMain;
    private MaterialCardView cardOverviewSub, cardNetBalance;
    private TextView tvOverviewSubLabel, tvTotalIncome, tvNetBalance;
    private TextView tvCategorySectionTitle, tvSortOrder, tvEmptyState;
    private SearchView svTransactionSearch;
    private RecyclerView rvCategorySpending;

    private BudgetDAO budgetDAO;
    private SessionManager sessionManager;
    // Danh sách gốc đọc từ SQLite cho kỳ hiện tại (dùng để lọc tìm kiếm & sắp xếp trên bộ nhớ mà không phải query lại)
    private List<CategorySummary> allCategories = new ArrayList<>();
    private double currentMainTotal = 0;

    // Các biến trạng thái thời gian & bộ lọc hiện tại
    private int selectedYear, selectedMonth, selectedDay; // Lưu ý: selectedMonth chạy 0..11 theo chuẩn Calendar
    private int currentTab = TAB_MONTH;
    private boolean isExpenseMode = true;
    private int currentSortMode = SORT_PERCENT_DESC;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_statistic, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        budgetDAO = new BudgetDAO(requireContext());
        sessionManager = new SessionManager(requireContext());

        // Khởi tạo ngày/tháng/năm mặc định theo thời điểm hiện tại của thiết bị
        Calendar cal = Calendar.getInstance();
        selectedYear = cal.get(Calendar.YEAR);
        selectedMonth = cal.get(Calendar.MONTH);
        selectedDay = cal.get(Calendar.DAY_OF_MONTH);

        initViews(view);
        setupEvents(view);
        updateTabStyles();
        updateDateDisplay();
        loadStatisticData();

        NestedScrollView scrollView = view.findViewById(R.id.nestedScrollView);
        if (scrollView != null) {
            scrollView.post(() -> scrollView.scrollTo(0, 0));
        }
    }

    /**
     * Tải lại số liệu thống kê mỗi khi quay về màn hình (ví dụ sau khi sửa giao dịch ở CategoryTransactionsActivity).
     */
    @Override
    public void onResume() {
        super.onResume();
        if (budgetDAO != null) loadStatisticData();
    }

    /**
     * Ánh xạ toàn bộ view và cấu hình LinearLayoutManager dọc cho RecyclerView.
     */
    private void initViews(View view) {
        tabDay = view.findViewById(R.id.tabDay);
        tabMonth = view.findViewById(R.id.tabMonth);
        tabYear = view.findViewById(R.id.tabYear);
        tabExpense = view.findViewById(R.id.tabExpense);
        tabIncome = view.findViewById(R.id.tabIncome);
        tvDateRangeDisplay = view.findViewById(R.id.tvDateRangeDisplay);

        tvOverviewTitle = view.findViewById(R.id.tvOverviewTitle);
        tvComparisonBadge = view.findViewById(R.id.tvComparisonBadge);
        tvTotalExpenseMain = view.findViewById(R.id.tvTotalExpenseMain);
        cardOverviewSub = view.findViewById(R.id.cardOverviewSub);
        cardNetBalance = view.findViewById(R.id.cardNetBalance);
        tvOverviewSubLabel = view.findViewById(R.id.tvOverviewSubLabel);
        tvTotalIncome = view.findViewById(R.id.tvTotalIncome);
        tvNetBalance = view.findViewById(R.id.tvNetBalance);

        tvCategorySectionTitle = view.findViewById(R.id.tvCategorySectionTitle);
        tvSortOrder = view.findViewById(R.id.tvSortOrder);
        tvEmptyState = view.findViewById(R.id.tvEmptyState);
        svTransactionSearch = view.findViewById(R.id.svTransactionSearch);
        rvCategorySpending = view.findViewById(R.id.rvCategorySpending);
        rvCategorySpending.setLayoutManager(new LinearLayoutManager(requireContext()));
    }

    /**
     * Gắn toàn bộ sự kiện tương tác: tab Ngày/Tháng/Năm, nút tiến/lùi kỳ, chọn lịch, tab Chi/Thu, tìm kiếm & sắp xếp.
     */
    private void setupEvents(View view) {
        // Dùng chung 1 listener cho cả 3 tab thời gian
        View.OnClickListener timeListener = v -> {
            if (v.getId() == R.id.tabDay) currentTab = TAB_DAY;
            else if (v.getId() == R.id.tabYear) currentTab = TAB_YEAR;
            else currentTab = TAB_MONTH;
            clampSelectedDay();
            updateTabStyles();
            updateDateDisplay();
            loadStatisticData();
        };
        tabDay.setOnClickListener(timeListener);
        tabMonth.setOnClickListener(timeListener);
        tabYear.setOnClickListener(timeListener);

        // Nút mũi tên lùi/tiến 1 kỳ (< và >) và bấm vào giữa để mở hộp thoại chọn kỳ nhanh
        view.findViewById(R.id.btnPrevDate).setOnClickListener(v -> {
            adjustDate(-1);
            loadStatisticData();
        });
        view.findViewById(R.id.btnNextDate).setOnClickListener(v -> {
            adjustDate(1);
            loadStatisticData();
        });
        view.findViewById(R.id.cardDateRangePicker).setOnClickListener(v -> openDatePicker());

        // Chuyển đổi giữa 2 chế độ Chi tiêu / Thu nhập
        tabExpense.setOnClickListener(v -> {
            isExpenseMode = true;
            updateTabStyles();
            loadStatisticData();
        });
        tabIncome.setOnClickListener(v -> {
            isExpenseMode = false;
            updateTabStyles();
            loadStatisticData();
        });

        // Lọc danh sách danh mục theo thời gian thực mỗi khi người dùng gõ từ khóa vào SearchView
        svTransactionSearch.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                filterAndShowList(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterAndShowList(newText);
                return true;
            }
        });

        tvSortOrder.setOnClickListener(v -> showSortMenu());
    }

    /**
     * Tô màu nền viên thuốc nổi bật cho tab thời gian (xanh lá đậm) và tab Chi (đỏ) / Thu (xanh) đang chọn.
     */
    private void updateTabStyles() {
        TextView[] timeTabs = {tabDay, tabMonth, tabYear};
        for (TextView tab : timeTabs) {
            tab.setTextColor(Color.parseColor("#666666"));
            tab.setBackground(null);
        }
        TextView activeTime = currentTab == TAB_DAY ? tabDay : (currentTab == TAB_YEAR ? tabYear : tabMonth);
        activeTime.setTextColor(Color.WHITE);
        activeTime.setBackground(CategoryUiHelper.createRoundedBg(requireContext(), Color.parseColor("#0B5A4B"), 17));

        tabExpense.setTextColor(isExpenseMode ? Color.WHITE : Color.parseColor("#666666"));
        tabExpense.setBackground(isExpenseMode
                ? CategoryUiHelper.createRoundedBg(requireContext(), Color.parseColor("#D32F2F"), 17) : null);

        tabIncome.setTextColor(isExpenseMode ? Color.parseColor("#666666") : Color.WHITE);
        tabIncome.setBackground(isExpenseMode
                ? null : CategoryUiHelper.createRoundedBg(requireContext(), Color.parseColor("#0B8043"), 17));
    }

    /**
     * Hiện PopupMenu gồm 4 tiêu chí sắp xếp và lập tức sắp xếp lại danh sách đang hiển thị.
     */
    private void showSortMenu() {
        PopupMenu popup = new PopupMenu(requireContext(), tvSortOrder);
        popup.getMenu().add(0, SORT_PERCENT_DESC, 0, "% cao nhất");
        popup.getMenu().add(0, SORT_PERCENT_ASC, 1, "% thấp nhất");
        popup.getMenu().add(0, SORT_TX_COUNT_DESC, 2, "Nhiều giao dịch nhất");
        popup.getMenu().add(0, SORT_NAME_ASC, 3, "Tên danh mục (A-Z)");

        popup.setOnMenuItemClickListener(item -> {
            currentSortMode = item.getItemId();
            String[] labels = {
                    "Sắp xếp: % cao nhất ▾",
                    "Sắp xếp: % thấp nhất ▾",
                    "Sắp xếp: Nhiều giao dịch ▾",
                    "Sắp xếp: Tên A-Z ▾"
            };
            tvSortOrder.setText(labels[currentSortMode]);
            filterAndShowList(svTransactionSearch.getQuery().toString());
            return true;
        });
        popup.show();
    }

    /**
     * Mở bộ chọn thời gian phù hợp với tab hiện tại:
     * - Tab Ngày: dùng DatePickerDialog chuẩn của Android.
     * - Tab Tháng / Năm: tự dựng AlertDialog chứa bánh xe NumberPicker (Tháng T1..T12 và/hoặc Năm).
     */
    private void openDatePicker() {
        if (currentTab == TAB_DAY) {
            new DatePickerDialog(requireContext(), (v, y, m, d) -> {
                selectedYear = y;
                selectedMonth = m;
                selectedDay = d;
                updateDateDisplay();
                loadStatisticData();
            }, selectedYear, selectedMonth, selectedDay).show();
            return;
        }

        int pad = CategoryUiHelper.dp(requireContext(), 16);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER);
        container.setPadding(pad, pad, pad, pad / 2);

        NumberPicker npMonth = new NumberPicker(requireContext());
        if (currentTab == TAB_MONTH) {
            npMonth.setMinValue(1);
            npMonth.setMaxValue(12);
            npMonth.setValue(selectedMonth + 1);
            npMonth.setDisplayedValues(new String[]{"T1", "T2", "T3", "T4", "T5", "T6", "T7", "T8", "T9", "T10", "T11", "T12"});
            container.addView(createPickerColumn("Tháng", npMonth));
        }

        NumberPicker npYear = new NumberPicker(requireContext());
        npYear.setMinValue(Math.min(2020, selectedYear - 5));
        npYear.setMaxValue(Math.max(2035, selectedYear + 5));
        npYear.setValue(selectedYear);
        npYear.setWrapSelectorWheel(false);
        container.addView(createPickerColumn("Năm", npYear));

        new AlertDialog.Builder(requireContext())
                .setTitle(currentTab == TAB_YEAR ? "Chọn năm" : "Chọn tháng và năm")
                .setView(container)
                .setPositiveButton("Chọn", (dialog, which) -> {
                    if (currentTab == TAB_MONTH) selectedMonth = npMonth.getValue() - 1;
                    selectedYear = npYear.getValue();
                    clampSelectedDay();
                    updateDateDisplay();
                    loadStatisticData();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /**
     * Hàm tiện ích tạo 1 cột gồm nhãn tiêu đề phía trên và bánh xe NumberPicker phía dưới.
     */
    private LinearLayout createPickerColumn(String title, NumberPicker picker) {
        LinearLayout col = new LinearLayout(requireContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText(title);
        tvLabel.setTextSize(13f);
        tvLabel.setTypeface(null, Typeface.BOLD);
        tvLabel.setTextColor(Color.parseColor("#0B5A4B"));

        col.addView(tvLabel);
        col.addView(picker);
        return col;
    }

    /**
     * Tăng hoặc giảm kỳ thời gian đang xem (`delta = -1` là lùi 1 kỳ, `+1` là tiến 1 kỳ).
     */
    private void adjustDate(int delta) {
        if (currentTab == TAB_DAY) {
            Calendar cal = Calendar.getInstance();
            cal.set(selectedYear, selectedMonth, selectedDay);
            cal.add(Calendar.DAY_OF_MONTH, delta);
            selectedYear = cal.get(Calendar.YEAR);
            selectedMonth = cal.get(Calendar.MONTH);
            selectedDay = cal.get(Calendar.DAY_OF_MONTH);
        } else if (currentTab == TAB_MONTH) {
            selectedMonth += delta;
            if (selectedMonth > 11) {
                selectedMonth = 0;
                selectedYear++;
            } else if (selectedMonth < 0) {
                selectedMonth = 11;
                selectedYear--;
            }
            clampSelectedDay();
        } else {
            selectedYear += delta;
            clampSelectedDay();
        }
        updateDateDisplay();
    }

    /**
     * Ép `selectedDay` không vượt quá số ngày tối đa của tháng đang chọn
     * (tránh lỗi ví dụ đang chọn 31/03 rồi chuyển sang tháng 2 chỉ có 28/29 ngày).
     */
    private void clampSelectedDay() {
        Calendar cal = Calendar.getInstance();
        cal.set(selectedYear, selectedMonth, 1);
        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        if (selectedDay > maxDay) selectedDay = maxDay;
        if (selectedDay < 1) selectedDay = 1;
    }

    /**
     * Cập nhật dòng chữ hiển thị mốc thời gian đang xem ("dd/MM/yyyy", "Tháng MM/yyyy" hoặc "Năm yyyy").
     */
    private void updateDateDisplay() {
        if (currentTab == TAB_DAY) {
            tvDateRangeDisplay.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d",
                    selectedDay, selectedMonth + 1, selectedYear));
        } else if (currentTab == TAB_YEAR) {
            tvDateRangeDisplay.setText(String.format(Locale.getDefault(), "Năm %04d", selectedYear));
        } else {
            tvDateRangeDisplay.setText(String.format(Locale.getDefault(), "Tháng %02d/%04d",
                    selectedMonth + 1, selectedYear));
        }
    }

    /**
     * Truy vấn toàn bộ số liệu thống kê kỳ hiện tại và kỳ trước từ BudgetDAO rồi cập nhật thẻ tổng quan + danh sách.
     */
    private void loadStatisticData() {
        int userId = sessionManager.getUserId() > 0 ? sessionManager.getUserId() : 1;
        String datePrefix = getDatePrefix(false);
        String prevPrefix = getDatePrefix(true);

        // 1. Lấy tổng chi, tổng thu của kỳ hiện tại và tính chênh lệch ròng (Thu - Chi)
        double totalExpense = budgetDAO.getTotalAmountByDatePrefix(userId, Category.TYPE_EXPENSE, datePrefix);
        double totalIncome = budgetDAO.getTotalAmountByDatePrefix(userId, Category.TYPE_INCOME, datePrefix);
        double netBalance = totalIncome - totalExpense;

        // 2. Lấy số liệu kỳ liền trước cùng loại (Chi hoặc Thu) để tính % tăng/giảm
        String activeType = isExpenseMode ? Category.TYPE_EXPENSE : Category.TYPE_INCOME;
        currentMainTotal = isExpenseMode ? totalExpense : totalIncome;
        double prevAmount = budgetDAO.getTotalAmountByDatePrefix(userId, activeType, prevPrefix);

        // 3. Cập nhật nhãn và bảng màu thẻ tổng quan tùy theo đang ở chế độ Chi tiêu hay Thu nhập
        if (isExpenseMode) {
            tvOverviewTitle.setText("Tổng chi tiêu");
            tvTotalExpenseMain.setText(totalExpense > 0 ? "-" + CurrencyUtils.formatVND(totalExpense) : "0 đ");
            tvTotalExpenseMain.setTextColor(Color.parseColor("#DC2626"));

            tvOverviewSubLabel.setText("Tổng thu");
            tvOverviewSubLabel.setTextColor(Color.parseColor("#047857"));
            tvTotalIncome.setText(totalIncome > 0 ? "+" + CurrencyUtils.formatVND(totalIncome) : "0 đ");
            tvTotalIncome.setTextColor(Color.parseColor("#065F46"));
            cardOverviewSub.setCardBackgroundColor(Color.parseColor("#ECFDF5"));
            cardOverviewSub.setStrokeColor(Color.parseColor("#D1FAE5"));

            tvCategorySectionTitle.setText("Chi tiết chi tiêu");
            tvEmptyState.setText("Chưa có dữ liệu chi tiêu trong khoảng thời gian này.");
        } else {
            tvOverviewTitle.setText("Tổng thu nhập");
            tvTotalExpenseMain.setText(totalIncome > 0 ? "+" + CurrencyUtils.formatVND(totalIncome) : "0 đ");
            tvTotalExpenseMain.setTextColor(Color.parseColor("#059669"));

            tvOverviewSubLabel.setText("Tổng chi");
            tvOverviewSubLabel.setTextColor(Color.parseColor("#B91C1C"));
            tvTotalIncome.setText(totalExpense > 0 ? "-" + CurrencyUtils.formatVND(totalExpense) : "0 đ");
            tvTotalIncome.setTextColor(Color.parseColor("#991B1B"));
            cardOverviewSub.setCardBackgroundColor(Color.parseColor("#FEF2F2"));
            cardOverviewSub.setStrokeColor(Color.parseColor("#FECACA"));

            tvCategorySectionTitle.setText("Chi tiết thu nhập");
            tvEmptyState.setText("Chưa có dữ liệu thu nhập trong khoảng thời gian này.");
        }

        // 4. Cập nhật thẻ Chênh lệch ròng (dương -> xanh dương, âm -> đỏ)
        boolean isNegativeNet = netBalance < 0;
        tvNetBalance.setText(netBalance == 0 ? "0 đ"
                : (isNegativeNet ? "-" : "+") + CurrencyUtils.formatVND(Math.abs(netBalance)));
        tvNetBalance.setTextColor(Color.parseColor(isNegativeNet ? "#B91C1C" : "#1E40AF"));
        cardNetBalance.setCardBackgroundColor(Color.parseColor(isNegativeNet ? "#FEF2F2" : "#EFF6FF"));
        cardNetBalance.setStrokeColor(Color.parseColor(isNegativeNet ? "#FECACA" : "#DBEAFE"));

        // 5. Cập nhật nhãn % so sánh với kỳ trước
        updateComparisonBadge(currentMainTotal, prevAmount);

        // 6. Tải danh sách gom nhóm theo từng danh mục rồi áp dụng bộ lọc tìm kiếm & sắp xếp
        allCategories = budgetDAO.getCategorySummaryByDatePrefix(userId, activeType, datePrefix);
        filterAndShowList(svTransactionSearch.getQuery().toString());
    }

    /**
     * Tính % tăng/giảm so với kỳ liền trước và tô màu theo ngữ nghĩa tài chính:
     * - Chi tiêu: giảm (<= 0%) là TỐT (xanh), tăng là XẤU (đỏ).
     * - Thu nhập: tăng (>= 0%) là TỐT (xanh), giảm là XẤU (đỏ).
     */
    private void updateComparisonBadge(double currentAmount, double prevAmount) {
        if (prevAmount <= 0) {
            tvComparisonBadge.setVisibility(View.GONE);
            return;
        }
        long diffPct = Math.round(((currentAmount - prevAmount) / prevAmount) * 100.0);
        boolean isGood = isExpenseMode ? (diffPct <= 0) : (diffPct >= 0);

        tvComparisonBadge.setVisibility(View.VISIBLE);
        tvComparisonBadge.setText((diffPct >= 0 ? "↑ +" : "↓ ") + diffPct + "% vs kỳ trước");
        tvComparisonBadge.setTextColor(Color.parseColor(isGood ? "#047857" : "#B91C1C"));
        tvComparisonBadge.setBackground(CategoryUiHelper.createRoundedBg(
                requireContext(), Color.parseColor(isGood ? "#D1FAE5" : "#FEE2E2"), 17));
    }

    /**
     * Lọc danh sách `allCategories` theo từ khóa tìm kiếm, sắp xếp theo `currentSortMode`
     * và đổ vào RecyclerView thông qua StatisticCategoryAdapter.
     */
    private void filterAndShowList(String query) {
        String keyword = query != null ? query.trim().toLowerCase(Locale.getDefault()) : "";
        List<CategorySummary> filtered = new ArrayList<>();
        for (CategorySummary item : allCategories) {
            String name = item.name != null ? item.name : "";
            if (keyword.isEmpty() || name.toLowerCase(Locale.getDefault()).contains(keyword)) {
                filtered.add(item);
            }
        }

        // Sắp xếp theo 1 trong 4 tiêu chí đang chọn
        filtered.sort((a, b) -> {
            if (currentSortMode == SORT_PERCENT_ASC) return Double.compare(a.totalAmount, b.totalAmount);
            if (currentSortMode == SORT_TX_COUNT_DESC) {
                int cmp = Integer.compare(b.transactionCount, a.transactionCount);
                return cmp != 0 ? cmp : Double.compare(b.totalAmount, a.totalAmount);
            }
            if (currentSortMode == SORT_NAME_ASC) {
                String nA = a.name != null ? a.name : "";
                String nB = b.name != null ? b.name : "";
                return nA.compareToIgnoreCase(nB);
            }
            return Double.compare(b.totalAmount, a.totalAmount);
        });

        boolean isEmpty = filtered.isEmpty();
        tvEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvCategorySpending.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        if (!isEmpty) {
            rvCategorySpending.setAdapter(new StatisticCategoryAdapter(
                    requireContext(), filtered, currentMainTotal, isExpenseMode, this::openCategoryTransactions));
        }
    }

    /**
     * Tạo chuỗi tiền tố ngày khớp với cột `transaction_date` ("yyyy-MM-dd") trong SQLite:
     * - TAB_DAY  : "yyyy-MM-dd" (kỳ trước lùi 1 ngày)
     * - TAB_MONTH: "yyyy-MM"    (kỳ trước lùi 1 tháng, tự cuộn năm nếu đang tháng 1)
     * - TAB_YEAR : "yyyy"       (kỳ trước lùi 1 năm)
     */
    private String getDatePrefix(boolean previousPeriod) {
        if (currentTab == TAB_DAY) {
            Calendar cal = Calendar.getInstance();
            cal.set(selectedYear, selectedMonth, selectedDay);
            if (previousPeriod) cal.add(Calendar.DAY_OF_MONTH, -1);
            return String.format(Locale.getDefault(), "%04d-%02d-%02d",
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        }
        if (currentTab == TAB_YEAR) {
            return String.format(Locale.getDefault(), "%04d", previousPeriod ? selectedYear - 1 : selectedYear);
        }
        int y = selectedYear;
        int m = selectedMonth;
        if (previousPeriod) {
            m--;
            if (m < 0) {
                m = 11;
                y--;
            }
        }
        return String.format(Locale.getDefault(), "%04d-%02d", y, m + 1);
    }

    /**
     * Callback khi người dùng chạm vào 1 dòng danh mục trong RecyclerView:
     * đóng gói 7 Intent Extra và mở màn hình chi tiết CategoryTransactionsActivity.
     */
    private void openCategoryTransactions(CategorySummary item) {
        int color = CategoryUiHelper.parseColor(item.colorCode, isExpenseMode ? "#D32F2F" : "#0B8043");
        Intent intent = new Intent(requireActivity(), CategoryTransactionsActivity.class);
        intent.putExtra(CategoryTransactionsActivity.EXTRA_CATEGORY_ID, item.categoryId);
        intent.putExtra(CategoryTransactionsActivity.EXTRA_CATEGORY_NAME, item.name);
        intent.putExtra(CategoryTransactionsActivity.EXTRA_CATEGORY_ICON_EMOJI, CategoryUiHelper.getEmoji(item.iconName));
        intent.putExtra(CategoryTransactionsActivity.EXTRA_CATEGORY_COLOR, color);
        intent.putExtra(CategoryTransactionsActivity.EXTRA_DATE_PREFIX, getDatePrefix(false));
        intent.putExtra(CategoryTransactionsActivity.EXTRA_PERIOD_DISPLAY, tvDateRangeDisplay.getText().toString());
        intent.putExtra(CategoryTransactionsActivity.EXTRA_IS_EXPENSE, isExpenseMode);
        startActivity(intent);
    }
}
