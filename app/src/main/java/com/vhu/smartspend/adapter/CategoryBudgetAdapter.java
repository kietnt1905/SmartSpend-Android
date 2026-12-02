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
import com.vhu.smartspend.model.Budget;
import com.vhu.smartspend.utils.CategoryUiHelper;
import com.vhu.smartspend.utils.CurrencyUtils;

import java.util.List;

/**
 * Adapter hiển thị danh sách ngân sách theo từng danh mục trong RecyclerView (CategoryBudgetActivity).
 * Tự động đổi màu theo 3 mức: Xanh (< alertPercent%), Cam (>= alertPercent%), Đỏ (>= 100%).
 */
public class CategoryBudgetAdapter extends RecyclerView.Adapter<CategoryBudgetAdapter.ViewHolder> {

    public interface OnBudgetActionListener {
        void onEdit(Budget budget);
        void onDelete(Budget budget);
    }

    private final Context context;
    private List<Budget> list;
    private final OnBudgetActionListener listener;

    public CategoryBudgetAdapter(Context context, List<Budget> list, OnBudgetActionListener listener) {
        this.context = context;
        this.list = list;
        this.listener = listener;
    }

    public void updateData(List<Budget> newList) {
        this.list = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_category_budget, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        Budget b = list.get(position);
        int catColor = CategoryUiHelper.parseColor(b.getCategoryColorCode(), "#0A5C36");
        double spent = b.getSpentAmount();
        double limit = b.getLimitAmount();
        double remaining = limit - spent;
        int alertPct = b.getAlertPercent() > 0 ? b.getAlertPercent() : 80;
        int percent = limit > 0 ? (int) Math.round((spent * 100.0) / limit) : 0;

        h.tvIcon.setText(CategoryUiHelper.getEmoji(b.getCategoryIconName()));
        h.tvIcon.setBackground(CategoryUiHelper.createCircleBg(context, catColor, 2));
        h.tvName.setText(b.getCategoryName() != null ? b.getCategoryName() : "Danh mục");
        h.tvSpentLimit.setText("Đã chi: " + CurrencyUtils.formatVND(spent) + " / " + CurrencyUtils.formatVND(limit));
        h.tvPercent.setText(percent + "%");
        h.pb.setProgress(Math.min(100, Math.max(0, percent)));

        int color, pillBg;
        String status;
        if (percent >= 100 || remaining < 0) {
            color = Color.parseColor("#DC2626");
            pillBg = Color.parseColor("#FEE2E2");
            status = "Vượt ngân sách " + CurrencyUtils.formatVND(Math.abs(remaining));
        } else if (percent >= alertPct) {
            color = Color.parseColor("#D97706");
            pillBg = Color.parseColor("#FEF3C7");
            status = "Chạm ngưỡng " + alertPct + "% • Còn " + CurrencyUtils.formatVND(remaining);
        } else {
            color = Color.parseColor("#0A5C36");
            pillBg = Color.parseColor("#D1FAE5");
            status = "Còn lại " + CurrencyUtils.formatVND(remaining);
        }

        h.tvPercent.setTextColor(color);
        h.tvPercent.setBackground(CategoryUiHelper.createRoundedBg(context, pillBg, 10));
        h.pb.setProgressTintList(ColorStateList.valueOf(color));
        h.tvStatus.setText(status);
        h.tvStatus.setTextColor(color);

        h.itemView.setOnClickListener(v -> listener.onEdit(b));
        h.itemView.setOnLongClickListener(v -> {
            listener.onDelete(b);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return list != null ? list.size() : 0;
    }

    /** ViewHolder lưu sẵn 6 View con để RecyclerView cuộn mượt không gọi findViewById lặp lại. */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvIcon, tvName, tvSpentLimit, tvPercent, tvStatus;
        final ProgressBar pb;

        ViewHolder(@NonNull View v) {
            super(v);
            tvIcon = v.findViewById(R.id.tvCatBudgetIcon);
            tvName = v.findViewById(R.id.tvCatBudgetName);
            tvSpentLimit = v.findViewById(R.id.tvCatBudgetSpentLimit);
            tvPercent = v.findViewById(R.id.tvCatBudgetPercent);
            pb = v.findViewById(R.id.pbCatBudget);
            tvStatus = v.findViewById(R.id.tvCatBudgetStatus);
        }
    }
}
