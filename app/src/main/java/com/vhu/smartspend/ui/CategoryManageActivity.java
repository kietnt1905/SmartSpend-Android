package com.vhu.smartspend.ui;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.vhu.smartspend.R;
import com.vhu.smartspend.adapter.CategoryGridAdapter;
import com.vhu.smartspend.database.CategoryDAO;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn hình Quản lý danh mục Thu/Chi (có thể mở từ SettingFragment hoặc nút "Tùy chỉnh" ở AddEditTransactionActivity).
 * Hỗ trợ:
 * - Tạo mới / Cập nhật danh mục với tên, loại (Chi/Thu), chọn trong 20 emoji & 12 màu sắc kèm vòng tròn xem trước.
 * - Hiển thị toàn bộ danh mục dạng lưới (GridView + CategoryGridAdapter).
 * - Chạm 1 ô để sửa (chạm lại lần nữa để bỏ chọn), nhấn giữ hoặc bấm nút Xóa để xóa (chặn xóa nếu đang có giao dịch).
 */
public class CategoryManageActivity extends AppCompatActivity {

    // Các thành phần giao diện form nhập và lưới danh mục
    private EditText edtCategoryName;
    private TextView tvCategoryPreview;
    private LinearLayout layoutIconPicker, layoutColorPicker;
    private RadioButton rbExpense, rbIncome;
    private Button btnSaveCategory, btnDeleteCategory;
    private GridView gvCategories;

    // Lưu tham chiếu 20 ô icon và 12 ô màu để cập nhật nhanh viền/dấu tick mà không phải tạo lại view
    private final List<TextView> iconViews = new ArrayList<>();
    private final List<TextView> colorViews = new ArrayList<>();

    // Giá trị icon và màu đang được chọn trên bảng chọn
    private String selectedIconName = CategoryUiHelper.ICON_NAMES[0];
    private String selectedColorHex = CategoryUiHelper.COLORS[0];

