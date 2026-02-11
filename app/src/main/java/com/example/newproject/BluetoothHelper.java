package com.example.newproject;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

public class BluetoothHelper {
    // Стандартный UUID для принтеров (SPP)
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket socket;
    private OutputStream outputStream;
    private BluetoothDevice connectedDevice;
    private Context context;

    public BluetoothHelper(Context context) {
        this.context = context;
        this.bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
    }

    public boolean isBluetoothEnabled() {
        return bluetoothAdapter != null && bluetoothAdapter.isEnabled();
    }

    public Set<BluetoothDevice> getPairedDevices() {
        if (bluetoothAdapter == null) return null;
        // Проверка разрешений для Android 12+
        if (Build.VERSION.SDK_INT >= 31) {
            if (context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return null;
            }
        }
        return bluetoothAdapter.getBondedDevices();
    }

    public boolean connect(BluetoothDevice device) {
        if (bluetoothAdapter == null || device == null) return false;
        
        // Разрешения для Android 12+
        if (Build.VERSION.SDK_INT >= 31) {
            if (context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }

        // Если уже подключены к этому же устройству — ничего не делаем, возвращаем успех
        if (socket != null && socket.isConnected() && connectedDevice != null && connectedDevice.getAddress().equals(device.getAddress())) {
            return true;
        }

        // Если было подключение к другому — закрываем
        disconnect();

        boolean success = false;

        // --- ПОПЫТКА 1: Стандартное (Secure) подключение ---
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
            socket.connect();
            success = true;
        } catch (IOException e) {
            Log.e("BluetoothHelper", "Secure connect failed: " + e.getMessage());
            // Если не вышло — закрываем и пробуем второй способ
            try {
                if (socket != null) socket.close();
            } catch (Exception ignored) {}
        }

        // --- ПОПЫТКА 2: Незащищенное (Insecure) подключение ---
        // Срабатывает, если устройство не может договориться о шифровании
        if (!success) {
            try {
                Log.d("BluetoothHelper", "Trying Insecure connection...");
                socket = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID);
                socket.connect();
                success = true;
            } catch (IOException e2) {
                Log.e("BluetoothHelper", "Insecure connect failed too: " + e2.getMessage());
                try {
                    if (socket != null) socket.close();
                } catch (Exception ignored) {}
                return false; // Всё пропало, оба способа не сработали
            }
        }

        // Если мы здесь, значит socket.connect() прошел успешно
        try {
            outputStream = socket.getOutputStream();
            connectedDevice = device;
            return true;
        } catch (IOException e) {
            disconnect();
            return false;
        }
    }

    public boolean write(byte[] data) {
        if (socket == null || !socket.isConnected() || outputStream == null) return false;
        try {
            outputStream.write(data);
            outputStream.flush();
            return true;
        } catch (IOException e) {
            // Если отправка не удалась — считаем, что соединение разорвано
            disconnect();
            return false;
        }
    }

    public void disconnect() {
        try {
            if (outputStream != null) outputStream.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        socket = null;
        outputStream = null;
        connectedDevice = null;
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected();
    }

    public String getDeviceName() {
        if (connectedDevice != null) {
            if (Build.VERSION.SDK_INT >= 31) {
                if (context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                    return connectedDevice.getName();
                }
            } else {
                return connectedDevice.getName();
            }
        }
        return "Unknown";
    }
}