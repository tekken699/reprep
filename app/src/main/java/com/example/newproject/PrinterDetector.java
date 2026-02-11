package com.example.newproject;

import android.hardware.usb.UsbDevice;
import android.util.Log;
import java.util.HashMap;
import java.util.Map;

public class PrinterDetector {
    private static final String TAG = "PrinterDetector";
    
    // База VID/PID известных принтеров
    private static final Map<String, String> PRINTER_DATABASE = new HashMap<>();
    
    static {
        // ATOL принтеры (ВАЖНО: hex значения в нижнем регистре!)
        PRINTER_DATABASE.put("6868:0500", "ATOL"); // ATOL BP21
        PRINTER_DATABASE.put("0416:5012", "ATOL"); // ATOL BP40
        PRINTER_DATABASE.put("0416:5013", "ATOL"); // ATOL BP45
        PRINTER_DATABASE.put("0483:5740", "ATOL"); // Еще один вариант для АТОЛ
        
        // Epson принтеры
        PRINTER_DATABASE.put("04b8:0202", "EPSON"); // TM-T88V
        PRINTER_DATABASE.put("04b8:0e03", "EPSON"); // TM-T20
        PRINTER_DATABASE.put("04b8:0e15", "EPSON"); // TM-T70
        
        // Zebra принтеры
        PRINTER_DATABASE.put("0c2e:0720", "ZEBRA"); // GK420t
        PRINTER_DATABASE.put("0c2e:0721", "ZEBRA"); // GX430t
        PRINTER_DATABASE.put("0c2e:0722", "ZEBRA"); // ZD410
        
        // Star Micronics
        PRINTER_DATABASE.put("0519:0003", "GENERIC"); // TSP100
        PRINTER_DATABASE.put("0519:0001", "GENERIC"); // BSC10
        
        // Citizen
        PRINTER_DATABASE.put("08b7:0023", "GENERIC"); // CT-S310
        
        // POS принтеры
        PRINTER_DATABASE.put("1a86:7584", "GENERIC"); // CHINA POS
    }
    
    /**
     * Определить тип принтера по VID/PID
     */
    public static String detectPrinterType(UsbDevice device) {
        if (device == null) {
            Log.d(TAG, "Device is null, returning GENERIC");
            return PrinterConfig.TYPE_GENERIC;
        }
        
        int vid = device.getVendorId();
        int pid = device.getProductId();
        String key = String.format("%04x:%04x", vid, pid).toLowerCase(); // В нижнем регистре
        
        Log.d(TAG, "Detecting printer: VID=0x" + Integer.toHexString(vid) + 
                   ", PID=0x" + Integer.toHexString(pid) + ", key=" + key);
        Log.d(TAG, "Device name: " + device.getDeviceName());
        Log.d(TAG, "Device product name: " + device.getProductName());
        
        // Проверяем по базе данных
        if (PRINTER_DATABASE.containsKey(key)) {
            String type = PRINTER_DATABASE.get(key);
            Log.d(TAG, "Printer detected in database: " + type);
            return type;
        }
        
        // Если не нашли в базе, проверяем по имени (регистр не важен)
        String deviceName = device.getDeviceName();
        String productName = device.getProductName();
        
        if (deviceName != null) {
            String lowerName = deviceName.toLowerCase();
            if (lowerName.contains("atol")) {
                Log.d(TAG, "Found ATOL in device name");
                return PrinterConfig.TYPE_ATOL;
            }
            if (lowerName.contains("epson")) {
                Log.d(TAG, "Found EPSON in device name");
                return PrinterConfig.TYPE_EPSON;
            }
            if (lowerName.contains("zebra")) {
                Log.d(TAG, "Found ZEBRA in device name");
                return PrinterConfig.TYPE_ZEBRA;
            }
        }
        
        if (productName != null) {
            String lowerProduct = productName.toLowerCase();
            if (lowerProduct.contains("atol")) return PrinterConfig.TYPE_ATOL;
            if (lowerProduct.contains("epson")) return PrinterConfig.TYPE_EPSON;
            if (lowerProduct.contains("zebra")) return PrinterConfig.TYPE_ZEBRA;
        }
        
        Log.d(TAG, "Printer not recognized, returning GENERIC");
        return PrinterConfig.TYPE_GENERIC;
    }
    
    /**
     * Рекомендовать язык печати для типа принтера
     */
    public static String recommendLanguage(String printerType) {
        switch (printerType) {
            case PrinterConfig.TYPE_ATOL:
                return PrinterConfig.LANGUAGE_TSC;
            case PrinterConfig.TYPE_EPSON:
                return PrinterConfig.LANGUAGE_ESCPOS;
            case PrinterConfig.TYPE_ZEBRA:
                return PrinterConfig.LANGUAGE_ZPL;
            default:
                return PrinterConfig.LANGUAGE_ESCPOS; // ESC/POS как наиболее универсальный
        }
    }
    
    /**
     * Рекомендовать кодировку для принтера
     */
    public static String recommendEncoding(String printerType) {
        switch (printerType) {
            case PrinterConfig.TYPE_ATOL:
                return "CP1251"; // Лучше всего работает с АТОЛ
            case PrinterConfig.TYPE_EPSON:
                return "CP1251"; // Windows Cyrillic
            case PrinterConfig.TYPE_ZEBRA:
                return "UTF-8"; // ZPL поддерживает UTF-8
            default:
                return "CP1251"; // Наиболее распространенная
        }
    }
}