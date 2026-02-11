package com.example.newproject;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.hardware.usb.*;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;

public class MainActivity extends AppCompatActivity {
    
    private static final String TAG = "MainActivityFull";
    private static final String ACTION_USB_PERMISSION = "com.example.newproject.USB_PERMISSION";
    private static final String PREFS = "label_prefs";
    private static final String KEY_PRESET_INDEX = "preset_index";
    private static final String KEY_PRINTER_MODE = "printer_mode";
    private static final String KEY_GAP_MM = "gap_mm";
    private static final String KEY_ENCODING = "encoding";
    private static final String KEY_FONT = "font";
    private static final String KEY_LAST_BT_ADDRESS = "last_bt_address";
    
    // UI элементы
    private EditText etSearch;
    private View searchContainer;
    private View headerButtonsContainer;
    private Button btnClearSearch;
    private androidx.appcompat.widget.AppCompatButton btnConnect, btnDisconnect;
    private TextView tvPrinterStatus;
    
    // UI Вкладки
    private View tabProducts, tabFavorites, tabHistory, tabSettings;
    private BottomNavigationView bottomNav;
    
    // UI QR Overlay
    private View qrOverlay;
    private View cardFeedback; // Новая кнопка в настройках

    // UI Товары
    private RecyclerView rvProducts, rvCategoryGroups;
    private TextView tvCategoriesTitle;
    
    // UI Настройки
    private Spinner spinnerPrinterEncodingTab, spinnerLabelPresetTab, spinnerPrinterModeTab;
    private androidx.appcompat.widget.AppCompatButton btnDetectPrinterTab, btnTestPrintTab, btnSaveSettingsTab;
    private PrinterSettingsDialog printerSettingsDialog;

    // Данные
    private List<JSONObject> products = new ArrayList<>();
    private List<JSONObject> categoryGroups = new ArrayList<>();
    private Map<String, JSONObject> categoriesMap = new HashMap<>();
    private List<JSONObject> filteredProducts = new ArrayList<>();
    
    // USB / печать
    private UsbManager usbManager;
    private UsbDeviceConnection connection;
    private UsbDevice targetDevice;
    private UsbInterface claimedInterface;
    
    // Вспомогательные объекты
    private SharedPreferences prefs;
    private HistoryManager historyManager;
    private FavoritesManager favoritesManager;
    private ManualProductManager manualProductManager;
    private String currentGroup = null; 
    private List<JSONObject> currentDisplayedGroups = new ArrayList<>(); 

    private PrinterConfig printerConfig;
    private UniversalPrinter universalPrinter;
    private BluetoothHelper bluetoothHelper;
    private boolean printerReady = false;
    
    private ProductAdapter adapter;
    private CategoryGroupAdapter categoryGroupAdapter;
    private ProductAdapter favoritesAdapter;
    private HistoryAdapter historyAdapter;
    
