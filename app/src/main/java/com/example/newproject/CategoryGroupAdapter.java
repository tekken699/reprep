package com.example.newproject;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;

public class CategoryGroupAdapter extends RecyclerView.Adapter<CategoryGroupAdapter.ViewHolder> {
    
    private List<JSONObject> groups;
    private String currentGroup;
    private OnGroupClickListener listener;
    
    public interface OnGroupClickListener {
        void onGroupClick(String groupName);
        void onSubcategoryClick(String categoryId);
    }
    
    public CategoryGroupAdapter(List<JSONObject> groups, OnGroupClickListener listener) {
        this.groups = groups;
        this.listener = listener;
    }
    
    public void updateList(List<JSONObject> groups, String currentGroup) {
        this.groups = groups;
        this.currentGroup = currentGroup;
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_category_group, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        try {
            JSONObject group = groups.get(position);
            String groupName = group.getString("group");
            JSONArray subcategories = group.getJSONArray("subcategories");
            
            holder.btnGroup.setText(groupName);
            
            // --- ЛОГИКА ЦВЕТА КНОПКИ ---
            if (groupName.equals("НАЗАД")) {
                // Делаем кнопку "НАЗАД" серой
                holder.btnGroup.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#757575")));
            } else {
                // Остальные кнопки - оранжевые (colorPrimary)
                holder.btnGroup.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FF7043")));
            }
            
            // Очищаем старые подкатегории перед добавлением новых
            holder.layoutSubcategories.removeAllViews();
            
            // Если открыта группа "НАЗАД", значит мы внутри категории -> показываем подкатегории
            if (currentGroup != null && groupName.equals("НАЗАД")) {
                holder.layoutSubcategories.setVisibility(View.VISIBLE);
                
                for (int i = 0; i < subcategories.length(); i++) {
                    JSONObject subcat = subcategories.getJSONObject(i);
                    String catId = subcat.getString("id");
                    String catName = subcat.getString("name");
                    
                    Button btnSubcat = new Button(holder.itemView.getContext());
                    btnSubcat.setText(catName);
                    btnSubcat.setAllCaps(false);
                    
                    // --- СТИЛЬ ПОДКАТЕГОРИЙ (КАК У КАТЕГОРИЙ) ---
                    btnSubcat.setTextSize(18f); // Такой же размер шрифта как у категорий
                    btnSubcat.setTextColor(Color.WHITE);
                    btnSubcat.setBackgroundResource(R.drawable.rounded_button);
                    btnSubcat.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FF7043"))); // Тоже оранжевые
                    
                    // Вычисляем отступы в пикселях (16dp)
                    float density = holder.itemView.getContext().getResources().getDisplayMetrics().density;
                    int paddingVertical = (int)(16 * density);
                    int paddingHorizontal = (int)(8 * density);
                    btnSubcat.setPadding(paddingHorizontal, paddingVertical, paddingHorizontal, paddingVertical);
                    
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    );
                    params.setMargins(0, (int)(8 * density), 0, 0); // Отступ сверху
                    btnSubcat.setLayoutParams(params);
                    
                    final String finalCatId = catId;
                    btnSubcat.setOnClickListener(v -> {
                        if (listener != null) {
                            listener.onSubcategoryClick(finalCatId);
                        }
                    });
                    
                    holder.layoutSubcategories.addView(btnSubcat);
                }
            } else {
                holder.layoutSubcategories.setVisibility(View.GONE);
            }
            
            holder.btnGroup.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onGroupClick(groupName);
                }
            });
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    public int getItemCount() {
        return groups.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        Button btnGroup;
        LinearLayout layoutSubcategories;
        
        ViewHolder(View itemView) {
            super(itemView);
            btnGroup = itemView.findViewById(R.id.btnGroup);
            layoutSubcategories = itemView.findViewById(R.id.layoutSubcategories);
        }
    }
}