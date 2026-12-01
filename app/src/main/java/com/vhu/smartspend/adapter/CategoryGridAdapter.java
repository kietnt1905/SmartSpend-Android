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
import com.vhu.smartspend.utils.CategoryUiHelper;

import java.util.List;

/**
 * Adapter kết nối danh sách Category vào GridView (`gvCategories`) trong màn hình Quản lý danh mục.
 * Dùng layout `item_category_grid.xml` cho từng ô và hỗ trợ làm nổi bật ô đang được chọn để sửa/xóa.
 */
public class CategoryGridAdapter extends BaseAdapter {
    private final Context context;
    private List<Category> categoryList;
    // ID của danh mục đang được người dùng bấm chọn (-1 nếu chưa chọn ô nào)
    private int selectedCategoryId = -1;

    public CategoryGridAdapter(Context context, List<Category> categoryList) {
        this.context = context;
        this.categoryList = categoryList;
    }

    /**
     * Cập nhật lại toàn bộ danh sách danh mục sau khi thêm/sửa/xóa và yêu cầu GridView vẽ lại.
     */
    public void updateData(List<Category> newList) {
        this.categoryList = newList;
        notifyDataSetChanged();
    }

    /**
     * Ghi nhận ID danh mục đang chọn (hoặc -1 để bỏ chọn) rồi vẽ lại viền/nền nổi bật trên lưới.
     */
    public void setSelectedCategoryId(int categoryId) {
        this.selectedCategoryId = categoryId;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return categoryList != null ? categoryList.size() : 0;
    }

    @Override
    public Object getItem(int position) {
        return categoryList != null ? categoryList.get(position) : null;
    }

    @Override
    public long getItemId(int position) {
        return categoryList != null ? categoryList.get(position).getCategoryId() : 0;
    }

    /**
     * Tạo mới hoặc tái sử dụng (convertView) một ô danh mục và đổ dữ liệu tại vị trí `position`.
     */
    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        // Chỉ inflate XML khi chưa có view tái chế
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_category_grid, parent, false);
        }

        Category category = categoryList.get(position);
        if (category == null) return convertView;

        MaterialCardView card = convertView.findViewById(R.id.cardCategoryItem);
        TextView tvIcon = convertView.findViewById(R.id.tvCategoryIconCircle);
        TextView tvName = convertView.findViewById(R.id.tvCategoryName);
        TextView tvType = convertView.findViewById(R.id.tvCategoryType);

        // Hiển thị tên, nền tròn màu và emoji tương ứng với danh mục
        int borderColor = CategoryUiHelper.parseColor(category.getColorCode(), "#0A5C36");
        tvName.setText(category.getName());
        tvIcon.setBackground(CategoryUiHelper.createCircleBg(context, borderColor, 2));
        tvIcon.setText(CategoryUiHelper.getEmoji(category.getIconName()));

        // Làm nổi bật thẻ bằng nền pastel nhẹ + viền dày 2dp nếu danh mục đang được chọn
        boolean isSelected = category.getCategoryId() == selectedCategoryId;
        card.setCardBackgroundColor(isSelected ? CategoryUiHelper.withAlpha(borderColor, 28) : Color.WHITE);
        card.setStrokeWidth(CategoryUiHelper.dp(context, isSelected ? 2 : 1));
        card.setStrokeColor(isSelected ? borderColor : CategoryUiHelper.withAlpha(borderColor, 90));

        // Hiển thị nhãn phân loại "Thu nhập" (xanh) hoặc "Chi tiêu" (đỏ)
        boolean isIncome = Category.TYPE_INCOME.equalsIgnoreCase(category.getType());
        tvType.setBackgroundResource(isIncome ? R.drawable.bg_cat_type_income : R.drawable.bg_cat_type_expense);
        tvType.setText(isIncome ? "Thu nhập" : "Chi tiêu");
        tvType.setTextColor(Color.parseColor(isIncome ? "#15803D" : "#B91C1C"));

        return convertView;
    }
}