    private CategoryDAO categoryDAO;
    private SessionManager sessionManager;
    private CategoryGridAdapter gridAdapter;
    private List<Category> categoryList = new ArrayList<>();
    // null = đang ở chế độ Tạo mới; != null = đang ở chế độ Sửa/Xóa danh mục này
    private Category selectedCategory = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category_manage);

        sessionManager = new SessionManager(this);
        categoryDAO = new CategoryDAO(this);

        // Ánh xạ các view từ activity_category_manage.xml
        tvCategoryPreview = findViewById(R.id.tvCategoryPreview);
        edtCategoryName = findViewById(R.id.edtCategoryName);
        layoutIconPicker = findViewById(R.id.layoutIconPicker);
        layoutColorPicker = findViewById(R.id.layoutColorPicker);
        rbExpense = findViewById(R.id.rbExpense);
        rbIncome = findViewById(R.id.rbIncome);
        btnSaveCategory = findViewById(R.id.btnSaveCategory);
        btnDeleteCategory = findViewById(R.id.btnDeleteCategory);
        gvCategories = findViewById(R.id.gvCategories);

        // Gắn Adapter cho GridView
        gridAdapter = new CategoryGridAdapter(this, categoryList);
        gvCategories.setAdapter(gridAdapter);

        // Dựng bảng chọn 20 emoji, 12 màu và tải danh sách danh mục từ SQLite
        setupIconPicker();
        setupColorPicker();
        refreshPickerSelection();
        updateActionButtons();
        loadCategories();

        // Gắn sự kiện nút Quay lại, Tạo/Lưu và Xóa
        findViewById(R.id.btnBackCategory).setOnClickListener(v -> finish());
        btnSaveCategory.setOnClickListener(v -> saveCategory());
        btnDeleteCategory.setOnClickListener(v -> {
            if (selectedCategory != null) showDeleteConfirmDialog(selectedCategory);
        });

        // Chạm 1 ô trên lưới: nếu bấm đúng ô đang chọn thì bỏ chọn (reset form), ngược lại đổ dữ liệu lên form để sửa
        gvCategories.setOnItemClickListener((parent, view, position, id) -> {
            Category clicked = categoryList.get(position);
            if (selectedCategory != null && selectedCategory.getCategoryId() == clicked.getCategoryId()) {
                resetInputs();
            } else {
                selectedCategory = clicked;
                populateInputs(clicked);
            }
        });

        // Nhấn giữ 1 ô trên lưới: chọn danh mục đó và mở thẳng hộp thoại xác nhận xóa
        gvCategories.setOnItemLongClickListener((parent, view, position, id) -> {
            selectedCategory = categoryList.get(position);
            populateInputs(selectedCategory);
            showDeleteConfirmDialog(selectedCategory);
            return true;
        });
    }

    /**
     * Dựng bảng chọn 20 biểu tượng emoji chia thành 2 hàng (mỗi hàng 10 ô 42dp x 42dp).
     */
    private void setupIconPicker() {
        layoutIconPicker.removeAllViews();
        iconViews.clear();
        int size = CategoryUiHelper.dp(this, 42);
        int gap = CategoryUiHelper.dp(this, 6);

        for (int rowStart = 0; rowStart < CategoryUiHelper.ICON_NAMES.length; rowStart += 10) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (rowStart > 0) rowParams.topMargin = gap;
            row.setLayoutParams(rowParams);

            int rowEnd = Math.min(rowStart + 10, CategoryUiHelper.ICON_NAMES.length);
            for (int i = rowStart; i < rowEnd; i++) {
                String iconName = CategoryUiHelper.ICON_NAMES[i];
                TextView tv = new TextView(this);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
                if (i < rowEnd - 1) p.setMarginEnd(gap);
                tv.setLayoutParams(p);
                tv.setGravity(Gravity.CENTER);
                tv.setText(CategoryUiHelper.ICON_EMOJIS[i]);
                tv.setTextSize(19f);
                tv.setOnClickListener(v -> {
                    selectedIconName = iconName;
                    refreshPickerSelection();
                });
                iconViews.add(tv);
                row.addView(tv);
            }
            layoutIconPicker.addView(row);
        }
    }

    /**
     * Dựng hàng chọn 12 màu sắc dạng hình tròn (34dp x 34dp).
     */
    private void setupColorPicker() {
        layoutColorPicker.removeAllViews();
        colorViews.clear();
        int size = CategoryUiHelper.dp(this, 34);
        int gap = CategoryUiHelper.dp(this, 8);

        for (int i = 0; i < CategoryUiHelper.COLORS.length; i++) {
            String colorHex = CategoryUiHelper.COLORS[i];
            TextView tv = new TextView(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
            if (i < CategoryUiHelper.COLORS.length - 1) p.setMarginEnd(gap);
            tv.setLayoutParams(p);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(14f);
            tv.setOnClickListener(v -> {
                selectedColorHex = colorHex;
                refreshPickerSelection();
            });
            colorViews.add(tv);
            layoutColorPicker.addView(tv);
        }
    }

    /**
     * Cập nhật trạng thái nổi bật cho ô icon đang chọn, dấu "✓" trên màu đang chọn
     * và vòng tròn xem trước lớn (`tvCategoryPreview`) ở đầu biểu mẫu.
     */
    private void refreshPickerSelection() {
        int selectedBg = ContextCompat.getColor(this, R.color.nav_indicator);
        int unselectedBg = ContextCompat.getColor(this, R.color.setting_pill_bg);
        int dividerColor = ContextCompat.getColor(this, R.color.setting_divider);
        int checkStroke = ContextCompat.getColor(this, R.color.setting_text_primary);
        int borderColor = CategoryUiHelper.parseColor(selectedColorHex, "#0A5C36");

        // Làm nổi bật ô icon đang chọn
        for (int i = 0; i < CategoryUiHelper.ICON_NAMES.length; i++) {
            boolean isSelected = CategoryUiHelper.ICON_NAMES[i].equalsIgnoreCase(selectedIconName);
            GradientDrawable bg = CategoryUiHelper.createRoundedBg(this, isSelected ? selectedBg : unselectedBg, 10);
            bg.setStroke(CategoryUiHelper.dp(this, isSelected ? 2 : 1), isSelected ? borderColor : dividerColor);
            iconViews.get(i).setBackground(bg);
        }

        // Đặt dấu "✓" và viền đậm cho màu đang chọn
        for (int i = 0; i < CategoryUiHelper.COLORS.length; i++) {
            boolean isSelected = CategoryUiHelper.COLORS[i].equalsIgnoreCase(selectedColorHex);
            TextView tv = colorViews.get(i);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(Color.parseColor(CategoryUiHelper.COLORS[i]));
            circle.setStroke(CategoryUiHelper.dp(this, isSelected ? 3 : 1), isSelected ? checkStroke : dividerColor);
            tv.setText(isSelected ? "✓" : "");
            tv.setBackground(circle);
        }

        // Cập nhật vòng tròn xem trước kết quả danh mục
        tvCategoryPreview.setText(CategoryUiHelper.getEmoji(selectedIconName));
        GradientDrawable previewBg = new GradientDrawable();
        previewBg.setShape(GradientDrawable.OVAL);
        previewBg.setColor(unselectedBg);
        previewBg.setStroke(CategoryUiHelper.dp(this, 3), borderColor);
        tvCategoryPreview.setBackground(previewBg);
    }

    private int getCurrentUserId() {
        int id = sessionManager.getUserId();
        return id > 0 ? id : 1;
    }

    /**
     * Tải lại toàn bộ danh mục của user từ SQLite và cập nhật GridView.
     */
    private void loadCategories() {
        categoryList = categoryDAO.getAllCategories(getCurrentUserId());
        gridAdapter.updateData(categoryList);
    }

    /**
     * Kiểm tra hợp lệ (không rỗng, không trùng tên trong cùng loại Thu/Chi) rồi Tạo mới hoặc Cập nhật danh mục.
     */
    private void saveCategory() {
        String name = edtCategoryName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            edtCategoryName.setError("Vui lòng nhập tên danh mục");
            return;
        }

        int userId = getCurrentUserId();
        String type = rbIncome.isChecked() ? Category.TYPE_INCOME : Category.TYPE_EXPENSE;
        // Khi sửa cần loại trừ chính categoryId hiện tại khỏi truy vấn kiểm tra trùng tên
        int excludeId = selectedCategory != null ? selectedCategory.getCategoryId() : -1;
        if (categoryDAO.existsCategoryName(userId, name, type, excludeId)) {
            edtCategoryName.setError("Danh mục này đã tồn tại");
            return;
        }

        boolean ok;
        if (selectedCategory == null) {
            // Chế độ Tạo mới
            Category cat = new Category(name, type, selectedIconName, selectedColorHex);
            cat.setUserId(userId);
            ok = categoryDAO.insertCategory(cat) > 0;
            Toast.makeText(this, ok ? "Thêm danh mục thành công!" : "Thêm thất bại!", Toast.LENGTH_SHORT).show();
        } else {
            // Chế độ Cập nhật danh mục đang chọn
            selectedCategory.setUserId(userId);
            selectedCategory.setName(name);
            selectedCategory.setType(type);
            selectedCategory.setIconName(selectedIconName);
            selectedCategory.setColorCode(selectedColorHex);
            ok = categoryDAO.updateCategory(selectedCategory) > 0;
            Toast.makeText(this, ok ? "Cập nhật danh mục thành công!" : "Cập nhật thất bại!", Toast.LENGTH_SHORT).show();
        }

        if (ok) {
            loadCategories();
            resetInputs();
        }
    }

    /**
     * Kiểm tra ràng buộc toàn vẹn trước khi xóa: chặn ngay nếu danh mục đang có giao dịch sử dụng,
     * đồng thời xử lý thêm mã lỗi -1 nếu bị ràng buộc khóa ngoại SQLite chặn.
     */
    private void showDeleteConfirmDialog(Category cat) {
        if (categoryDAO.isCategoryInUse(cat.getCategoryId())) {
            Toast.makeText(this, "Không thể xóa danh mục đang có giao dịch!", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa")
                .setMessage("Bạn có chắc chắn muốn xóa danh mục '" + cat.getName() + "'?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    int rows = categoryDAO.deleteCategory(cat.getCategoryId(), getCurrentUserId());
                    if (rows > 0) {
                        Toast.makeText(this, "Đã xóa danh mục thành công!", Toast.LENGTH_SHORT).show();
                        loadCategories();
                        resetInputs();
                    } else if (rows == -1) {
                        Toast.makeText(this, "Không thể xóa danh mục đang có giao dịch!", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Xóa thất bại!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /**
     * Đổ thông tin của danh mục vừa chọn lên form phía trên để chỉnh sửa.
     */
    private void populateInputs(Category cat) {
        edtCategoryName.setError(null);
        edtCategoryName.setText(cat.getName());
        if (Category.TYPE_INCOME.equalsIgnoreCase(cat.getType())) {
            rbIncome.setChecked(true);
        } else {
            rbExpense.setChecked(true);
        }
        selectedIconName = !TextUtils.isEmpty(cat.getIconName()) ? cat.getIconName() : CategoryUiHelper.ICON_NAMES[0];
        selectedColorHex = !TextUtils.isEmpty(cat.getColorCode()) ? cat.getColorCode() : CategoryUiHelper.COLORS[0];
        gridAdapter.setSelectedCategoryId(cat.getCategoryId());
        refreshPickerSelection();
        updateActionButtons();
    }

    /**
     * Xóa sạch form và quay về chế độ Tạo mới danh mục.
     */
    private void resetInputs() {
        selectedCategory = null;
        edtCategoryName.setError(null);
        edtCategoryName.setText("");
        rbExpense.setChecked(true);
        selectedIconName = CategoryUiHelper.ICON_NAMES[0];
        selectedColorHex = CategoryUiHelper.COLORS[0];
        gridAdapter.setSelectedCategoryId(-1);
        refreshPickerSelection();
        updateActionButtons();
    }

    /**
     * Cập nhật nhãn nút ("Tạo" / "Lưu") và ẩn/hiện nút "Xóa" tùy theo có đang chọn danh mục hay không.
     */
    private void updateActionButtons() {
        btnSaveCategory.setText(selectedCategory == null ? "Tạo" : "Lưu");
        btnDeleteCategory.setVisibility(selectedCategory == null ? View.GONE : View.VISIBLE);
    }
}
