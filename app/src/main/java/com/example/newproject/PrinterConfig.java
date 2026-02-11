package com.example.newproject;

import android.content.SharedPreferences;
import android.util.Log;

public class PrinterConfig {
    private static final String TAG = "PrinterConfig";
    public static final String PRINTER_TYPE = "printer_type";
    public static final String PRINTER_ENCODING = "printer_encoding";
    public static final String PRINTER_LANGUAGE = "printer_language";
    
    public static final String TYPE_AUTO = "AUTO";
    public static final String TYPE_ATOL = "ATOL";
    public static final String TYPE_EPSON = "EPSON";
    public static final String TYPE_ZEBRA = "ZEBRA";
    public static final String TYPE_GENERIC = "GENERIC";
    
    public static final String LANGUAGE_TSC = "TSC";
    public static final String LANGUAGE_ESCPOS = "ESC/POS";
    public static final String LANGUAGE_ZPL = "ZPL";
    public static final String LANGUAGE_EPL = "EPL";
    
    private SharedPreferences prefs;
    
    // Кэшированные значения
    private String cachedPrinterType;
    private String cachedPrinterLanguage;
    private String cachedEncoding;
    
    public PrinterConfig(SharedPreferences prefs) {
        this.prefs = prefs;
        loadCachedValues();
        Log.d(TAG, "PrinterConfig создан. Настройки:");
        Log.d(TAG, "  Тип: " + cachedPrinterType);
        Log.d(TAG, "  Язык: " + cachedPrinterLanguage);
        Log.d(TAG, "  Кодировка: " + cachedEncoding);
    }
    
    // Загрузить значения из SharedPreferences в кэш
    private void loadCachedValues() {
        cachedPrinterType = prefs.getString(PRINTER_TYPE, TYPE_AUTO);
        cachedPrinterLanguage = prefs.getString(PRINTER_LANGUAGE, LANGUAGE_TSC);
        cachedEncoding = prefs.getString(PRINTER_ENCODING, "CP866");
        
        // Проверяем, что значения не null
        if (cachedPrinterType == null) cachedPrinterType = TYPE_AUTO;
        if (cachedPrinterLanguage == null) cachedPrinterLanguage = LANGUAGE_TSC;
        if (cachedEncoding == null) cachedEncoding = "CP866";
    }
    
    // Очистить кэш (принудительно перезагрузить из SharedPreferences)
    public void refresh() {
        Log.d(TAG, "PrinterConfig.refresh() - обновление кэша");
        loadCachedValues();
        Log.d(TAG, "  Тип: " + cachedPrinterType);
        Log.d(TAG, "  Язык: " + cachedPrinterLanguage);
        Log.d(TAG, "  Кодировка: " + cachedEncoding);
    }
    
    public String getPrinterType() {
        return cachedPrinterType;
    }
    
    public String getPrinterLanguage() {
        return cachedPrinterLanguage;
    }
    
    public String getEncoding() {
        return cachedEncoding;
    }
    
    public void savePrinterType(String type) {
        Log.d(TAG, "Сохранение типа принтера: " + type);
        if (type == null) type = TYPE_AUTO;
        cachedPrinterType = type;
        prefs.edit().putString(PRINTER_TYPE, type).apply();
    }
    
    public void savePrinterLanguage(String language) {
        Log.d(TAG, "Сохранение языка: " + language);
        if (language == null) language = LANGUAGE_TSC;
        cachedPrinterLanguage = language;
        prefs.edit().putString(PRINTER_LANGUAGE, language).apply();
    }
    
    public void saveEncoding(String encoding) {
        Log.d(TAG, "Сохранение кодировки: " + encoding);
        if (encoding == null) encoding = "CP866";
        cachedEncoding = encoding;
        prefs.edit().putString(PRINTER_ENCODING, encoding).apply();
    }
    
    // Сохранить все настройки сразу
    public void saveAll(String type, String language, String encoding) {
        Log.d(TAG, "PrinterConfig.saveAll() - сохранение:");
        Log.d(TAG, "  Тип: " + type);
        Log.d(TAG, "  Язык: " + language);
        Log.d(TAG, "  Кодировка: " + encoding);
        
        // Проверяем на null
        if (type == null) type = TYPE_AUTO;
        if (language == null) language = LANGUAGE_TSC;
        if (encoding == null) encoding = "CP866";
        
        cachedPrinterType = type;
        cachedPrinterLanguage = language;
        cachedEncoding = encoding;
        
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(PRINTER_TYPE, type);
        editor.putString(PRINTER_LANGUAGE, language);
        editor.putString(PRINTER_ENCODING, encoding);
        editor.apply();
        // Небольшая задержка для гарантии сохранения
				try {
						Thread.sleep(50);
				} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
				}

				// Двойная проверка сохранения
				Log.d(TAG, "Проверка сохранения в SharedPreferences:");
				String savedType = prefs.getString(PRINTER_TYPE, "не найден");
				String savedLanguage = prefs.getString(PRINTER_LANGUAGE, "не найден");
				String savedEncoding = prefs.getString(PRINTER_ENCODING, "не найден");
				Log.d(TAG, "  Тип из prefs: " + savedType);
				Log.d(TAG, "  Язык из prefs: " + savedLanguage);
				Log.d(TAG, "  Кодировка из prefs: " + savedEncoding);

				// Проверяем, совпадают ли сохраненные значения
				if (!savedType.equals(type)) {
						Log.e(TAG, "ОШИБКА: Тип не сохранен! Ожидалось: " + type + ", получили: " + savedType);
				}
				if (!savedLanguage.equals(language)) {
						Log.e(TAG, "ОШИБКА: Язык не сохранен! Ожидалось: " + language + ", получили: " + savedLanguage);
				}
				if (!savedEncoding.equals(encoding)) {
						Log.e(TAG, "ОШИБКА: Кодировка не сохранена! Ожидалось: " + encoding + ", получили: " + savedEncoding);
				}
				
				
				
        // Проверяем сохранение
        Log.d(TAG, "Проверка сохранения в SharedPreferences:");
        Log.d(TAG, "  Тип из prefs: " + prefs.getString(PRINTER_TYPE, "не найден"));
        Log.d(TAG, "  Язык из prefs: " + prefs.getString(PRINTER_LANGUAGE, "не найден"));
        Log.d(TAG, "  Кодировка из prefs: " + prefs.getString(PRINTER_ENCODING, "не найден"));
    }
    
    // Получить человеческое название типа принтера
    public static String getPrinterTypeName(String type) {
        if (type == null) return "Неизвестный";
        
        switch (type) {
            case TYPE_AUTO: return "Автоопределение";
            case TYPE_ATOL: return "АТОЛ (этикетки)";
            case TYPE_EPSON: return "Epson (чеки)";
            case TYPE_ZEBRA: return "Zebra (этикетки)";
            case TYPE_GENERIC: return "Другой принтер";
            default: return "Неизвестный";
        }
    }
    
    // Получить человеческое название языка
    public static String getLanguageName(String language) {
        if (language == null) return "Неизвестный";
        
        switch (language) {
            case LANGUAGE_TSC: return "TSC (АТОЛ)";
            case LANGUAGE_ESCPOS: return "ESC/POS (чеки)";
            case LANGUAGE_ZPL: return "ZPL (Zebra)";
            case LANGUAGE_EPL: return "EPL (Eltron)";
            default: return "Неизвестный";
        }
    }
}