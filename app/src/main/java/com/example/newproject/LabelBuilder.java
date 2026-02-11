package com.example.newproject;

import org.json.JSONObject;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;

/**
 * Формирование текста этикетки.
 * Формат: Название + Дата начала + Дата окончания.
 */
public class LabelBuilder {
    // Формат даты. Если нужно убрать время, уберите " HH:mm"
    private static final DateTimeFormatter DT_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public static String normalize(String s) {
        if (s == null) return "";
        return s.trim().replace("\\", "/");
    }

    public static String buildLabelText(JSONObject itemJson) {
        String name = normalize(itemJson.optString("name", "—"));
        int id = itemJson.optInt("id", -1);
        
        // Получаем наши сохраненные часы (в том числе умноженные)
        int shelfHours = itemJson.optInt("shelfLifeHours", 0);

        // 1. ОПРЕДЕЛЕНИЕ ДАТЫ НАЧАЛА
        long customBase = itemJson.optLong("customBaseTimestamp", 0);
        ZonedDateTime opened;
        if (customBase > 0) {
            opened = ZonedDateTime.ofInstant(Instant.ofEpochMilli(customBase), ZoneId.systemDefault());
        } else {
            opened = ZonedDateTime.now(ZoneId.systemDefault());
        }

        // 2. УМНЫЙ КАЛЕНДАРНЫЙ РАСЧЕТ СРОКА ГОДНОСТИ
        ZonedDateTime expires;
        
        // Спец. логика для кофе (246), глейза (118), сиропа (115) -> до 21:00
        if (id == 246 || id == 118 || id == 115) {
            expires = opened.withHour(21).withMinute(0).withSecond(0);
        } else {
            // --- НОВАЯ МЕХАНИКА ОБРАТНОЙ РАСШИФРОВКИ ---
            if (shelfHours > 0 && shelfHours % 720 == 0) {
                // Если делится на 720 без остатка — значит, человек выбирал "Месяцы". 
                // Прибавляем ровно календарные месяцы (учитывая високосные года и разную длину месяцев!)
                expires = opened.plusMonths(shelfHours / 720);
                
            } else if (shelfHours > 0 && shelfHours % 24 == 0) {
                // Если делится на 24 — значит, выбирали "Дни". Прибавляем дни.
                expires = opened.plusDays(shelfHours / 24);
                
            } else {
                // Иначе прибавляем обычные часы
                expires = opened.plusHours(shelfHours);
            }
        }

        String openedStr = opened.format(DT_FORMAT);
        String expiresStr = expires.format(DT_FORMAT);

        // 3. СБОРКА ТЕКСТА
        StringBuilder sb = new StringBuilder();
        sb.append(name).append("\n");
        sb.append(openedStr).append("\n");
        sb.append(expiresStr);
        
        return sb.toString();
    }
}