package com.example.newproject;

import android.app.AlertDialog;
import android.content.Context;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;

import java.util.HashMap;

public class PrinterSettingsDialog {
    private static final String TAG = "PrinterSettingsDialog";
    
    private Context context;
    private PrinterConfig config;
    private OnSettingsChangedListener listener;
    
    public interface OnSettingsChangedListener {
        void onSettingsChanged();
    }
    
    public PrinterSettingsDialog(Context context, PrinterConfig config) {
        this.context = context;
        this.config = config;
    }
    
    public void setOnSettingsChangedListener(OnSettingsChangedListener listener) {
        this.listener = listener;
    }
    
    public void show() {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Настройки принтера");
        
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_printer_settings, null);
        builder.setView(view);
        
        // Находим элементы
        final Spinner spinnerType = view.findViewById(R.id.spinnerPrinterType);
        final Spinner spinnerLanguage = view.findViewById(R.id.spinnerPrinterLanguage);
        final Spinner spinnerEncoding = view.findViewById(R.id.spinnerPrinterEncoding);
        TextView tvAutoDetect = view.findViewById(R.id.tvAutoDetect);
        Button btnDetect = view.findViewById(R.id.btnDetectPrinter);
        Button btnSave = view.findViewById(R.id.btnSavePrinterSettings);
        Button btnCancel = view.findViewById(R.id.btnCancelPrinterSettings);
        
        // Настраиваем адаптеры
        ArrayAdapter<CharSequence> typeAdapter = ArrayAdapter.createFromResource(
            context, R.array.printer_types, android.R.layout.simple_spinner_item);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(typeAdapter);
        
        ArrayAdapter<CharSequence> languageAdapter = ArrayAdapter.createFromResource(
            context, R.array.printer_languages, android.R.layout.simple_spinner_item);
        languageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLanguage.setAdapter(languageAdapter);
        
        ArrayAdapter<CharSequence> encodingAdapter = ArrayAdapter.createFromResource(
            context, R.array.encodings, android.R.layout.simple_spinner_item);
        encodingAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerEncoding.setAdapter(encodingAdapter);
        
        // Загружаем текущие настройки и устанавливаем в спиннеры
        updateSpinnersFromConfig(spinnerType, spinnerLanguage, spinnerEncoding, tvAutoDetect);
        
        // Создаем слушатель для спиннера типа принтера
        AdapterView.OnItemSelectedListener typeListener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedType = parent.getItemAtPosition(position).toString();
                
                // Автоматически обновляем язык и кодировку при смене типа
                String recommendedLanguage = PrinterDetector.recommendLanguage(selectedType);
                String recommendedEncoding = PrinterDetector.recommendEncoding(selectedType);
                
                // Временно отключаем слушатели
                AdapterView.OnItemSelectedListener languageListener = spinnerLanguage.getOnItemSelectedListener();
                AdapterView.OnItemSelectedListener encodingListener = spinnerEncoding.getOnItemSelectedListener();
                spinnerLanguage.setOnItemSelectedListener(null);
                spinnerEncoding.setOnItemSelectedListener(null);
                
                // Устанавливаем рекомендованные значения
                setSpinnerToValue(spinnerLanguage, recommendedLanguage);
                setSpinnerToValue(spinnerEncoding, recommendedEncoding);
                
                // Восстанавливаем слушатели
                spinnerLanguage.setOnItemSelectedListener(languageListener);
                spinnerEncoding.setOnItemSelectedListener(encodingListener);
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        
        // Устанавливаем слушатель для спиннера типа
        spinnerType.setOnItemSelectedListener(typeListener);
        
        // Кнопка определения принтера (ИСПРАВЛЕНО)
        btnDetect.setOnClickListener(v -> {
            // Получаем UsbManager напрямую
            UsbManager usbManager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
            HashMap<String, UsbDevice> deviceList = usbManager.getDeviceList();
            
            if (deviceList != null && !deviceList.isEmpty()) {
                // Берем первое найденное USB устройство
                UsbDevice device = deviceList.values().iterator().next();
                
                String detectedType = PrinterDetector.detectPrinterType(device);
                String detectedLanguage = PrinterDetector.recommendLanguage(detectedType);
                String detectedEncoding = PrinterDetector.recommendEncoding(detectedType);
                
                // Временно отключаем слушатель
                spinnerType.setOnItemSelectedListener(null);
                
                // Устанавливаем значения
                setSpinnerToValue(spinnerType, detectedType);
                setSpinnerToValue(spinnerLanguage, detectedLanguage);
                setSpinnerToValue(spinnerEncoding, detectedEncoding);
                
                // Восстанавливаем слушатель
                spinnerType.setOnItemSelectedListener(typeListener);
                
                tvAutoDetect.setText("Определен: " + PrinterConfig.getPrinterTypeName(detectedType));
                Toast.makeText(context, "Принтер определен: " + PrinterConfig.getPrinterTypeName(detectedType), Toast.LENGTH_SHORT).show();
            } else {
                tvAutoDetect.setText("Принтер не найден");
                Toast.makeText(context, "USB устройства не найдены", Toast.LENGTH_SHORT).show();
            }
        });
        
        AlertDialog dialog = builder.create();
        
        btnSave.setOnClickListener(v -> {
            String selectedType = spinnerType.getSelectedItem().toString();
            String selectedLanguage = spinnerLanguage.getSelectedItem().toString();
            String selectedEncoding = spinnerEncoding.getSelectedItem().toString();
            
            // Сохраняем все настройки
            config.saveAll(selectedType, selectedLanguage, selectedEncoding);
            
            tvAutoDetect.setText("Текущий тип: " + PrinterConfig.getPrinterTypeName(selectedType));
            Toast.makeText(context, "Настройки сохранены", Toast.LENGTH_SHORT).show();
            
            if (listener != null) {
                listener.onSettingsChanged();
            }
            dialog.dismiss();
        });
        
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        
        dialog.show();
    }
    
    private void updateSpinnersFromConfig(Spinner spinnerType, Spinner spinnerLanguage, 
                                         Spinner spinnerEncoding, TextView tvAutoDetect) {
        config.refresh();
        
        String currentType = config.getPrinterType();
        String currentLanguage = config.getPrinterLanguage();
        String currentEncoding = config.getEncoding();
        
        AdapterView.OnItemSelectedListener typeListener = spinnerType.getOnItemSelectedListener();
        spinnerType.setOnItemSelectedListener(null);
        
        setSpinnerToValue(spinnerType, currentType);
        setSpinnerToValue(spinnerLanguage, currentLanguage);
        setSpinnerToValue(spinnerEncoding, currentEncoding);
        
        if (typeListener != null) {
            spinnerType.setOnItemSelectedListener(typeListener);
        }
        
        tvAutoDetect.setText("Текущий тип: " + PrinterConfig.getPrinterTypeName(currentType));
    }
    
    private void setSpinnerToValue(Spinner spinner, String value) {
        if (spinner == null || value == null) return;
        
        ArrayAdapter adapter = (ArrayAdapter) spinner.getAdapter();
        if (adapter == null) return;
        
        String targetValue = value.trim();
        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItem(i).toString().trim().equalsIgnoreCase(targetValue)) {
                spinner.setSelection(i, false);
                return;
            }
        }
        if (adapter.getCount() > 0) spinner.setSelection(0, false);
    }
}