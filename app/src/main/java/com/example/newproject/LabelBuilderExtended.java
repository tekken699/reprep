package com.example.newproject;

import org.json.JSONObject;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;

/**
 * Расширенная логика формирования текста этикетки.
 * Добавлена логика бизнес-дня и кастомной даты производства.
 */
public class LabelBuilderExtended {
    private static final DateTimeFormatter DT_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public static String normalize(String s) {
        if (s == null) return "";
        return s.trim().replace("\\", "/");
    }

    public static String buildLabelText(JSONObject itemJson) {
        String name = normalize(itemJson.optString("name", "—"));
        int shelfHours = itemJson.optInt("shelfLifeHours", 0);
        String notes = itemJson.optString("notes", "").trim();
        int id = itemJson.optInt("id", -1);

        // 1. ОПРЕДЕЛЕНИЕ БАЗОВОЙ ДАТЫ (Вскрытия/Производства)
        // Если из MainActivity передана "customBaseTimestamp" (для тортов), используем её.
        // Иначе берем текущее время.
        long customBase = itemJson.optLong("customBaseTimestamp", 0);
        ZonedDateTime opened;
        if (customBase > 0) {
            opened = ZonedDateTime.ofInstant(Instant.ofEpochMilli(customBase), ZoneId.systemDefault());
        } else {
            opened = ZonedDateTime.now(ZoneId.systemDefault());
        }

        ZonedDateTime expires;

        // 2. СПЕЦИАЛЬНАЯ ЛОГИКА СРОКОВ ГОДНОСТИ
        // ID: 246 (Кофе), 118 (Глейз), 115 (Сироп) -> До 21:00 текущего бизнес-дня
        if (id == 246 || id == 118 || id == 115) {
            // Берем дату открытия и устанавливаем время 21:00
            // Если сейчас уже поздно, это все равно будет 21:00 текущего дня (по логике бизнес-дня)
            expires = opened.withHour(21).withMinute(0).withSecond(0);
        } else {
            // Стандартный расчет: дата старта + часы
            expires = opened.plusHours(shelfHours);
        }

        String openedStr = opened.format(DT_FORMAT);
        String expiresStr = expires.format(DT_FORMAT);

        StringBuilder sb = new StringBuilder();
        sb.append(name).append("\n");
        // Можно менять текст "Дата вскрытия" на "Дата пр-ва" в зависимости от контекста,
        // но пока оставим универсально, как было.
        sb.append("Дата вскрытия: ").append(openedStr).append("\n");
        sb.append("Годен до: ").append(expiresStr).append("\n");
        
        if (!notes.isEmpty()) sb.append("Условия: ").append(notes).append("\n");
        
        return sb.toString();
    }
}