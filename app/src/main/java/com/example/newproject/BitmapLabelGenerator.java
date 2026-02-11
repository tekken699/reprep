package com.example.newproject;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.Log;

import java.io.ByteArrayOutputStream;

/**
 * Генерация Bitmap с авто-подгонкой шрифта (fit-to-width) и экспорт в ESC/POS raster.
 */
public class BitmapLabelGenerator {
    private static final String TAG = "BitmapLabelGen";

    /**
     * Генерирует Bitmap: уменьшает fontPx пока текст не поместится в maxWidthPx и maxLines.
     * @param text текст
     * @param initialFontPx начальный размер шрифта
     * @param maxWidthPx ширина в пикселях
     * @param maxLines максимальное число строк (0 = не ограничивать)
     */
    public static Bitmap generateBitmap(String text, int initialFontPx, int maxWidthPx, int maxLines) {
        int fontPx = initialFontPx;
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        
        // Используем шрифт с поддержкой кириллицы
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        StaticLayout layout;
        int height;
        while (fontPx >= 8) {
            paint.setTextSize(fontPx);
            layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, maxWidthPx)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER) // Центрирование текста
                    .setLineSpacing(0, 1)
                    .setIncludePad(false)
                    .build();
            height = layout.getHeight();
            int lines = layout.getLineCount();
            if ((maxLines <= 0 || lines <= maxLines) && layout.getWidth() <= maxWidthPx) {
                // fits
                Bitmap bmp = Bitmap.createBitmap(maxWidthPx, height, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                canvas.drawColor(Color.WHITE);
                canvas.translate(0, 0);
                layout.draw(canvas);
                return bmp;
            }
            fontPx -= 1; // уменьшаем и пробуем снова
        }
        // fallback: рендерим с минимальным шрифтом
        paint.setTextSize(8);
        layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, maxWidthPx)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0, 1)
                .setIncludePad(false)
                .build();
        height = layout.getHeight();
        Bitmap bmp = Bitmap.createBitmap(maxWidthPx, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Color.WHITE);
        layout.draw(canvas);
        return bmp;
    }

    /**
     * Конвертирует Bitmap в ESC/POS raster (GS v 0). Параметры: threshold, invert, msbFirst, m.
     */
    public static byte[] bitmapToEscPosRaster(Bitmap bmp, int threshold, boolean invert, boolean msbFirst, byte m) {
        int width = bmp.getWidth();
        int height = bmp.getHeight();
        int widthBytes = (width + 7) / 8;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte xL = (byte) (widthBytes & 0xFF);
        byte xH = (byte) ((widthBytes >> 8) & 0xFF);
        byte yL = (byte) (height & 0xFF);
        byte yH = (byte) ((height >> 8) & 0xFF);
        try {
            baos.write(new byte[]{0x1D, 0x76, 0x30, m, xL, xH, yL, yH});
            for (int y = 0; y < height; y++) {
                for (int xb = 0; xb < widthBytes; xb++) {
                    byte slice = 0;
                    for (int bit = 0; bit < 8; bit++) {
                        int x = xb * 8 + bit;
                        int color = 0xFFFFFF;
                        if (x < width) color = bmp.getPixel(x, y);
                        int luminance = (int) (0.299 * ((color >> 16) & 0xFF) + 0.587 * ((color >> 8) & 0xFF) + 0.114 * (color & 0xFF));
                        boolean black = luminance < threshold;
                        if (invert) black = !black;
                        int bitVal = black ? 1 : 0;
                        if (msbFirst) slice |= (byte) (bitVal << (7 - bit));
                        else slice |= (byte) (bitVal << bit);
                    }
                    baos.write(slice);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "bitmapToEscPosRaster error", e);
        }
        return baos.toByteArray();
    }

    /**
     * Генерирует Bitmap с текстом на кириллице (новая реализация).
     */
    public static Bitmap generateBitmapCyrillic(String text, int initialFontPx, int maxWidthPx, int maxLines) {
        return generateBitmap(text, initialFontPx, maxWidthPx, maxLines);
    }
}