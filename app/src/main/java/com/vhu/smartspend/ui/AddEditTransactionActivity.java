package com.vhu.smartspend.ui;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.vhu.smartspend.R;
import com.vhu.smartspend.database.TransactionDAO;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.model.Transaction;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.DateUtils;
import com.vhu.smartspend.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * Màn hình đảm nhiệm CẢ 2 chức năng Thêm giao dịch mới và Sửa giao dịch cũ.
 * Phân biệt chế độ qua Intent Extra `EXTRA_TRANSACTION_ID`:
 * - editingId == -1: Chế độ Thêm mới (gọi TransactionDAO.insertTransaction).
 * - editingId != -1: Chế độ Sửa (nạp sẵn dữ liệu cũ và gọi TransactionDAO.updateTransaction).
 */
public class AddEditTransactionActivity extends AppCompatActivity {

    // Tên key Intent Extra dùng chung để truyền mã giao dịch khi mở màn hình Sửa hoặc Chi tiết
    public static final String EXTRA_TRANSACTION_ID = "transaction_id";

    // Các thành phần giao diện trên activity_add_edit_transaction.xml
    private TextView tvScreenTitle, tabExpense, tabIncome, tvAmountLabel, tvAmountSign, tvTransactionDate, tvSaveButtonText;
    private EditText edtAmount, edtNote;
    private LinearLayout layoutCategoryGrid;
    private View layoutReceiptPlaceholder, layoutReceiptPreview;
    private ImageView imgReceiptPreview;

    private TransactionDAO dao;
    private SessionManager sessionManager;

    // Các biến trạng thái của biểu mẫu
    private List<Category> categories = new ArrayList<>();
    private String currentType = Category.TYPE_EXPENSE; // Mặc định tab Chi tiêu
    private int selectedCategoryId = -1;                // ID danh mục đang chọn trên lưới
    private int editingId = -1;                         // -1 = Thêm mới; > 0 = ID giao dịch đang sửa
    private String receiptUri;                          // URI ảnh hóa đơn đính kèm (có thể null)
    private final Calendar calendar = Calendar.getInstance(); // Ngày giao dịch (mặc định hôm nay)

    /**
     * Launcher mở bộ chọn tệp ảnh hệ thống (OpenDocument) để đính kèm ảnh hóa đơn
     * và xin quyền đọc URI bền vững giúp ảnh luôn hiển thị lại được sau khi tắt app.
     */
    private final ActivityResultLauncher<String[]> pickReceipt =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try {
                    getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException ignored) {
                }
                receiptUri = uri.toString();
                showReceipt(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_transaction);

        dao = new TransactionDAO(this);
        sessionManager = new SessionManager(this);

        // Ánh xạ toàn bộ view
        tvScreenTitle = findViewById(R.id.tvScreenTitle);
        tabExpense = findViewById(R.id.tabExpense);
        tabIncome = findViewById(R.id.tabIncome);
        tvAmountLabel = findViewById(R.id.tvAmountLabel);
        tvAmountSign = findViewById(R.id.tvAmountSign);
        edtAmount = findViewById(R.id.edtAmount);
        layoutCategoryGrid = findViewById(R.id.layoutCategoryGrid);
        tvTransactionDate = findViewById(R.id.tvTransactionDate);
        edtNote = findViewById(R.id.edtNote);
        layoutReceiptPlaceholder = findViewById(R.id.layoutReceiptPlaceholder);
        layoutReceiptPreview = findViewById(R.id.layoutReceiptPreview);
        imgReceiptPreview = findViewById(R.id.imgReceiptPreview);
        tvSaveButtonText = findViewById(R.id.tvSaveButtonText);

        // Gắn sự kiện click cho các nút và tab
        findViewById(R.id.btnCloseTransaction).setOnClickListener(v -> finish());
        tabExpense.setOnClickListener(v -> switchType(Category.TYPE_EXPENSE));
        tabIncome.setOnClickListener(v -> switchType(Category.TYPE_INCOME));
        findViewById(R.id.btnCustomizeCategory).setOnClickListener(v ->
                startActivity(new Intent(this, CategoryManageActivity.class)));
        findViewById(R.id.cardDatePicker).setOnClickListener(v -> showDatePicker());
        findViewById(R.id.boxPickReceipt).setOnClickListener(v -> pickReceipt.launch(new String[]{"image/*"}));
        // Nút Xóa ảnh hóa đơn đã chọn
        findViewById(R.id.btnRemoveReceipt).setOnClickListener(v -> {
            receiptUri = null;
            imgReceiptPreview.setImageDrawable(null);
            layoutReceiptPreview.setVisibility(View.GONE);
            layoutReceiptPlaceholder.setVisibility(View.VISIBLE);
        });
        findViewById(R.id.btnSaveTransaction).setOnClickListener(v -> saveTransaction());

