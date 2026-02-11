package com.example.newproject;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;
import java.util.Vector;

public class TscLabelPrinter {
    private static final String TAG = "TscLabelPrinter";

    public enum DIRECTION { FORWARD, BACKWARD }
    public enum MIRROR { NORMAL, MIRROR }

    private Vector<Byte> command;

    public TscLabelPrinter() {
        command = new Vector<>();
    }

    public void addCls() {
        addStrToCommand("CLS\r\n");
    }

    public void addSize(int width, int height) {
        addStrToCommand(String.format("SIZE %d mm,%d mm\r\n", width, height));
    }

    public void addGap(int gap) {
        addStrToCommand(String.format("GAP %d mm,0 mm\r\n", gap));
    }

    public void addDirection(DIRECTION direction, MIRROR mirror) {
        int dir = (direction == DIRECTION.FORWARD) ? 1 : 0;
        int mir = (mirror == MIRROR.NORMAL) ? 0 : 1;
        addStrToCommand(String.format("DIRECTION %d,%d\r\n", dir, mir));
    }

    /**
     * Установка кодовой страницы на основе выбранной настройки
     */
    public void setEncoding(String encodingName) {
        // Переводим Java-названия в номера кодовых страниц принтеров (TSPL)
        String codePageStr = "866"; // По умолчанию

        if (encodingName == null) encodingName = "CP866";
        String upperEnc = encodingName.toUpperCase();

        if (upperEnc.contains("1251")) {
            codePageStr = "1251"; // Cyrillic Windows
        } else if (upperEnc.contains("866")) {
            codePageStr = "866";  // Cyrillic DOS
        } else if (upperEnc.contains("GB2312") || upperEnc.contains("GBK")) {
            codePageStr = "936";  // Simplified Chinese
        } else if (upperEnc.contains("UTF")) {
            codePageStr = "UTF-8"; // Если принтер поддерживает
        }

        // Отправляем команду принтеру
        addStrToCommand("CODEPAGE " + codePageStr + "\r\n");
    }

    /**
     * Печать текста с учетом кодировки
     */
    public void addText(int x, int y, String font, int rotation, int x_mul, int y_mul, String text, String encodingName) {
        // Формируем заголовок команды
        String cmdHeader = String.format("TEXT %d,%d,\"%s\",%d,%d,%d,\"", x, y, font, rotation, x_mul, y_mul);
        addStrToCommand(cmdHeader);
        
        // Само тело текста переводим в байты согласно выбранной кодировке
        try {
            if (encodingName == null || encodingName.isEmpty()) encodingName = "CP866";
            
            // Fix для китайских кодировок: Java использует каноничные имена
            if (encodingName.equalsIgnoreCase("GB2312")) encodingName = "GB2312";
            if (encodingName.equalsIgnoreCase("CP866")) encodingName = "CP866";

            byte[] textBytes = text.getBytes(encodingName);
            for (byte b : textBytes) {
                // Экранируем кавычки, если они есть в тексте (хотя в TSPL это сложно, просто шлем байты)
                command.add(b);
            }
        } catch (UnsupportedEncodingException e) {
            Log.e(TAG, "Encoding error: " + encodingName, e);
            // Fallback на ASCII
            for (byte b : text.getBytes()) command.add(b);
        }
        
        // Закрываем кавычку команды TEXT
        addStrToCommand("\"\r\n");
    }

    public void addPrint(int copies, int quantity) {
        addStrToCommand(String.format("PRINT %d,%d\r\n", copies, quantity));
    }
    
    public byte[] getCommandBytes() {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        for (Byte b : command) baos.write(b);
        return baos.toByteArray();
    }

    private void addStrToCommand(String str) {
        try {
            byte[] bytes = str.getBytes("US-ASCII");
            for (byte b : bytes) command.add(b);
        } catch (Exception e) {}
    }
}