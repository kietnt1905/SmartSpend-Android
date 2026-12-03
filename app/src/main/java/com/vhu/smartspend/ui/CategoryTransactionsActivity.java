package com.vhu.smartspend.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.vhu.smartspend.R;
import com.vhu.smartspend.adapter.CategoryTransactionAdapter;
import com.vhu.smartspend.adapter.CategoryTransactionAdapter.RowItem;
import com.vhu.smartspend.database.BudgetDAO;
import com.vhu.smartspend.model.Transaction;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;
import com.vhu.smartspend.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn hình khoan sâu (drill-down) từ StatisticFragment: hiển thị toàn bộ giao dịch của 1 danh mục
 * trong 1 khoảng thời gian cụ thể, được gom nhóm theo từng ngày trong ListView (dùng CategoryTransactionAdapter).
 * Bấm vào 1 dòng giao dịch sẽ mở TransactionDetailActivity để xem chi tiết (Sửa / Xóa) giống ở Trang chủ.
 */
public class CategoryTransactionsActivity extends AppCompatActivity {

    // 7 khóa Intent Extra nhận từ StatisticFragment.openCategoryTransactions()
    public static final String EXTRA_CATEGORY_ID = "category_id";
    public static final String EXTRA_CATEGORY_NAME = "category_name";
    public static final String EXTRA_CATEGORY_ICON_EMOJI = "category_icon_emoji";
    public static final String EXTRA_CATEGORY_COLOR = "category_color";
    public static final String EXTRA_DATE_PREFIX = "date_prefix";
    public static final String EXTRA_PERIOD_DISPLAY = "period_display";
    public static final String EXTRA_IS_EXPENSE = "is_expense";

    private BudgetDAO budgetDAO;
    private SessionManager sessionManager;

    // Dữ liệu ngữ cảnh của danh mục & kỳ thời gian đang xem
    private int categoryId = -1;
    private String datePrefix = "";
    private String periodDisplay = "";
    private boolean isExpenseMode = true;