        // Kiểm tra Intent xem đang mở ở chế độ Sửa hay Thêm mới
        editingId = getIntent().getIntExtra(EXTRA_TRANSACTION_ID, -1);
        if (editingId != -1) {
            loadExisting(editingId);
        } else {
            updateTypeUi();
            tvTransactionDate.setText(DateUtils.toDisplayString(calendar.getTime()));
            loadCategories();
        }
    }

    /**
     * Tải lại danh sách danh mục mỗi khi quay lại màn hình
     * (ví dụ sau khi người dùng bấm "Tùy chỉnh" sang CategoryManageActivity thêm danh mục mới).
     */
    @Override
    protected void onResume() {
        super.onResume();
        if (dao != null) loadCategories();
    }

    /**
     * Lấy userId đang đăng nhập (mặc định fallback 1 nếu chưa có).
     */
    private int getCurrentUserId() {
        int id = sessionManager.getUserId();
        return id > 0 ? id : 1;
    }

    /**
     * Chuyển đổi giữa 2 tab Chi tiêu (EXPENSE) và Thu nhập (INCOME), reset lựa chọn danh mục và nạp lại lưới.
     */
    private void switchType(String type) {
        if (currentType.equals(type)) return;
        currentType = type;
        selectedCategoryId = -1;
        updateTypeUi();
        loadCategories();
    }

    /**
     * Cập nhật màu tab đang chọn, nhãn "Số tiền chi tiêu/thu nhập" và dấu -/+ theo loại hiện tại.
     */
    private void updateTypeUi() {
        boolean isExpense = Category.TYPE_EXPENSE.equals(currentType);
        tabExpense.setTextColor(Color.parseColor(isExpense ? "#B91C1C" : "#475569"));
        tabExpense.setBackground(isExpense ? CategoryUiHelper.createRoundedBg(this, Color.parseColor("#FFE4DE"), 22) : null);
        tabIncome.setTextColor(Color.parseColor(isExpense ? "#475569" : "#0A5C36"));
        tabIncome.setBackground(isExpense ? null : CategoryUiHelper.createRoundedBg(this, Color.parseColor("#D1FAE5"), 22));
        tvAmountLabel.setText(isExpense ? "Số tiền chi tiêu" : "Số tiền thu nhập");
        tvAmountSign.setText(isExpense ? "-" : "+");
        tvAmountSign.setTextColor(Color.parseColor(isExpense ? "#B91C1C" : "#0A5C36"));
    }

    /**
     * Truy vấn các danh mục theo loại hiện tại từ SQLite; đảm bảo luôn có 1 danh mục hợp lệ được chọn sẵn.
     */
    private void loadCategories() {
        int userId = getCurrentUserId();
        categories = dao.getCategoriesByType(userId, currentType);
        if (categories.isEmpty()) categories = dao.getAllCategories(userId);

        // Kiểm tra danh mục đã chọn trước đó có còn trong danh sách mới không
        boolean exists = false;
        for (Category c : categories) {
            if (c.getCategoryId() == selectedCategoryId) {
                exists = true;
                break;
            }
        }
        // Nếu không tồn tại thì tự động chọn danh mục đầu tiên
        if (!exists) {
            selectedCategoryId = !categories.isEmpty() ? categories.get(0).getCategoryId() : -1;
        }
        renderCategories();
    }

    /**
     * Dựng lưới chọn danh mục gồm 4 cột (`cols = 4`) bằng cách đúc mẫu `item_category_pick.xml`.
     * Với hàng cuối thiếu ô, chèn thêm `spacer` (weight = 1) để các ô luôn căn đều nhau 1/4 chiều rộng.
     */
    private void renderCategories() {
        layoutCategoryGrid.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        int cols = 4;

        for (int i = 0; i < categories.size(); i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < categories.size()) {
                    row.addView(createCategoryView(inflater, row, categories.get(idx)));
                } else {
                    // Ô rỗng giữ chỗ để hàng cuối có dưới 4 danh mục không bị kéo giãn méo
                    View spacer = new View(this);
                    spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                    row.addView(spacer);
                }
            }
            layoutCategoryGrid.addView(row);
        }
    }

    /**
     * Đúc 1 ô danh mục từ `item_category_pick.xml`, tô viền/nền nổi bật nếu ô đó đang được chọn.
     */
    private View createCategoryView(LayoutInflater inflater, LinearLayout parent, Category cat) {
        View item = inflater.inflate(R.layout.item_category_pick, parent, false);
        TextView tvIcon = item.findViewById(R.id.tvPickCatIcon);
        TextView tvName = item.findViewById(R.id.tvPickCatName);

        boolean selected = cat.getCategoryId() == selectedCategoryId;
        int borderColor = CategoryUiHelper.parseColor(cat.getColorCode(), "#0A5C36");

        tvIcon.setText(CategoryUiHelper.getEmoji(cat.getIconName()));
        tvIcon.setBackground(CategoryUiHelper.createCircleBg(this, borderColor, selected ? 3 : 2));
        tvName.setText(cat.getName());
        tvName.setTextColor(Color.parseColor(selected ? "#0F172A" : "#334155"));
        tvName.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);

        // Nếu đang chọn -> bọc khung bo góc nền pastel + viền dày 2dp
        if (selected) {
            GradientDrawable box = CategoryUiHelper.createRoundedBg(this, CategoryUiHelper.withAlpha(borderColor, 26), 14);
            box.setStroke(CategoryUiHelper.dp(this, 2), borderColor);
            item.setBackground(box);
        }

        // Bấm vào ô -> cập nhật selectedCategoryId và vẽ lại lưới để chuyển khung chọn
        item.setOnClickListener(v -> {
            selectedCategoryId = cat.getCategoryId();
            renderCategories();
        });
        return item;
    }

    /**
     * Mở hộp thoại chọn ngày (DatePickerDialog) của Android và cập nhật lại biến `calendar` + nhãn ngày.
     */
    private void showDatePicker() {
        new DatePickerDialog(this, (view, y, m, d) -> {
            calendar.set(y, m, d);
            tvTransactionDate.setText(DateUtils.toDisplayString(calendar.getTime()));
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    /**
     * Chế độ Sửa: đọc dữ liệu giao dịch cũ từ SQLite và điền sẵn toàn bộ vào biểu mẫu.
     */
    private void loadExisting(int id) {
        Transaction tx = dao.getTransactionById(id);
        if (tx == null) {
            Toast.makeText(this, "Không tìm thấy giao dịch", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        tvScreenTitle.setText("Sửa Giao Dịch");
        tvSaveButtonText.setText("Cập nhật giao dịch");
        currentType = Category.TYPE_INCOME.equalsIgnoreCase(tx.getCategoryType())
                ? Category.TYPE_INCOME : Category.TYPE_EXPENSE;
        selectedCategoryId = tx.getCategoryId();
        updateTypeUi();
        loadCategories();

        edtAmount.setText(String.valueOf(Math.round(tx.getAmount())));
        edtNote.setText(!TextUtils.isEmpty(tx.getNote()) ? tx.getNote() : tx.getTitle());

        // Đưa ngày lưu trong DB ("yyyy-MM-dd") ngược lại vào đối tượng Calendar
        Date parsed = DateUtils.parseDbDate(tx.getTransactionDate());
        if (parsed != null) calendar.setTime(parsed);
        tvTransactionDate.setText(DateUtils.toDisplayString(calendar.getTime()));

        // Nếu giao dịch cũ có đính kèm ảnh hóa đơn thì hiển thị ảnh xem trước
        if (!TextUtils.isEmpty(tx.getReceiptUri())) {
            receiptUri = tx.getReceiptUri();
            showReceipt(Uri.parse(receiptUri));
        }
    }

    /**
     * Hiển thị ảnh hóa đơn đã chọn và ẩn khung hướng dẫn thêm ảnh.
     */
    private void showReceipt(Uri uri) {
        imgReceiptPreview.setImageURI(uri);
        layoutReceiptPlaceholder.setVisibility(View.GONE);
        layoutReceiptPreview.setVisibility(View.VISIBLE);
    }

    /**
     * Kiểm tra dữ liệu hợp lệ rồi thực hiện INSERT (thêm mới) hoặc UPDATE (sửa) xuống SQLite.
     */
    private void saveTransaction() {
        // 1. Parse và kiểm tra số tiền hợp lệ (> 0) cùng danh mục đã chọn
        double amount;
        try {
            amount = Double.parseDouble(edtAmount.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Vui lòng nhập số tiền hợp lệ!", Toast.LENGTH_SHORT).show();
            edtAmount.requestFocus();
            return;
        }
        if (amount <= 0 || selectedCategoryId == -1) {
            Toast.makeText(this, "Số tiền phải > 0 và cần chọn danh mục!", Toast.LENGTH_SHORT).show();
            return;
        }

        // 2. Xác định tiêu đề: dùng ghi chú nếu có, ngược lại tự lấy tên danh mục đang chọn
        String note = edtNote.getText().toString().trim();
        String title = note;
        if (title.isEmpty()) {
            title = "Giao dịch";
            for (Category c : categories) {
                if (c.getCategoryId() == selectedCategoryId) {
                    title = c.getName();
                    break;
                }
            }
        }

        // 3. Chuyển ngày sang định dạng chuẩn DB ("yyyy-MM-dd") và lưu vào SQLite
        int userId = getCurrentUserId();
        String dbDate = DateUtils.toDbString(calendar.getTime());

        boolean ok = editingId != -1
                ? dao.updateTransaction(new Transaction(editingId, userId, selectedCategoryId, title, amount, dbDate, note, receiptUri)) > 0
                : dao.insertTransaction(new Transaction(userId, selectedCategoryId, title, amount, dbDate, note, receiptUri)) > 0;

        Toast.makeText(this, ok ? "Lưu giao dịch thành công!" : "Lưu giao dịch thất bại!", Toast.LENGTH_SHORT).show();
        if (ok) {
            setResult(RESULT_OK);
            finish(); // Đóng màn hình để quay về màn trước (onResume sẽ tự tải lại số liệu mới)
        }
    }
}
