package com.example.newproject;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class EscPosPrinter {

    /**
     * Построить ESC/POS байты для печати текста с правильной кодировкой для АТОЛ.
     * @param labelText текст этикетки
     * @param encodingName имя кодировки: "CP866", "CP1251"
     * @return массив байтов для отправки на принтер
     */
    public static byte[] buildEscPosBytes(String labelText, String encodingName) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();

            // ESC @ (инициализация)
            out.write(new byte[]{0x1B, 0x40});

            // Установка кодовой страницы для кириллицы
            // Для АТОЛ: 17 = CP866, 19 = CP1251
            if ("CP866".equals(encodingName)) {
                // Кодовая страница 866 (Cyrillic)
                out.write(new byte[]{0x1B, 0x74, 0x11}); // ESC t 17
            } else if ("CP1251".equals(encodingName)) {
                // Кодовая страница Windows Cyrillic
                out.write(new byte[]{0x1B, 0x74, 0x13}); // ESC t 19
            } else {
                // По умолчанию CP866
                out.write(new byte[]{0x1B, 0x74, 0x11});
            }

            // Установка шрифта
            out.write(new byte[]{0x1B, 0x4D, 0x00}); // ESC M 0 (Font A)

            // Центрирование
            out.write(new byte[]{0x1B, 0x61, 0x01}); // ESC a 1 (Center)

            // Полужирный шрифт
            out.write(new byte[]{0x1B, 0x45, 0x01}); // ESC E 1 (Bold ON)

            // Преобразуем текст в байты выбранной кодировкой
            Charset charset;
            try {
                charset = Charset.forName(encodingName);
            } catch (Exception e) {
                charset = Charset.forName("CP866"); // fallback на CP866
            }

            byte[] textBytes = labelText.getBytes(charset);
            out.write(textBytes);

            // Отмена полужирного
            out.write(new byte[]{0x1B, 0x45, 0x00}); // ESC E 0 (Bold OFF)

            // Переводы строки
            out.write(new byte[]{0x0A, 0x0A, 0x0A});

            // Частичная обрезка (GS V m)
            out.write(new byte[]{0x1D, 0x56, 0x01}); // GS V 1

            return out.toByteArray();
        } catch (Exception e) {
            // В случае ошибки возвращаем текст в CP866
            return labelText.getBytes(Charset.forName("CP866"));
        }
    }

    /**
     * Удобная перегрузка: CP866 как основная для кириллицы на АТОЛ.
     */
    public static byte[] buildEscPosBytes(String labelText) {
        return buildEscPosBytes(labelText, "CP866");
    }

    /**
     * Отправка тестовой страницы для проверки кодировки.
     */
    public static byte[] buildTestPage(String encodingName) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();

            // Инициализация
            out.write(new byte[]{0x1B, 0x40});

            // Установка кодовой страницы
            if ("CP866".equals(encodingName)) {
                out.write(new byte[]{0x1B, 0x74, 0x11});
            } else if ("CP1251".equals(encodingName)) {
                out.write(new byte[]{0x1B, 0x74, 0x13});
            } else {
                out.write(new byte[]{0x1B, 0x74, 0x11});
            }

            // Центрирование
            out.write(new byte[]{0x1B, 0x61, 0x01});

            // Тестовый текст
            String testText = 
                "================\n" +
                "ТЕСТ КИРИЛЛИЦЫ\n" +
                "================\n" +
                "Кодировка: " + encodingName + "\n" +
                "Принтер: АТОЛ BP21\n" +
                "Дата: " + java.time.LocalDate.now() + "\n" +
                "Русский текст: Привет мир!\n" +
                "================\n";

            Charset charset = Charset.forName(encodingName);
            byte[] textBytes = testText.getBytes(charset);
            out.write(textBytes);

            // Обрезка
            out.write(new byte[]{0x1D, 0x56, 0x01});

            return out.toByteArray();
        } catch (Exception e) {
            return new byte[]{};
        }
    }
}