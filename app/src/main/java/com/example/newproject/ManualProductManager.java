package com.example.newproject;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ManualProductManager {
    // Имя файла настроек, где будут храниться товары
    private static final String PREFS = "manual_products_prefs";
    private static final String KEY_PRODUCTS = "saved_manual_products";
    private SharedPreferences prefs;

    public ManualProductManager(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // Получить список всех сохраненных товаров
    public List<JSONObject> getProducts() {
        List<JSONObject> list = new ArrayList<>();
        try {
            String json = prefs.getString(KEY_PRODUCTS, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(arr.getJSONObject(i));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // Добавить новый товар
    public void addProduct(String name, int shelfLifeHours) {
        try {
            List<JSONObject> current = getProducts();
            JSONObject newItem = new JSONObject();
            // Генерируем уникальный ID, чтобы точно отличать товары
            newItem.put("id", UUID.randomUUID().toString()); 
            newItem.put("name", name);
            newItem.put("shelfLifeHours", shelfLifeHours);
            // Присваиваем ID категории "36" (Завтраки/Ручной ввод)
            newItem.put("category", "36"); 
            // Метка, что товар добавлен вручную
            newItem.put("isManual", true); 
            
            current.add(newItem);
            save(current);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Удалить товар по ID
    public void deleteProduct(String id) {
        try {
            List<JSONObject> current = getProducts();
            List<JSONObject> updated = new ArrayList<>();
            for (JSONObject item : current) {
                // Оставляем только те товары, ID которых НЕ совпадает с удаляемым
                if (!item.optString("id").equals(id)) {
                    updated.add(item);
                }
            }
            save(updated);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Сохранение списка в память
    private void save(List<JSONObject> list) {
        JSONArray arr = new JSONArray();
        for (JSONObject item : list) arr.put(item);
        prefs.edit().putString(KEY_PRODUCTS, arr.toString()).apply();
    }
}