    private TextView tvCatSub, tvCatTotal, tvEmpty;
    private ListView lvTransactions;
    // Danh sách phẳng gồm xen kẽ dòng Header ngày và các dòng Transaction của ngày đó
    private final List<RowItem> rowList = new ArrayList<>();
    private CategoryTransactionAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category_transactions);

        budgetDAO = new BudgetDAO(this);
        sessionManager = new SessionManager(this);

        // Nhận đầy đủ 7 dữ liệu từ StatisticFragment truyền sang bằng Intent (kèm giá trị mặc định an toàn)
        Intent intent = getIntent();
        categoryId = intent.getIntExtra(EXTRA_CATEGORY_ID, -1);
        String categoryName = intent.getStringExtra(EXTRA_CATEGORY_NAME);
        if (categoryName == null || categoryName.isEmpty()) categoryName = "Danh mục";
        String emoji = intent.getStringExtra(EXTRA_CATEGORY_ICON_EMOJI);
        if (emoji == null || emoji.isEmpty()) emoji = "⭐";
        isExpenseMode = intent.getBooleanExtra(EXTRA_IS_EXPENSE, true);
        int categoryColor = intent.getIntExtra(EXTRA_CATEGORY_COLOR,
                Color.parseColor(isExpenseMode ? "#D32F2F" : "#0B8043"));
        datePrefix = intent.getStringExtra(EXTRA_DATE_PREFIX);
        if (datePrefix == null) datePrefix = "";
        periodDisplay = intent.getStringExtra(EXTRA_PERIOD_DISPLAY);
        if (periodDisplay == null) periodDisplay = "";

        TextView tvCatIcon = findViewById(R.id.tvCatTxIcon);
        TextView tvCatName = findViewById(R.id.tvCatTxName);
        tvCatSub = findViewById(R.id.tvCatTxSub);
        tvCatTotal = findViewById(R.id.tvCatTxTotal);
        tvEmpty = findViewById(R.id.tvCategoryTxEmpty);
        lvTransactions = findViewById(R.id.lvCategoryTransactions);

        findViewById(R.id.btnBackCategoryTx).setOnClickListener(v -> finish());

        // Hiển thị thông tin danh mục trên thẻ tóm tắt đầu màn hình
        tvCatIcon.setBackground(CategoryUiHelper.createCircleBg(this, categoryColor, 2));
        tvCatIcon.setText(emoji);
        tvCatName.setText(categoryName);

        // Khởi tạo và gắn CategoryTransactionAdapter (đa kiểu dòng: Header ngày & Item giao dịch)
        adapter = new CategoryTransactionAdapter(this, rowList, categoryName, isExpenseMode);
        lvTransactions.setAdapter(adapter);

        // Chạm vào dòng giao dịch (bỏ qua dòng Header) -> mở TransactionDetailActivity để xem chi tiết (giống Trang chủ)
        lvTransactions.setOnItemClickListener((parent, view, position, id) -> {
            RowItem clicked = rowList.get(position);
            if (!clicked.isHeader && clicked.transaction != null) {
                Intent detailIntent = new Intent(this, TransactionDetailActivity.class);
                detailIntent.putExtra(TransactionDetailActivity.EXTRA_TRANSACTION_ID, clicked.transaction.getTransactionId());
                startActivity(detailIntent);
            }
        });
    }

    /**
     * Tự động tải lại danh sách mỗi khi quay về màn hình (sau khi sửa hoặc xóa giao dịch ở TransactionDetailActivity).
     */
    @Override
    protected void onResume() {
        super.onResume();
        loadTransactions();
    }

    /**
     * Truy vấn các giao dịch của danh mục theo `datePrefix`, tính tổng tiền cả kỳ
     * và gom nhóm giao dịch cùng ngày bằng thuật toán 2 con trỏ (Two-Pointer) độ phức tạp O(n).
     */
    private void loadTransactions() {
        if (categoryId <= 0) {
            finish();
            return;
        }

        int userId = sessionManager.getUserId() > 0 ? sessionManager.getUserId() : 1;
        List<Transaction> transactions = budgetDAO.getTransactionsByCategoryAndDatePrefix(userId, categoryId, datePrefix);

        // Tính tổng tiền toàn bộ giao dịch trong danh mục ở kỳ đang xem
        double total = 0;
        for (Transaction tx : transactions) {
            total += tx.getAmount();
        }

        String subPrefix = periodDisplay.isEmpty() ? "" : periodDisplay + " • ";
        tvCatSub.setText(subPrefix + transactions.size() + " giao dịch");

        String signPrefix = isExpenseMode ? "-" : "+";
        tvCatTotal.setText(transactions.isEmpty() ? "0 đ" : signPrefix + CurrencyUtils.formatVND(total));
        tvCatTotal.setTextColor(Color.parseColor(isExpenseMode ? "#B91C1C" : "#047857"));
        tvCatTotal.setBackgroundResource(isExpenseMode ? R.drawable.bg_tx_amount_expense : R.drawable.bg_tx_amount_income);

        rowList.clear();
        if (transactions.isEmpty()) {
            lvTransactions.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
            adapter.notifyDataSetChanged();
            return;
        }

        lvTransactions.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        // Gom các giao dịch cùng ngày lại (SQL đã ORDER BY transaction_date DESC nên các ngày giống nhau đứng liền kề)
        int i = 0;
        while (i < transactions.size()) {
            String dateKey = transactions.get(i).getTransactionDate();
            if (dateKey == null) dateKey = "";

            // Quét con trỏ j qua toàn bộ giao dịch có cùng ngày dateKey và cộng tổng tiền trong ngày
            double dayTotal = 0;
            int j = i;
            while (j < transactions.size()) {
                String nextDate = transactions.get(j).getTransactionDate();
                if (nextDate == null) nextDate = "";
                if (!nextDate.equals(dateKey)) break;
                dayTotal += transactions.get(j).getAmount();
                j++;
            }

            // 1. Chèn dòng Header cho ngày dateKey kèm tổng tiền ngày đó
            rowList.add(new RowItem(dateKey, dayTotal));
            // 2. Chèn toàn bộ các giao dịch thuộc ngày dateKey
            for (int k = i; k < j; k++) {
                rowList.add(new RowItem(transactions.get(k)));
            }
            // 3. Nhảy sang nhóm ngày tiếp theo
            i = j;
        }

        adapter.notifyDataSetChanged();
    }
}
