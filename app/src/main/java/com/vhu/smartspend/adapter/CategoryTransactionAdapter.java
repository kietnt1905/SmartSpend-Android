package com.vhu.smartspend.adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;
import com.vhu.smartspend.R;
import com.vhu.smartspend.model.Category;
import com.vhu.smartspend.model.Transaction;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;
import com.vhu.smartspend.utils.DateUtils;

import java.util.List;

/**
 * Adapter hiển thị danh sách giao dịch gom nhóm theo từng ngày trong ListView (CategoryTransactionsActivity).
 * Hỗ trợ 2 kiểu dòng khác nhau (Multi-view-type):
 * - TYPE_HEADER (0): Dòng tiêu đề ngày + tổng tiền của ngày đó (`item_tx_date_header.xml`), không cho click.
 * - TYPE_ITEM   (1): Thẻ 1 giao dịch (`item_recent_transaction.xml` tái sử dụng từ HomeFragment), cho phép click để xem chi tiết.
 */
public class CategoryTransactionAdapter extends BaseAdapter {

    private static final int TYPE_HEADER = 0; // Kiểu dòng tiêu đề nhóm ngày
    private static final int TYPE_ITEM = 1;   // Kiểu dòng chi tiết giao dịch

    /**
     * Đại diện cho 1 dòng bất kỳ trong ListView (có thể là Header ngày hoặc là 1 Transaction).
     */
    public static class RowItem {
        public final boolean isHeader;
        public final String dateLabel;
        public final double dayTotal;
        public final Transaction transaction;

        /** Tạo dòng Header nhóm theo ngày kèm tổng tiền ngày đó. */
        public RowItem(String dateLabel, double dayTotal) {
            this.isHeader = true;
            this.dateLabel = dateLabel;
            this.dayTotal = dayTotal;
            this.transaction = null;
        }

        /** Tạo dòng Item chứa dữ liệu 1 giao dịch. */
        public RowItem(Transaction transaction) {
            this.isHeader = false;
            this.dateLabel = null;
            this.dayTotal = 0;
            this.transaction = transaction;
        }
    }

    private final Context context;
    private final List<RowItem> rows;
    private final String defaultCategoryName;
    private final boolean isExpenseMode;

    public CategoryTransactionAdapter(Context context, List<RowItem> rows,
                                      String defaultCategoryName, boolean isExpenseMode) {
        this.context = context;
        this.rows = rows;
        this.defaultCategoryName = defaultCategoryName;
        this.isExpenseMode = isExpenseMode;
    }

    @Override
    public int getCount() {
        return rows != null ? rows.size() : 0;
    }

    @Override
    public RowItem getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    /**
     * Báo cho ListView biết có đúng 2 loại layout để quản lý 2 kho tái chế convertView riêng biệt.
     */
    @Override
    public int getViewTypeCount() {
        return 2;
    }

    /**
     * Xác định dòng tại `position` thuộc loại Header (0) hay Item giao dịch (1).
     */
    @Override
    public int getItemViewType(int position) {
        return rows.get(position).isHeader ? TYPE_HEADER : TYPE_ITEM;
    }

    /**
     * Vô hiệu hóa bấm chọn trên dòng Header ngày; chỉ cho phép chạm vào các dòng giao dịch.
     */
    @Override
    public boolean isEnabled(int position) {
        return !rows.get(position).isHeader;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        RowItem item = rows.get(position);
        LayoutInflater inflater = LayoutInflater.from(context);

        // Nhánh 1: Dựng dòng Header hiển thị "Ngày dd/MM/yyyy" và tổng tiền trong ngày
        if (item.isHeader) {
            View view = convertView != null ? convertView : inflater.inflate(R.layout.item_tx_date_header, parent, false);
            TextView tvDateLabel = view.findViewById(R.id.tvDateGroupLabel);
            TextView tvDateTotal = view.findViewById(R.id.tvDateGroupTotal);

            tvDateLabel.setText("Ngày " + DateUtils.formatToDisplay(item.dateLabel));
            tvDateTotal.setText((isExpenseMode ? "-" : "+") + CurrencyUtils.formatVND(item.dayTotal));
            tvDateTotal.setTextColor(Color.parseColor(isExpenseMode ? "#B91C1C" : "#047857"));
            return view;
        }

        // Nhánh 2: Dựng thẻ giao dịch tái sử dụng từ layout item_recent_transaction.xml
        View view = convertView != null ? convertView : inflater.inflate(R.layout.item_recent_transaction, parent, false);
        // Phải tắt clickable/focusable trên thẻ con để không "nuốt" mất sự kiện OnItemClickListener của ListView
        view.setClickable(false);
        view.setFocusable(false);
        if (view instanceof MaterialCardView) {
            ((MaterialCardView) view).setCardBackgroundColor(Color.WHITE);
        }

        Transaction tx = item.transaction;
        if (tx == null) return view;
        boolean txIncome = Category.TYPE_INCOME.equalsIgnoreCase(tx.getCategoryType());

        TextView tvIcon = view.findViewById(R.id.tvTxIcon);
        TextView tvTitle = view.findViewById(R.id.tvTxTitle);
        TextView tvSub = view.findViewById(R.id.tvTxSub);
        TextView tvAmount = view.findViewById(R.id.tvTxAmount);

        int borderColor = CategoryUiHelper.parseColor(tx.getCategoryColorCode(), txIncome ? "#0A5C36" : "#C62828");
        tvIcon.setBackground(CategoryUiHelper.createCircleBg(context, borderColor, 2));
        tvIcon.setText(CategoryUiHelper.getEmoji(tx.getCategoryIconName()));

        // Ưu tiên hiển thị Ghi chú -> nếu rỗng lấy Tiêu đề -> nếu rỗng lấy tên danh mục mặc định
        String title = defaultCategoryName;
        if (tx.getNote() != null && !tx.getNote().trim().isEmpty()) {
            title = tx.getNote();
        } else if (tx.getTitle() != null && !tx.getTitle().trim().isEmpty()) {
            title = tx.getTitle();
        }
        tvTitle.setText(title);
        tvSub.setText("Chạm để xem chi tiết • " + DateUtils.formatToDisplay(tx.getTransactionDate()));
        tvSub.setTextColor(Color.parseColor("#0A6847"));

        // Định dạng số tiền kèm dấu +/- và nền màu xanh/đỏ theo loại Thu/Chi
        tvAmount.setText((txIncome ? "+" : "-") + CurrencyUtils.formatVND(tx.getAmount()));
        tvAmount.setTextColor(Color.parseColor(txIncome ? "#047857" : "#B91C1C"));
        tvAmount.setBackgroundResource(txIncome ? R.drawable.bg_tx_amount_income : R.drawable.bg_tx_amount_expense);

        return view;
    }
}
