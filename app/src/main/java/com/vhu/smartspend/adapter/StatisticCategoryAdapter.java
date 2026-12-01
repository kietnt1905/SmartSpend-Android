package com.vhu.smartspend.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.vhu.smartspend.R;
import com.vhu.smartspend.database.BudgetDAO.CategorySummary;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;

import java.util.List;

/**
 * Adapter hiển thị danh sách thống kê theo từng danh mục trong RecyclerView của StatisticFragment.
 * Mỗi thẻ hiển thị: emoji + màu danh mục, số giao dịch, tổng tiền, tỷ lệ % và thanh ProgressBar.
 */
public class StatisticCategoryAdapter extends RecyclerView.Adapter<StatisticCategoryAdapter.ViewHolder> {

    /**
     * Interface callback báo ngược về StatisticFragment khi người dùng bấm vào 1 danh mục
     * để mở màn hình chi tiết CategoryTransactionsActivity.
     */
    public interface OnCategoryClickListener {
        void onClick(CategorySummary item);
    }

    private final Context context;
    private final List<CategorySummary> list;
    // Tổng tiền của toàn kỳ đang xem (dùng làm mẫu số để tính % tỷ trọng cho từng danh mục)
    private final double totalAmount;
    private final boolean isExpenseMode;
    private final OnCategoryClickListener listener;

    public StatisticCategoryAdapter(Context context, List<CategorySummary> list,
                                    double totalAmount, boolean isExpenseMode,
                                    OnCategoryClickListener listener) {
        this.context = context;
        this.list = list;
        this.totalAmount = totalAmount;
        this.isExpenseMode = isExpenseMode;
        this.listener = listener;
    }

    /**
     * Đúc layout 1 thẻ thống kê danh mục (`item_statistic_category.xml`) và tạo ViewHolder giữ các View con.
     */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_statistic_category, parent, false);
        return new ViewHolder(v);
    }

    /**
     * Đổ dữ liệu thống kê của 1 danh mục vào ViewHolder tại vị trí `position`.
     */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        CategorySummary item = list.get(position);
        // Tính tỷ trọng phần trăm của danh mục so với tổng tiền cả kỳ (làm tròn số nguyên)
        int percent = totalAmount > 0 ? (int) Math.round((item.totalAmount * 100.0) / totalAmount) : 0;
        int color = CategoryUiHelper.parseColor(item.colorCode, isExpenseMode ? "#D32F2F" : "#0B8043");

        // Icon tròn, tên và số lượng giao dịch
        h.tvIcon.setText(CategoryUiHelper.getEmoji(item.iconName));
        h.tvIcon.setBackground(CategoryUiHelper.createCircleBg(context, color, 2));
        h.tvTitle.setText(item.name);
        h.tvSub.setText(item.transactionCount + " giao dịch");

        // Tổng tiền của danh mục (dấu - màu đỏ nếu là Chi tiêu, dấu + màu xanh nếu là Thu nhập)
        h.tvAmount.setText((isExpenseMode ? "-" : "+") + CurrencyUtils.formatVND(item.totalAmount));
        h.tvAmount.setTextColor(Color.parseColor(isExpenseMode ? "#B91C1C" : "#047857"));

        // Nhãn phần trăm kèm nền bo góc màu pastel cùng tông danh mục
        h.tvPercent.setText(percent + "%");
        h.tvPercent.setTextColor(color);
        h.tvPercent.setBackground(CategoryUiHelper.createRoundedBg(
                context, CategoryUiHelper.withAlpha(color, 40), 8));

        // Cập nhật thanh tiến trình ProgressBar và nhuộm màu thanh theo đúng màu danh mục
        h.pb.setProgress(percent);
        h.pb.setProgressTintList(ColorStateList.valueOf(color));

        // Bắt sự kiện chạm vào cả thẻ để mở danh sách giao dịch chi tiết của danh mục này
        h.itemView.setOnClickListener(v -> listener.onClick(item));
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    /**
     * ViewHolder lưu sẵn tham chiếu 6 View con để RecyclerView cuộn mượt (không gọi findViewById lặp lại).
     */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvIcon, tvTitle, tvSub, tvAmount, tvPercent;
        final ProgressBar pb;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvIcon = itemView.findViewById(R.id.tvStatCatIcon);
            tvTitle = itemView.findViewById(R.id.tvStatCatTitle);
            tvSub = itemView.findViewById(R.id.tvStatCatSub);
            tvAmount = itemView.findViewById(R.id.tvStatCatAmount);
            tvPercent = itemView.findViewById(R.id.tvStatCatPercent);
            pb = itemView.findViewById(R.id.pbStatCategory);
        }
    }
}