    private Map<String, Integer> localShelfLives = new HashMap<>();

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_USB_PERMISSION.equals(action)) {
                synchronized (this) {
                    UsbDevice device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                    boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
                    if (granted && device != null) {
                        openDevice(device);
                    } else {
                        tvPrinterStatus.setText("Permission denied");
                    }
                }
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                UsbDevice device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (device != null && targetDevice != null && device.getDeviceName().equals(targetDevice.getDeviceName())) {
                    closeConnection();
                }
            }
        }
    };
    
		@Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        // --- НАЧАЛО БЛОКА БЛОКИРОВКИ ПРИЛОЖЕНИЯ ---
        java.util.Calendar expirationDate = java.util.Calendar.getInstance();
        expirationDate.set(2026, java.util.Calendar.MARCH, 1, 0, 0, 0); // 1 Марта 2026

        if (java.util.Calendar.getInstance().after(expirationDate)) {
            new AlertDialog.Builder(this)
                    .setTitle("Время вышло")
                    .setMessage("Тестовая версия приложения закончилась 01.03.2026.")
                    .setCancelable(false) // Пользователь не сможет закрыть диалог кликом мимо
                    .setPositiveButton("Выход", (dialog, which) -> finish())
                    .show();
            return; // Прерываем дальнейший запуск приложения
        }
        // --- КОНЕЦ БЛОКА БЛОКИРОВКИ ПРИЛОЖЕНИЯ ---

        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        historyManager = new HistoryManager(this);
        favoritesManager = new FavoritesManager(this);
        manualProductManager = new ManualProductManager(this);
        
        printerConfig = new PrinterConfig(prefs);
        universalPrinter = new UniversalPrinter(printerConfig);
        bluetoothHelper = new BluetoothHelper(this);
        
        if (!prefs.contains(KEY_ENCODING)) prefs.edit().putString(KEY_ENCODING, "CP1251").apply();
        if (!prefs.contains(KEY_FONT)) prefs.edit().putString(KEY_FONT, "TSS24.BF2").apply();

        // --- Инициализация UI ---
        etSearch = findViewById(R.id.etSearch);
        searchContainer = findViewById(R.id.searchContainer);
        headerButtonsContainer = findViewById(R.id.headerButtonsContainer);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        btnConnect = findViewById(R.id.btnConnect);
        btnDisconnect = findViewById(R.id.btnDisconnect);
        tvPrinterStatus = findViewById(R.id.tvPrinterStatus);

        tabProducts = findViewById(R.id.tabProducts);
        tabFavorites = findViewById(R.id.tabFavorites);
        tabHistory = findViewById(R.id.tabHistory);
        tabSettings = findViewById(R.id.tabSettings);
        bottomNav = findViewById(R.id.bottom_navigation);
        
        // QR Overlay и кнопка
        qrOverlay = findViewById(R.id.qrOverlay);
        cardFeedback = findViewById(R.id.cardFeedback);
        
        qrOverlay.setOnClickListener(v -> hideQrOverlay());
        if(cardFeedback != null) {
            cardFeedback.setOnClickListener(v -> showQrOverlay());
        }

        rvProducts = findViewById(R.id.rvProducts);
        rvCategoryGroups = findViewById(R.id.rvCategoryGroups);
        tvCategoriesTitle = findViewById(R.id.tvCategoriesTitle);

        RecyclerView rvFavoritesTab = findViewById(R.id.rvFavoritesTab);
        androidx.appcompat.widget.AppCompatButton btnTabClearFav = findViewById(R.id.btnTabClearFav);
        
        RecyclerView rvHistoryTab = findViewById(R.id.rvHistoryTab);
        androidx.appcompat.widget.AppCompatButton btnTabClearHistory = findViewById(R.id.btnTabClearHistory);

        spinnerPrinterEncodingTab = findViewById(R.id.spinnerPrinterEncodingTab);
        spinnerLabelPresetTab = findViewById(R.id.spinnerLabelPresetTab);
        spinnerPrinterModeTab = findViewById(R.id.spinnerPrinterModeTab);
        btnDetectPrinterTab = findViewById(R.id.btnDetectPrinterTab);
        btnTestPrintTab = findViewById(R.id.btnTestPrintTab);
        btnSaveSettingsTab = findViewById(R.id.btnSaveSettingsTab);

        // --- Настройка логики ---
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            
            if (id == R.id.nav_add_manual) {
                showAddProductDialog();
                return false; 
            }
            
            if (id == R.id.nav_products) {
                searchContainer.setVisibility(View.VISIBLE);
                headerButtonsContainer.setVisibility(View.VISIBLE);
            } else {
                searchContainer.setVisibility(View.GONE);
                headerButtonsContainer.setVisibility(View.GONE);
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (getCurrentFocus() != null) imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
            }

            if (id == R.id.nav_products) { showTab(tabProducts); return true; }
            else if (id == R.id.nav_favorites) { updateFavoritesTab(); showTab(tabFavorites); return true; }
            else if (id == R.id.nav_history) { updateHistoryTab(); showTab(tabHistory); return true; }
            else if (id == R.id.nav_settings) { setupSettingsTabValues(); showTab(tabSettings); return true; }
            return false;
        });

				rvProducts.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 2));
        adapter = new ProductAdapter(filteredProducts);
        rvProducts.setAdapter(adapter);
        
        rvCategoryGroups.setLayoutManager(new LinearLayoutManager(this));
        categoryGroupAdapter = new CategoryGroupAdapter(new ArrayList<>(), new CategoryGroupAdapter.OnGroupClickListener() {
            @Override public void onGroupClick(String groupName) { handleGroupClick(groupName); }
            @Override public void onSubcategoryClick(String categoryId) { applyFiltersByCategory(categoryId); }
        });
        rvCategoryGroups.setAdapter(categoryGroupAdapter);

				rvFavoritesTab.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 2));
        favoritesAdapter = new ProductAdapter(new ArrayList<>());
        rvFavoritesTab.setAdapter(favoritesAdapter);
        btnTabClearFav.setOnClickListener(v -> {
            favoritesManager.saveFavorites(new ArrayList<>());
            updateFavoritesTab();
            Toast.makeText(this, "Избранное очищено", Toast.LENGTH_SHORT).show();
        });

        rvHistoryTab.setLayoutManager(new LinearLayoutManager(this));
        historyAdapter = new HistoryAdapter(new ArrayList<>());
        rvHistoryTab.setAdapter(historyAdapter);
        btnTabClearHistory.setOnClickListener(v -> {
            historyManager.saveHistory(new ArrayList<>());
            updateHistoryTab();
            Toast.makeText(this, "История очищена", Toast.LENGTH_SHORT).show();
        });

        initSettingsTab();
        loadCategoriesFromAssets();
        loadProductsFromAssets();
        
        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilters(); updateClearSearchVisibility(); }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        btnClearSearch.setOnClickListener(v -> { etSearch.setText(""); applyFilters(); updateClearSearchVisibility(); });
        updateClearSearchVisibility();
        
        btnConnect.setOnClickListener(v -> showConnectionDialog());
        
        btnDisconnect.setOnClickListener(v -> { 
            closeConnection(); 
            if(bluetoothHelper != null) {
                bluetoothHelper.disconnect();
            }
            prefs.edit().remove(KEY_LAST_BT_ADDRESS).apply(); 
            updatePrinterStatus(); 
        });
        
        IntentFilter filter = new IntentFilter(ACTION_USB_PERMISSION);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 34) registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(usbReceiver, filter);
        
        try {
            JSONObject map = historyManager.getLocalShelfMap();
            Iterator<String> keys = map.keys();
            while (keys.hasNext()) { String k = keys.next(); localShelfLives.put(k, map.optInt(k, 0)); }
        } catch (Exception e) {}
        
        applyFilters();
        
        tryAutoConnectBluetooth();
        updatePrinterStatus();
    }

    // --- МЕТОДЫ ДЛЯ АНИМАЦИИ QR ---
    private void showQrOverlay() {
        qrOverlay.setVisibility(View.VISIBLE);
        qrOverlay.setAlpha(0f);
        qrOverlay.setScaleX(0.8f);
        qrOverlay.setScaleY(0.8f);
        
        qrOverlay.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(300)
            .start();
    }
    
    private void hideQrOverlay() {
        qrOverlay.animate()
            .alpha(0f)
            .scaleX(0.8f)
            .scaleY(0.8f)
            .setDuration(200)
            .withEndAction(() -> qrOverlay.setVisibility(View.GONE))
            .start();
    }

    private void tryAutoConnectBluetooth() {
        String lastBtAddress = prefs.getString(KEY_LAST_BT_ADDRESS, null);
        if (lastBtAddress != null && bluetoothHelper != null && bluetoothHelper.isBluetoothEnabled()) {
            
            tvPrinterStatus.setText("Поиск последнего принтера...");
            
            new Thread(() -> {
                try {
                    BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                    BluetoothDevice device = adapter.getRemoteDevice(lastBtAddress);
                    
                    if (device != null) {
                         boolean success = bluetoothHelper.connect(device);
                         runOnUiThread(() -> {
                            if (success) {
                                closeConnection(); 
                                Toast.makeText(this, "Bluetooth подключен автоматически!", Toast.LENGTH_SHORT).show();
                                updatePrinterStatus();
                            } else {
                                tvPrinterStatus.setText("Не удалось подключиться автоматически");
                            }
                         });
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    runOnUiThread(() -> tvPrinterStatus.setText("Ошибка авто-подключения"));
                }
            }).start();
        }
    }

// --- Диалог добавления товара ---
    private void showAddProductDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);

        // Подключаем наш новый красивый макет dialog_manual_input
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_manual_input, null);
        builder.setView(dialogView);

        // Находим наши элементы в макете диалога
        EditText etName = dialogView.findViewById(R.id.etManualName);
        EditText etShelf = dialogView.findViewById(R.id.etManualShelf);
        Spinner spinner = dialogView.findViewById(R.id.spinnerManualTimeUnit);

        // Настраиваем выпадающий список (Часы, Дни, Месяцы)
        String[] units = {"Часы", "Дни", "Месяцы"};
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, units);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(spinnerAdapter);

        builder.setPositiveButton("Сохранить", (dialog, which) -> {
						String name = etName.getText().toString().trim();
            String shelfStr = etShelf.getText().toString().trim();

            if (name.isEmpty() || shelfStr.isEmpty()) {
                Toast.makeText(MainActivity.this, "Заполните все поля", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                int val = Integer.parseInt(shelfStr);
                int unitIndex = spinner.getSelectedItemPosition();

                // ВНИМАНИЕ: Теперь мы не умножаем, а сохраняем тип!
                String unitType = "hours";
                if (unitIndex == 1) {
                    unitType = "days";
                } else if (unitIndex == 2) {
                    unitType = "months";
                }

                // Используем перегруженный метод (или JSON напрямую), чтобы добавить тип времени
                JSONObject newProduct = new JSONObject();
                newProduct.put("id", "manual_" + System.currentTimeMillis());
                newProduct.put("name", name);
                newProduct.put("shelfLifeValue", val); // Сохраняем само значение (например, "3")
                newProduct.put("shelfLifeUnit", unitType); // Сохраняем тип (например, "months")
                
                // Для обратной совместимости со старым кодом, временно оставляем shelfLifeHours = 0
                newProduct.put("shelfLifeHours", 0); 
                
                // Добавляем в историю (предполагаем, что у вас есть метод добавления JSONObject напрямую)
                historyManager.addToHistory(newProduct);
                
                Toast.makeText(MainActivity.this, "Товар добавлен!", Toast.LENGTH_SHORT).show();
                
                // Обновляем списки
                loadProductsFromAssets();
                applyFilters();
                
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "Ошибка сохранения", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Отмена", null);

        // Создаем диалог и делаем его красивым (скругленные углы)
        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_tile);
        }
        dialog.show();
    }
    
    private void checkDeleteProduct(JSONObject product) {
        if (product.optBoolean("isManual", false)) {
            new AlertDialog.Builder(this)
                .setTitle("Удаление товара")
                .setMessage("Вы хотите удалить '" + product.optString("name") + "' из списка?")
                .setPositiveButton("Удалить", (dialog, which) -> {
                    String id = product.optString("id");
                    manualProductManager.deleteProduct(id);
                    Toast.makeText(this, "Товар удален", Toast.LENGTH_SHORT).show();
                    loadProductsFromAssets();
                    applyFilters();
                })
                .setNegativeButton("Отмена", null)
                .show();
        }
    }

    private void showTab(View tabToShow) {
        tabProducts.setVisibility(View.GONE);
        tabFavorites.setVisibility(View.GONE);
        tabHistory.setVisibility(View.GONE);
        tabSettings.setVisibility(View.GONE);
        tabToShow.setVisibility(View.VISIBLE);
    }

    private void updateFavoritesTab() {
        List<JSONObject> favs = favoritesManager.loadFavorites();
        Collections.sort(favs, (o1, o2) -> 
            o1.optString("name", "").compareToIgnoreCase(o2.optString("name", ""))
        );
        favoritesAdapter.updateList(favs);
        adapter.notifyDataSetChanged();
    }

    private void updateHistoryTab() {
        List<JSONObject> hist = historyManager.loadHistory();
        historyAdapter.updateList(hist);
    }
    
    private void showConnectionDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Выберите тип подключения");
        String[] options = {"USB Кабель", "Bluetooth"};
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) {
                if (usbManager == null) return;
                Map<String, UsbDevice> map = usbManager.getDeviceList();
                if (map == null || map.isEmpty()) {
                     Toast.makeText(this, "Нет USB устройств", Toast.LENGTH_SHORT).show();
                     return;
                }
                List<UsbDevice> list = new ArrayList<>(map.values());
                requestPermission(list.get(0));
            } else {
                showBluetoothDevicesDialog();
            }
        });
        builder.show();
    }

    // --- Логика вкладки Настройки ---

    private void initSettingsTab() {
        String[] encodings = new String[]{"CP1251 (Cyrillic)", "CP866 (DOS)", "UTF-8", "GBK", "BIG5"};
        ArrayAdapter<String> encAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, encodings);
        encAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPrinterEncodingTab.setAdapter(encAdapter);

        String[] sizes = new String[]{
            "30 x 20 мм", "40 x 20 мм", "40 x 30 мм", "43 x 25 мм", "50 x 25 мм",
            "50 x 30 мм", "58 x 30 мм", "58 x 40 мм", "58 x 60 мм", "58 x 80 мм"
        };
        ArrayAdapter<String> sizeAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, sizes);
        sizeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLabelPresetTab.setAdapter(sizeAdapter);

        btnDetectPrinterTab.setOnClickListener(v -> {
            if (targetDevice != null) {
                String detected = PrinterDetector.detectPrinterType(targetDevice);
                printerConfig.savePrinterType(detected);
                Toast.makeText(this, "Определено: " + detected, Toast.LENGTH_SHORT).show();
                String recEnc = PrinterDetector.recommendEncoding(detected);
                printerConfig.saveEncoding(recEnc);
                setupSettingsTabValues();
            } else {
                Toast.makeText(this, "Сначала подключите принтер по USB или Bluetooth !", Toast.LENGTH_LONG).show();
            }
        });

        btnSaveSettingsTab.setOnClickListener(v -> {
            String selectedEncString = spinnerPrinterEncodingTab.getSelectedItem().toString();
            String enc = "CP1251";
            if (selectedEncString.contains("866")) enc = "CP866";
            else if (selectedEncString.contains("UTF")) enc = "UTF-8";
            else if (selectedEncString.contains("GBK")) enc = "GBK";
            else if (selectedEncString.contains("1251")) enc = "CP1251";
            printerConfig.saveEncoding(enc);

            prefs.edit().putInt(KEY_PRESET_INDEX, spinnerLabelPresetTab.getSelectedItemPosition()).apply();
            
             String mode = spinnerPrinterModeTab.getSelectedItemPosition() == 0 ? "label" : "receipt";
             prefs.edit().putString(KEY_PRINTER_MODE, mode).apply();

            printerConfig.refresh();
            universalPrinter = new UniversalPrinter(printerConfig);
            
            Toast.makeText(this, "Настройки сохранены!", Toast.LENGTH_SHORT).show();
        });

        btnTestPrintTab.setOnClickListener(v -> testPrint());
    }

    private void setupSettingsTabValues() {
        String currentEnc = printerConfig.getEncoding();
        if (currentEnc.equals("CP866")) spinnerPrinterEncodingTab.setSelection(1);
        else if (currentEnc.equals("UTF-8")) spinnerPrinterEncodingTab.setSelection(2);
        else spinnerPrinterEncodingTab.setSelection(0);

        int savedPresetIndex = prefs.getInt(KEY_PRESET_INDEX, 7);
        spinnerLabelPresetTab.setSelection(savedPresetIndex);
        
        String mode = prefs.getString(KEY_PRINTER_MODE, "label");
        spinnerPrinterModeTab.setSelection(mode.equals("label") ? 0 : 1);
    }
    
    // -------------------------
    // ОСТАЛЬНЫЕ МЕТОДЫ 
    // -------------------------
    private void requestPermission(UsbDevice device) {
        Intent intent = new Intent(ACTION_USB_PERMISSION);
        intent.setPackage(getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, intent, flags);
        usbManager.requestPermission(device, pi);
    }
    
    private void openDevice(UsbDevice device) {
        if (device == null) return;
        UsbInterface foundInterface = null;
        UsbEndpoint endpointOut = null;
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface intf = device.getInterface(i);
            for (int j = 0; j < intf.getEndpointCount(); j++) {
                UsbEndpoint ep = intf.getEndpoint(j);
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) { foundInterface = intf; endpointOut = ep; break; }
            }
            if (foundInterface != null) break;
        }
        if (foundInterface == null) return;
        UsbDeviceConnection conn = usbManager.openDevice(device);
        if (conn == null) return;
        if (!conn.claimInterface(foundInterface, true)) { conn.close(); return; }

        connection = conn;
        claimedInterface = foundInterface;
        targetDevice = device;
        printerReady = true;
        
        if (PrinterConfig.TYPE_AUTO.equals(printerConfig.getPrinterType())) {
            String detectedType = PrinterDetector.detectPrinterType(device);
            if (!PrinterConfig.TYPE_GENERIC.equals(detectedType)) {
                String detectedLanguage = PrinterDetector.recommendLanguage(detectedType);
                String detectedEncoding = PrinterDetector.recommendEncoding(detectedType);
                printerConfig.saveAll(detectedType, detectedLanguage, detectedEncoding);
                universalPrinter = new UniversalPrinter(printerConfig);
            }
        }
        updatePrinterStatus();
    }
    
    private void closeConnection() {
        if (connection != null) {
            try { if (claimedInterface != null) connection.releaseInterface(claimedInterface); } catch (Exception ignored) {}
            try { connection.close(); } catch (Exception ignored) {}
            connection = null;
        }
        claimedInterface = null;
        targetDevice = null;
        printerReady = false;
        updatePrinterStatus();
    }
    
    private void updatePrinterStatus() {
        String status = "Принтер: ";
        if (bluetoothHelper != null && bluetoothHelper.isConnected()) {
            status += bluetoothHelper.getDeviceName() + " (BT) | ";
            btnConnect.setVisibility(View.GONE);
            btnDisconnect.setVisibility(View.VISIBLE);
        } else if (targetDevice != null) {
            status += targetDevice.getDeviceName() + " (USB) | ";
            btnConnect.setVisibility(View.GONE);
            btnDisconnect.setVisibility(View.VISIBLE);
        } else {
            status += "Нет соединения | ";
            if (bottomNav.getSelectedItemId() == R.id.nav_products) {
                btnConnect.setVisibility(View.VISIBLE);
            }
            btnDisconnect.setVisibility(View.GONE);
        }
        status += "Тип: " + PrinterConfig.getPrinterTypeName(printerConfig.getPrinterType());
        tvPrinterStatus.setText(status);
    }

    private void handleGroupClick(String groupName) {
        if (groupName.equals("Ручной ввод")) {
            applyFiltersByCategory("36");
            return;
        }

        if (currentGroup == null) {
            currentGroup = groupName;
            tvCategoriesTitle.setText(groupName);
            currentDisplayedGroups.clear();
            for (JSONObject group : categoryGroups) {
                try {
                    if (group.getString("group").equals(groupName)) {
                        JSONObject backGroup = new JSONObject();
                        backGroup.put("group", "НАЗАД");
                        backGroup.put("subcategories", group.getJSONArray("subcategories"));
                        currentDisplayedGroups.add(backGroup);
                        break;
                    }
                } catch (Exception e) {}
            }
        } else {
            if (groupName.equals("НАЗАД")) {
                showAllGroups();
                return;
            }
            applyFiltersByCategory(groupName);
        }
        categoryGroupAdapter.updateList(currentDisplayedGroups, currentGroup);
    }
    
    private void showAllGroups() {
        currentGroup = null;
        tvCategoriesTitle.setText("КАТЕГОРИИ");
        currentDisplayedGroups.clear();
        currentDisplayedGroups.addAll(categoryGroups);
        categoryGroupAdapter.updateList(currentDisplayedGroups, currentGroup);
    }
    
    private void loadCategoriesFromAssets() {
        try {
            String json = readAssetFile("categories_grouped.json");
            JSONArray arr = new JSONArray(json);
            categoryGroups.clear();
            categoriesMap.clear();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject group = arr.getJSONObject(i);
                categoryGroups.add(group);
                JSONArray subcategories = group.getJSONArray("subcategories");
                for (int j = 0; j < subcategories.length(); j++) {
                    JSONObject cat = subcategories.getJSONObject(j);
                    categoriesMap.put(cat.getString("id"), cat);
                }
            }
            
            JSONObject manualGroup = new JSONObject();
            manualGroup.put("group", "Ручной ввод");
            JSONArray subs = new JSONArray();
            JSONObject sub = new JSONObject();
            sub.put("id", "36");
            sub.put("name", "Своё"); 
            sub.put("slug", "cakes");
            subs.put(sub);
            manualGroup.put("subcategories", subs);
            
            categoryGroups.add(manualGroup);
            categoriesMap.put("36", sub);
            
            showAllGroups();
        } catch (Exception e) {}
    }
    
    private void loadProductsFromAssets() {
        try {
            String json = readAssetFile("products.json");
            JSONArray arr = new JSONArray(json);
            products.clear();
            for (int i = 0; i < arr.length(); i++) products.add(arr.getJSONObject(i));
            products.addAll(manualProductManager.getProducts());
        } catch (Exception e) {}
    }
    
    private String readAssetFile(String name) {
        try {
            AssetManager am = getAssets();
            BufferedReader br = new BufferedReader(new InputStreamReader(am.open(name), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            br.close();
            return sb.toString();
        } catch (Exception e) { return "[]"; }
    }
    
    private void applyFilters() {
        String q = etSearch.getText().toString().trim().toLowerCase();
        filteredProducts.clear();
        for (JSONObject p : products) {
            String name = p.optString("name", "").toLowerCase();
            if (name.contains(q)) filteredProducts.add(p);
        }
        Collections.sort(filteredProducts, (o1, o2) -> 
            o1.optString("name", "").compareToIgnoreCase(o2.optString("name", ""))
        );
        adapter.notifyDataSetChanged();
    }
    
    private void applyFiltersByCategory(String categoryId) {
        String q = etSearch.getText().toString().trim().toLowerCase();
        filteredProducts.clear();
        for (JSONObject p : products) {
            String cat = p.optString("category", "");
            String name = p.optString("name", "").toLowerCase();
            if (String.valueOf(cat).equals(categoryId) && name.contains(q)) filteredProducts.add(p);
        }
        Collections.sort(filteredProducts, (o1, o2) -> 
            o1.optString("name", "").compareToIgnoreCase(o2.optString("name", ""))
        );
        adapter.notifyDataSetChanged();
    }
    
    private void updateClearSearchVisibility() {
        btnClearSearch.setVisibility(etSearch.getText().toString().isEmpty() ? View.GONE : View.VISIBLE);
    }
    
    private void showQuantityDialog(JSONObject product) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Количество");
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(32, 24, 32, 24);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, 0, 0, 16);
        
        for (int i = 2; i <= 10; i++) {
            final int qty = i;
            Button b = new Button(this);
            b.setText(String.valueOf(qty));
            
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                (int) (getResources().getDisplayMetrics().density * 60), 
                (int) (getResources().getDisplayMetrics().density * 60) 
            );
            lp.setMargins(8, 0, 8, 0);
            b.setLayoutParams(lp);
            
            b.setTextSize(20f);
            b.setTextColor(getResources().getColor(android.R.color.white));
            b.setBackgroundResource(R.drawable.rounded_button);
            b.setOnClickListener(v -> preparePrint(product, qty));
            row.addView(b);
        }
        hsv.addView(row);
        
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText("1");
        input.setHint("Введите вручную");
        input.setTextSize(18f);
        input.setPadding(20, 20, 20, 20);
        
        container.addView(hsv);
        container.addView(input);
        builder.setView(container);
        builder.setNegativeButton("Отмена", null);
        builder.setPositiveButton("Печать", (dialog, which) -> {
            try {
                int q = Integer.parseInt(input.getText().toString().trim());
                preparePrint(product, Math.max(1, q));
            } catch (Exception e) {}
        });
        builder.show();
    }
    
    private void preparePrint(JSONObject product, int quantity) {
        String category = product.optString("category", "");
        if ("6".equals(category)) {
            showDatePickerAndPrint(product, quantity);
        } else {
            printProduct(product, quantity, 0);
        }
    }

    private void showDatePickerAndPrint(JSONObject product, int quantity) {
        final Calendar c = Calendar.getInstance();
        int year = c.get(Calendar.YEAR);
        int month = c.get(Calendar.MONTH);
        int day = c.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(this,
            (view, year1, monthOfYear, dayOfMonth) -> {
                Calendar selected = Calendar.getInstance();
                selected.set(year1, monthOfYear, dayOfMonth);
                printProduct(product, quantity, selected.getTimeInMillis());
            }, year, month, day);
            
        datePickerDialog.setTitle("Дата изготовления");
        datePickerDialog.show();
    }

    private void printProduct(JSONObject product, int quantity, long customBaseTimestamp) {
        try {
            printerConfig.refresh(); 
            int presetIndex = prefs.getInt(KEY_PRESET_INDEX, 7);
            int paperWidthMm = 58;
            int paperHeightMm = 40; 
            
            switch (presetIndex) {
                case 0: paperWidthMm = 30; paperHeightMm = 20; break;
                case 1: paperWidthMm = 40; paperHeightMm = 20; break;
                case 2: paperWidthMm = 40; paperHeightMm = 30; break;
                case 3: paperWidthMm = 43; paperHeightMm = 25; break;
                case 4: paperWidthMm = 50; paperHeightMm = 25; break;
                case 5: paperWidthMm = 50; paperHeightMm = 30; break;
                case 6: paperWidthMm = 58; paperHeightMm = 30; break;
                case 7: paperWidthMm = 58; paperHeightMm = 40; break;
                case 8: paperWidthMm = 58; paperHeightMm = 60; break;
                case 9: paperWidthMm = 58; paperHeightMm = 80; break;
            }
            int gapMm = prefs.getInt(KEY_GAP_MM, 2);
            
            JSONObject productForLabel = new JSONObject(product.toString());
            String key = productForLabel.optString("id", "manual:" + productForLabel.optString("name"));
            if (localShelfLives.containsKey(key)) {
                try { productForLabel.put("shelfLifeHours", localShelfLives.get(key)); } catch (Exception e) {}
            }
            
            if (customBaseTimestamp > 0) {
                productForLabel.put("customBaseTimestamp", customBaseTimestamp);
            }

            byte[] printData = universalPrinter.generatePrintData(productForLabel, quantity, paperWidthMm, paperHeightMm, gapMm);
            sendBytesToPrinter(printData);
            
            addToHistory(productForLabel);
            Toast.makeText(this, "Отправлено на печать", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void testPrint() {
        try {
            int presetIndex = prefs.getInt(KEY_PRESET_INDEX, 7);
            int widthMm = 58;
            int heightMm = 40;
            switch (presetIndex) {
                case 0: widthMm = 30; heightMm = 20; break;
                case 1: widthMm = 40; heightMm = 20; break;
                case 2: widthMm = 40; heightMm = 30; break;
                case 3: widthMm = 43; heightMm = 25; break;
                case 4: widthMm = 50; heightMm = 25; break;
                case 5: widthMm = 50; heightMm = 30; break;
                case 6: widthMm = 58; heightMm = 30; break;
                case 7: widthMm = 58; heightMm = 40; break;
                case 8: widthMm = 58; heightMm = 60; break;
                case 9: widthMm = 58; heightMm = 80; break;
            }
            int gapMm = prefs.getInt(KEY_GAP_MM, 2);
            byte[] testData = universalPrinter.generateTestData(widthMm, heightMm, gapMm);
            sendBytesToPrinter(testData);
            Toast.makeText(this, "Тест отправлен", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка теста: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void sendBytesToPrinter(byte[] data) {
        if (bluetoothHelper != null && bluetoothHelper.isConnected()) {
            if (bluetoothHelper.write(data)) return;
        }
        if (printerReady && connection != null && claimedInterface != null) {
            try {
                UsbEndpoint endpointOut = null;
                for (int i = 0; i < claimedInterface.getEndpointCount(); i++) {
                    UsbEndpoint ep = claimedInterface.getEndpoint(i);
                    if (ep.getDirection() == UsbConstants.USB_DIR_OUT) { endpointOut = ep; break; }
                }
                if (endpointOut != null) {
                    connection.bulkTransfer(endpointOut, data, data.length, 5000);
                }
            } catch (Exception e) {}
        } else {
             if (bluetoothHelper == null || !bluetoothHelper.isConnected()) {
                 Toast.makeText(this, "Принтер не подключен", Toast.LENGTH_SHORT).show();
             }
        }
    }

    private void addToHistory(JSONObject product) {
        try {
            JSONObject histItem = new JSONObject();
            histItem.put("key", product.optString("id", "manual:" + product.optString("name")));
            histItem.put("name", product.optString("name"));
            histItem.put("notes", product.optString("notes", ""));
            histItem.put("category", product.optString("category", "")); 
            historyManager.addToHistory(histItem);
        } catch (Exception e) {}
    }
    
		private void showEditShelfDialog(JSONObject product) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        
        // Подключаем наш новый красивый макет
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_time, null);
        b.setView(dialogView);
        
        EditText input = dialogView.findViewById(R.id.etTimeValue);
        Spinner spinner = dialogView.findViewById(R.id.spinnerTimeUnit);
        
        // Настройка выпадающего списка
        String[] units = {"Часы", "Дни", "Месяцы"};
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, units);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(spinnerAdapter);

        // Получаем текущий сохраненный срок
        String key = product.optString("id", "manual:" + product.optString("name"));
        int currentHours = localShelfLives.containsKey(key) ? localShelfLives.get(key) : product.optInt("shelfLifeHours", 0);
        
        // Умная подстановка: если делится на 720 (30 дней) - показываем месяцы, если на 24 - дни
        if (currentHours > 0 && currentHours % 720 == 0) {
            input.setText(String.valueOf(currentHours / 720));
            spinner.setSelection(2); // Месяцы
        } else if (currentHours > 0 && currentHours % 24 == 0) {
            input.setText(String.valueOf(currentHours / 24));
            spinner.setSelection(1); // Дни
        } else {
            input.setText(String.valueOf(currentHours));
            spinner.setSelection(0); // Часы
        }

        b.setNegativeButton("Отмена", null);
        b.setPositiveButton("Сохранить", (dialog, which) -> {
            try {
                int val = Integer.parseInt(input.getText().toString().trim());
                int unitIndex = spinner.getSelectedItemPosition();
                
                int totalHours = val;
                if (unitIndex == 1) { // Выбраны "Дни"
                    totalHours = val * 24;
                } else if (unitIndex == 2) { // Выбраны "Месяцы"
                    totalHours = val * 720; // Считаем месяц как 30 дней
                }

                localShelfLives.put(key, totalHours);
                JSONObject map = historyManager.getLocalShelfMap();
                map.put(key, totalHours);
                historyManager.saveLocalShelfMap(map);
                adapter.notifyDataSetChanged(); // Обновляем список на экране
                
            } catch (Exception e) {
                Toast.makeText(this, "Пожалуйста, введите корректное число", Toast.LENGTH_SHORT).show();
            }
        });
        
        // Создаем диалог и применяем к нему наши скругленные углы (bg_tile)
        AlertDialog dialog = b.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_tile);
        }
        dialog.show();
    }
    
    private void showPrinterSettingsDialog() {
        printerSettingsDialog = new PrinterSettingsDialog(this, printerConfig);
        printerSettingsDialog.setOnSettingsChangedListener(() -> {
            printerConfig.refresh();
            universalPrinter = new UniversalPrinter(printerConfig);
            updatePrinterStatus();
            Toast.makeText(MainActivity.this, "Настройки обновлены", Toast.LENGTH_SHORT).show();
        });
        printerSettingsDialog.show();
    }
    
    private void showBluetoothDevicesDialog() {
        if (bluetoothHelper == null || !bluetoothHelper.isBluetoothEnabled()) {
            Toast.makeText(this, "Включите Bluetooth!", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 31) {
            if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                    android.Manifest.permission.BLUETOOTH_SCAN
                }, 101);
                return;
            }
        }
        Set<android.bluetooth.BluetoothDevice> pairedDevices = bluetoothHelper.getPairedDevices();
        List<android.bluetooth.BluetoothDevice> deviceList = new ArrayList<>(pairedDevices);
        String[] names = new String[deviceList.size()];
        for (int i = 0; i < deviceList.size(); i++) {
            try { names[i] = deviceList.get(i).getName(); } catch (SecurityException e) { names[i] = deviceList.get(i).getAddress(); }
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Bluetooth принтеры");
        builder.setItems(names, (dialog, which) -> {
            new Thread(() -> {
                runOnUiThread(() -> tvPrinterStatus.setText("Подключение..."));
                boolean success = bluetoothHelper.connect(deviceList.get(which));
                runOnUiThread(() -> {
                    if (success) {
                        closeConnection();
                        Toast.makeText(this, "Bluetooth подключен!", Toast.LENGTH_SHORT).show();
                        if (PrinterConfig.TYPE_AUTO.equals(printerConfig.getPrinterType())) {
                             printerConfig.saveAll(PrinterConfig.TYPE_ATOL, PrinterConfig.LANGUAGE_TSC, "CP866"); 
                        }
                        // --- НОВОЕ: Сохраняем успешный адрес ---
                        prefs.edit().putString(KEY_LAST_BT_ADDRESS, deviceList.get(which).getAddress()).apply();
                    } else {
                        Toast.makeText(this, "Ошибка подключения", Toast.LENGTH_SHORT).show();
                    }
                    updatePrinterStatus();
                });
            }).start();
        });
        builder.show();
    }       

    // --- Адаптеры ---
    private class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.VH> {
        private final List<JSONObject> list;
        ProductAdapter(List<JSONObject> list) { this.list = list; }
        void updateList(List<JSONObject> newList) { this.list.clear(); this.list.addAll(newList); notifyDataSetChanged(); }
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product, parent, false);
            return new VH(v);
        }
        @Override public void onBindViewHolder(@NonNull VH holder, int position) {
            JSONObject p = list.get(position);
            holder.bind(p);
            
            holder.itemView.setOnLongClickListener(v -> {
                checkDeleteProduct(p);
                return true;
            });
        }
        @Override public int getItemCount() { return list.size(); }
        
				class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvMeta, tvNotes;
            Button btnEdit; // btnPrint убрали
            ImageButton btnFavorite;
            
            VH(View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvName);
                tvMeta = itemView.findViewById(R.id.tvMeta);
                tvNotes = itemView.findViewById(R.id.tvNotes);
                // Поиск кнопки btnPrint удален
                btnEdit = itemView.findViewById(R.id.btnEdit);
                btnFavorite = itemView.findViewById(R.id.btnFavorite);
            }
            
            void bind(JSONObject p) {
                String name = p.optString("name", "—");
                String catId = p.optString("category", "");
                String catName = categoriesMap.containsKey(catId) ? categoriesMap.get(catId).optString("name", "") : "";
                String key = p.optString("id", "manual:" + name);
                int shelf = localShelfLives.containsKey(key) ? localShelfLives.get(key) : p.optInt("shelfLifeHours", 0);
                tvName.setText(name);
                tvMeta.setText((catName.isEmpty() ? "—" : catName) + " • " + shelf + " ч.");
                
                boolean isFav = favoritesManager.isFavorite(p);
                btnFavorite.setImageResource(isFav ? android.R.drawable.star_big_on : android.R.drawable.star_big_off);
                
                btnFavorite.setOnClickListener(v -> {
                    favoritesManager.toggleFavorite(p);
                    boolean newStatus = favoritesManager.isFavorite(p);
                    btnFavorite.setImageResource(newStatus ? android.R.drawable.star_big_on : android.R.drawable.star_big_off);
                    if (tabFavorites.getVisibility() == View.VISIBLE) updateFavoritesTab();
                });
                
                // --- ИЗМЕНЕНИЕ ЗДЕСЬ ---
                // Печать вызывается по клику на саму карточку товара (itemView)
                itemView.setOnClickListener(v -> showQuantityDialog(p));
                
                btnEdit.setOnClickListener(v -> showEditShelfDialog(p));
            }
        }
    }
    
    private class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HVH> {
        private List<JSONObject> list;
        HistoryAdapter(List<JSONObject> list) { this.list = list; }
        void updateList(List<JSONObject> newList) { this.list = newList; notifyDataSetChanged(); }
        @NonNull @Override public HVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
            return new HVH(v);
        }
        @Override public void onBindViewHolder(@NonNull HVH holder, int position) {
            JSONObject o = list.get(position);
            holder.bind(o);
        }
        @Override public int getItemCount() { return list.size(); }
        
        class HVH extends RecyclerView.ViewHolder {
            TextView tvName, tvNotes;
            androidx.appcompat.widget.AppCompatButton btnPrint; 

            HVH(View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvHistName);
                tvNotes = itemView.findViewById(R.id.tvHistNotes);
                btnPrint = itemView.findViewById(R.id.btnHistPrint);
            }
            void bind(JSONObject o) {
                tvName.setText(o.optString("name", "—"));
                String notes = o.optString("notes", "");
                if (tvNotes != null) {
                    tvNotes.setText(notes.equals("-") ? "" : notes);
                    tvNotes.setVisibility(notes.isEmpty() ? View.GONE : View.VISIBLE);
                }

                btnPrint.setOnClickListener(v -> {
                    try {
                        JSONObject p = new JSONObject();
                        p.put("id", o.optString("key", "manual:" + o.optString("name")));
                        p.put("name", o.optString("name"));
                        p.put("shelfLifeHours", localShelfLives.containsKey(o.optString("key")) ? localShelfLives.get(o.optString("key")) : 0);
                        p.put("originalText", "");
                        p.put("category", o.optString("category", "")); 
                        p.put("notes", notes);
                        
                        showQuantityDialog(p);
                    } catch (Exception e) {}
                });
            }
        }
    }
}