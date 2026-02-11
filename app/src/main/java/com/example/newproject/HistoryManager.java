package com.example.newproject;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/**
 * Управление историей печати и локальными сроками (SharedPreferences).
 */
public class HistoryManager {
    private static final String TAG = "HistoryManager";
    private static final String PREFS = "label_prefs";
    private static final String KEY_HISTORY = "print_history";
    private static final String KEY_LOCAL_SHELF = "local_shelf";

    private final SharedPreferences prefs;

    public HistoryManager(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<JSONObject> loadHistory() {
        try {
            String raw = prefs.getString(KEY_HISTORY, "[]");
            JSONArray arr = new JSONArray(raw);
            List<JSONObject> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) out.add(arr.getJSONObject(i));
            return out;
        } catch (Exception e) {
            Log.w(TAG, "loadHistory error", e);
            return new ArrayList<>();
        }
    }

    public void saveHistory(List<JSONObject> list) {
        try {
            JSONArray arr = new JSONArray();
            for (JSONObject o : list) arr.put(o);
            prefs.edit().putString(KEY_HISTORY, arr.toString()).apply();
        } catch (Exception e) {
            Log.w(TAG, "saveHistory error", e);
        }
    }

    /**
     * Добавляет товар в начало истории. 
     * Если товар с таким именем уже был, он удаляется из старой позиции.
     */
    public void addToHistory(JSONObject item) {
        try {
            List<JSONObject> list = loadHistory();
            String newName = item.optString("name", "").trim();
            
            List<JSONObject> uniqueList = new ArrayList<>();
            
            // 1. Сначала добавляем новый элемент (он будет сверху)
            uniqueList.add(item);
            
            // 2. Копируем старые элементы, пропуская те, у которых такое же имя
            for (JSONObject oldItem : list) {
                String oldName = oldItem.optString("name", "").trim();
                // Сравниваем имена (игнорируем регистр: "Торт" == "торт")
                if (!oldName.equalsIgnoreCase(newName)) {
                    uniqueList.add(oldItem);
                }
            }
            
            // Опционально: можно ограничить историю, например, 100 записями
            if (uniqueList.size() > 100) {
                uniqueList = uniqueList.subList(0, 100);
            }
            
            saveHistory(uniqueList);
        } catch (Exception e) {
            Log.w(TAG, "addToHistory error", e);
        }
    }

    public JSONObject getLocalShelfMap() {
        try {
            String raw = prefs.getString(KEY_LOCAL_SHELF, "{}");
            return new JSONObject(raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public void saveLocalShelfMap(JSONObject map) {
        prefs.edit().putString(KEY_LOCAL_SHELF, map.toString()).apply();
    }
}