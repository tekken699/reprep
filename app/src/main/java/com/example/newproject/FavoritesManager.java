package com.example.newproject;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class FavoritesManager {
    private static final String TAG = "FavoritesManager";
    private static final String PREFS = "label_prefs";
    private static final String KEY_FAVORITES = "favorites_list";

    private final SharedPreferences prefs;

    public FavoritesManager(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<JSONObject> loadFavorites() {
        try {
            String raw = prefs.getString(KEY_FAVORITES, "[]");
            JSONArray arr = new JSONArray(raw);
            List<JSONObject> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(arr.getJSONObject(i));
            }
            return out;
        } catch (Exception e) {
            Log.e(TAG, "loadFavorites error", e);
            return new ArrayList<>();
        }
    }

    public void saveFavorites(List<JSONObject> list) {
        try {
            JSONArray arr = new JSONArray();
            for (JSONObject o : list) arr.put(o);
            prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply();
        } catch (Exception e) {
            Log.e(TAG, "saveFavorites error", e);
        }
    }

    public void toggleFavorite(JSONObject item) {
        if (isFavorite(item)) {
            removeFavorite(item);
        } else {
            addFavorite(item);
        }
    }

    public void addFavorite(JSONObject item) {
        try {
            List<JSONObject> list = loadFavorites();
            // Проверка на дубликаты по ID
            String id = item.optString("id", "");
            for (JSONObject o : list) {
                if (o.optString("id", "").equals(id)) return;
            }
            // Добавляем в начало списка
            list.add(0, item);
            saveFavorites(list);
        } catch (Exception e) {
            Log.e(TAG, "addFavorite error", e);
        }
    }

    public void removeFavorite(JSONObject item) {
        try {
            List<JSONObject> list = loadFavorites();
            String targetId = item.optString("id", "");
            List<JSONObject> newList = new ArrayList<>();
            for (JSONObject o : list) {
                if (!o.optString("id", "").equals(targetId)) {
                    newList.add(o);
                }
            }
            saveFavorites(newList);
        } catch (Exception e) {
            Log.e(TAG, "removeFavorite error", e);
        }
    }

    public boolean isFavorite(JSONObject item) {
        String targetId = item.optString("id", "");
        List<JSONObject> list = loadFavorites();
        for (JSONObject o : list) {
            if (o.optString("id", "").equals(targetId)) return true;
        }
        return false;
    }
}