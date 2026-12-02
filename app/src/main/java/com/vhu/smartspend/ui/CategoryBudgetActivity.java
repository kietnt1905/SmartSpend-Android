package com.vhu.smartspend.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.vhu.smartspend.R;
import com.vhu.smartspend.adapter.CategoryBudgetAdapter;
import com.vhu.smartspend.database.BudgetDAO;
import com.vhu.smartspend.database.TransactionDAO;
import com.vhu.smartspend.model.Budget;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Màn hình Quản lý ngân sách theo từng danh mục (bảng `budgets` với category_id != NULL).
 * Cho phép chọn tháng, đặt hạn mức & ngưỡng cảnh báo (%), chạm thẻ để sửa và nhấn giữ để xóa.
 */
public class CategoryBudgetActivity extends AppCompatActivity {

    private TextView tvMonthDisplay, tvEmpty;
    private RecyclerView rvBudgets;
    private BudgetDAO budgetDAO;
    private TransactionDAO transactionDAO;
    private SessionManager sessionManager;
    private CategoryBudgetAdapter adapter;
    private final Calendar currentMonth = Calendar.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category_budget);

        budgetDAO = new BudgetDAO(this);
        transactionDAO = new TransactionDAO(this);
        sessionManager = new SessionManager(this);

        tvMonthDisplay = findViewById(R.id.tvBudgetMonthDisplay);
        tvEmpty = findViewById(R.id.tvEmptyCategoryBudgets);
        rvBudgets = findViewById(R.id.rvCategoryBudgets);
        rvBudgets.setLayoutManager(new LinearLayoutManager(this));

        adapter = new CategoryBudgetAdapter(this, new ArrayList<>(), new CategoryBudgetAdapter.OnBudgetActionListener() {
            @Override
            public void onEdit(Budget budget) {
                showAddOrEditDialog(budget);
            }

            @Override
            public void onDelete(Budget budget) {
                confirmDeleteBudget(budget);
            }
        });
        rvBudgets.setAdapter(adapter);

        findViewById(R.id.btnBackCategoryBudget).setOnClickListener(v -> finish());
        findViewById(R.id.btnPrevBudgetMonth).setOnClickListener(v -> changeMonth(-1));
        findViewById(R.id.btnNextBudgetMonth).setOnClickListener(v -> changeMonth(1));
        findViewById(R.id.btnAddCategoryBudget).setOnClickListener(v -> showAddOrEditDialog(null));

        updateMonthDisplay();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCategoryBudgets();
    }

    private int getCurrentUserId() {
        int id = sessionManager.getUserId();
        return id > 0 ? id : 1;
    }

    private String getMonthYearKey() {
        return String.format(Locale.getDefault(), "%04d-%02d",
                currentMonth.get(Calendar.YEAR), currentMonth.get(Calendar.MONTH) + 1);
    }

    private void changeMonth(int delta) {
        currentMonth.add(Calendar.MONTH, delta);
        updateMonthDisplay();
        loadCategoryBudgets();
    }

    private void updateMonthDisplay() {
        tvMonthDisplay.setText(String.format(Locale.getDefault(), "Tháng %02d/%04d",
                currentMonth.get(Calendar.MONTH) + 1, currentMonth.get(Calendar.YEAR)));
    }

    private void loadCategoryBudgets() {
        List<Budget> list = budgetDAO.getCategoryBudgetsWithSpent(getCurrentUserId(), getMonthYearKey());
        adapter.updateData(list);
        boolean empty = list.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rvBudgets.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showAddOrEditDialog(Budget editingBudget) {
        int userId = getCurrentUserId();
        List<Category> categories = transactionDAO.getCategoriesByType(userId, Category.TYPE_EXPENSE);
        if (categories.isEmpty()) {
            Toast.makeText(this, "Bạn chưa có danh mục Chi tiêu nào!", Toast.LENGTH_SHORT).show();
            return;
        }

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_category_budget, null);
        Spinner spCategory = view.findViewById(R.id.spBudgetCategory);
        EditText edtLimit = view.findViewById(R.id.edtCategoryBudgetLimit);
        EditText edtAlert = view.findViewById(R.id.edtCategoryBudgetAlertPercent);

        List<String> labels = new ArrayList<>();
        int selectedIndex = 0;
        for (int i = 0; i < categories.size(); i++) {
            Category c = categories.get(i);
            labels.add(CategoryUiHelper.getEmoji(c.getIconName()) + "  " + c.getName());
            if (editingBudget != null && editingBudget.getCategoryId() != null
                    && c.getCategoryId() == editingBudget.getCategoryId()) {
                selectedIndex = i;
            }
        }

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategory.setAdapter(spinnerAdapter);
        spCategory.setSelection(selectedIndex);

        if (editingBudget != null) {
            spCategory.setEnabled(false);
            edtLimit.setText(String.valueOf(Math.round(editingBudget.getLimitAmount())));
            edtLimit.setSelection(edtLimit.getText().length());
            edtAlert.setText(String.valueOf(editingBudget.getAlertPercent()));
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(editingBudget == null ? "Đặt ngân sách danh mục" : "Cập nhật ngân sách")
                .setView(view)
                .setPositiveButton("Lưu", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double limitAmount = parseDoubleOrError(edtLimit, "Nhập hạn mức > 0");
            if (limitAmount <= 0) return;

            String rawAlert = edtAlert.getText().toString().trim();
            int alertPercent = 80;
            if (!rawAlert.isEmpty()) {
                alertPercent = (int) parseDoubleOrError(edtAlert, "Nhập từ 10 đến 100%");
                if (alertPercent < 10 || alertPercent > 100) {
                    edtAlert.setError("Nhập từ 10 đến 100%");
                    edtAlert.requestFocus();
                    return;
                }
            }

            Category chosen = categories.get(spCategory.getSelectedItemPosition());
            boolean ok = budgetDAO.saveOrUpdateBudget(userId, chosen.getCategoryId(), getMonthYearKey(), limitAmount, alertPercent);
            Toast.makeText(this, ok ? "Đã lưu ngân sách!" : "Lưu thất bại!", Toast.LENGTH_SHORT).show();
            if (ok) {
                loadCategoryBudgets();
                dialog.dismiss();
            }
        }));
        dialog.show();
    }

    private double parseDoubleOrError(EditText edt, String errorMsg) {
        try {
            double value = Double.parseDouble(edt.getText().toString().trim());
            if (value > 0) return value;
        } catch (NumberFormatException ignored) {
        }
        edt.setError(errorMsg);
        edt.requestFocus();
        return -1;
    }

    private void confirmDeleteBudget(Budget budget) {
        String name = budget.getCategoryName() != null ? budget.getCategoryName() : "danh mục này";
        new AlertDialog.Builder(this)
                .setTitle("Xóa ngân sách")
                .setMessage("Xóa hạn mức tháng " + budget.getMonthYear() + " của '" + name + "'?")
                .setPositiveButton("Xóa", (d, w) -> {
                    if (budgetDAO.deleteBudget(budget.getBudgetId(), getCurrentUserId()) > 0) {
                        Toast.makeText(this, "Đã xóa ngân sách!", Toast.LENGTH_SHORT).show();
                        loadCategoryBudgets();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
