package com.example.newproject;

import android.util.Log;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class UniversalPrinter {
    private static final String TAG = "UniversalPrinter";
    
    private PrinterConfig config;
    
    public UniversalPrinter(PrinterConfig config) {
        this.config = config;
    }
    
    public byte[] generatePrintData(JSONObject product, int quantity, int widthMm, int heightMm, int gapMm) {
        String language = config.getPrinterLanguage();
        String encoding = config.getEncoding();
        
        // Получаем текст (Название + 2 даты)
        String labelText = LabelBuilder.buildLabelText(product);
        
        Log.d(TAG, "Generating TEXT data: " + widthMm + "x" + heightMm + " qty=" + quantity);
        
        switch (language) {
            case PrinterConfig.LANGUAGE_TSC:
                return generateTscData(labelText, widthMm, heightMm, gapMm, encoding, quantity);
                
            case PrinterConfig.LANGUAGE_ESCPOS:
                return generateEscPosData(labelText, encoding);
                
            case PrinterConfig.LANGUAGE_ZPL:
                return generateZplData(labelText, widthMm, gapMm);
                
            case PrinterConfig.LANGUAGE_EPL:
                return generateEplData(labelText, widthMm, gapMm);
                
            default:
                return generateEscPosData(labelText, "CP866");
        }
    }
    
    /**
     * Генерация TSC команд.
     * С увеличенным отступом между датами.
     */
    private byte[] generateTscData(String text, int widthMm, int heightMm, int gapMm, String encoding, int quantity) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            
            boolean isSmallLabel = heightMm <= 25;
            
            // Настройки шрифтов
            String fontName, fontDate;
            int lhName, lhDate; // Высота строки
            double charsPerMmName, charsPerMmDate; 
            int yPos;
            
            // Настройка отступа между датами (в точках, 8 точек = 1 мм)
            int extraGapDots; 
            
            if (isSmallLabel) {
                // ДЛЯ МАЛЕНЬКИХ ЭТИКЕТОК (30x20)
                fontName = "3";      // Название
                fontDate = "2";      // Даты
                lhName = 25;         
                lhDate = 15;         
                charsPerMmName = 0.6; 
                charsPerMmDate = 1.0;
                yPos = 5;
                extraGapDots = 16;   // ~2 мм
            } else {
                // ДЛЯ БОЛЬШИХ ЭТИКЕТОК
                fontName = "4";      
                fontDate = "3";      
                lhName = 40;
                lhDate = 25;
                charsPerMmName = 0.4;
                charsPerMmDate = 0.6;
                yPos = 20;
                extraGapDots = 24;   // ~3 мм
            }
            
            int maxHeightDots = (heightMm * 8) - 5;

            String sizeCmd = String.format("SIZE %d mm,%d mm\r\n", widthMm, heightMm);
            appendAscii(baos, sizeCmd);
            appendAscii(baos, String.format("GAP %d mm,0 mm\r\n", gapMm));
            appendAscii(baos, "DIRECTION 1,0\r\n");
            appendAscii(baos, "SET TEAR ON\r\n");
            appendAscii(baos, "CLS\r\n");
            
            // Установка кодировки (обычно CP1251 для русских букв в режиме Text)
            if ("CP866".equals(encoding)) appendAscii(baos, "CODEPAGE 17\r\n"); 
            else if ("CP1251".equals(encoding)) appendAscii(baos, "CODEPAGE 1251\r\n");
            else appendAscii(baos, "CODEPAGE 17\r\n");
            
            String[] paragraphs = text.split("\n");
            
            for (int i = 0; i < paragraphs.length; i++) {
                String rawLine = paragraphs[i];
                
                // Если это третья строка (i=2), значит это вторая дата -> добавляем отступ
                if (i == 2) {
                    yPos += extraGapDots;
                }
                
                // Настройки для текущей строки
                boolean isName = (i == 0);
                String font = isName ? fontName : fontDate;
                int lineHeight = isName ? lhName : lhDate;
                double factor = isName ? charsPerMmName : charsPerMmDate;
                
                int maxChars = (int) (widthMm * factor);
                if (maxChars < 5) maxChars = 5;

                List<String> wrappedLines = splitTextIdeally(rawLine, maxChars);
                for (String line : wrappedLines) {
                    if (yPos + 20 > maxHeightDots) break;

                    appendAscii(baos, String.format("TEXT 10,%d,\"%s\",0,1,1,\"", yPos, font));
                    try { baos.write(line.getBytes(encoding)); } 
                    catch (UnsupportedEncodingException e) { baos.write(line.getBytes("CP866")); }
                    appendAscii(baos, "\"\r\n");
                    
                    yPos += lineHeight;
                }
            }
            
            appendAscii(baos, "PRINT " + quantity + ",1\r\n");
            return baos.toByteArray();
            
        } catch (Exception e) {
            Log.e(TAG, "TSC generation error", e);
            return new byte[0];
        }
    }
    
    private List<String> splitTextIdeally(String text, int maxLen) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) return result;
        String[] words = text.split("\\s+");
        StringBuilder currentLine = new StringBuilder();
        for (String word : words) {
            if (word.length() > maxLen) {
                if (currentLine.length() > 0) { result.add(currentLine.toString()); currentLine = new StringBuilder(); }
                while (word.length() > maxLen) { result.add(word.substring(0, maxLen)); word = word.substring(maxLen); }
                currentLine.append(word);
            } else if (currentLine.length() + word.length() + 1 > maxLen) {
                result.add(currentLine.toString()); currentLine = new StringBuilder(); currentLine.append(word);
            } else {
                if (currentLine.length() > 0) currentLine.append(" ");
                currentLine.append(word);
            }
        }
        if (currentLine.length() > 0) result.add(currentLine.toString());
        return result;
    }
    
    private byte[] generateEscPosData(String text, String encoding) {
        try { return EscPosPrinter.buildEscPosBytes(text, encoding); } 
        catch (Exception e) { return text.getBytes(StandardCharsets.UTF_8); }
    }
    
    private byte[] generateZplData(String text, int widthMm, int gapMm) {
        try {
            text = text.replace("^", "\\^").replace("~", "\\~");
            byte[] textBytes = text.getBytes("UTF-8");
            String textUtf8 = new String(textBytes, StandardCharsets.ISO_8859_1);
            String zpl = String.format("^XA\n^CI28\n^PW%d\n^LL320\n^FO20,20\n^A0N,30,30\n^FD%s^FS\n^XZ", widthMm * 8, textUtf8);
            return zpl.getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) { return text.getBytes(StandardCharsets.UTF_8); }
    }
    
    private byte[] generateEplData(String text, int widthMm, int gapMm) {
        try {
            String epl = String.format("N\nq%d\nQ320,%d\nA20,20,0,3,1,1,N,\"%s\"\nP1\n", widthMm * 8, gapMm * 8, text);
            return epl.getBytes("CP866");
        } catch (Exception e) { return text.getBytes(StandardCharsets.US_ASCII); }
    }
    
    public byte[] generateTestData(int widthMm, int heightMm, int gapMm) {
        String language = config.getPrinterLanguage();
        String encoding = config.getEncoding();
        String testText = "ТЕСТ\n" + widthMm + "x" + heightMm + "\n" + encoding;
        
        if (PrinterConfig.LANGUAGE_TSC.equals(language)) {
             return generateTscData(testText, widthMm, heightMm, gapMm, encoding, 1);
        }
        return generateEscPosData(testText, "CP866");
    }
    
    private void appendAscii(ByteArrayOutputStream baos, String text) {
        try { baos.write(text.getBytes(StandardCharsets.US_ASCII), 0, text.length()); } catch (Exception e) {}
    }
}