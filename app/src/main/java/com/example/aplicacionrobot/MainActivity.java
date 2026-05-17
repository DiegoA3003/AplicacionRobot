package com.example.aplicacionrobot;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    // UI Elements
    private WebView webView;
    private TextView tvStatus;
    private Button btnConnect, btnForward, btnBack, btnLeft, btnRight, btnStop, btnPumpOn, btnPumpOff;

    // Bluetooth Variables
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket bluetoothSocket = null;
    private OutputStream outputStream = null;
    private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"); // Standard Serial Port Service ID
    private boolean isConnected = false;

    private static final int PERMISSION_REQUEST_CODE = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize UI
        webView = findViewById(R.id.webView);
        tvStatus = findViewById(R.id.tvStatus);
        btnConnect = findViewById(R.id.btnConnect);
        btnForward = findViewById(R.id.btnForward);
        btnBack = findViewById(R.id.btnBack);
        btnLeft = findViewById(R.id.btnLeft);
        btnRight = findViewById(R.id.btnRight);
        btnStop = findViewById(R.id.btnStop);
        btnPumpOn = findViewById(R.id.btnPumpOn);
        btnPumpOff = findViewById(R.id.btnPumpOff);

        // Setup WebView for ESP32-CAM Stream
        setupWebView();

        // Setup Bluetooth
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        btnConnect.setOnClickListener(v -> checkPermissionsAndShowDeviceList());

        // Control Buttons Listeners
        btnForward.setOnClickListener(v -> sendBluetoothCommand("F"));
        btnBack.setOnClickListener(v -> sendBluetoothCommand("B"));
        btnLeft.setOnClickListener(v -> sendBluetoothCommand("L"));
        btnRight.setOnClickListener(v -> sendBluetoothCommand("R"));
        btnStop.setOnClickListener(v -> sendBluetoothCommand("S"));
        btnPumpOn.setOnClickListener(v -> sendBluetoothCommand("W"));
        btnPumpOff.setOnClickListener(v -> sendBluetoothCommand("X"));
    }

    private void setupWebView() {
        WebSettings webSettings = webView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setLoadWithOverviewMode(true);
        webSettings.setUseWideViewPort(true);
        webView.setWebViewClient(new WebViewClient());
        // URL de la ESP32-CAM
        webView.loadUrl("http://192.168.4.1/stream");
    }

    private void checkPermissionsAndShowDeviceList() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, PERMISSION_REQUEST_CODE);
                return;
            }
        } else {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, PERMISSION_REQUEST_CODE);
                return;
            }
        }
        showPairedDevicesDialog();
    }

    private void showPairedDevicesDialog() {
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth no disponible", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Por favor active el Bluetooth", Toast.LENGTH_SHORT).show();
            return;
        }

        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();
        ArrayList<String> deviceNames = new ArrayList<>();
        ArrayList<BluetoothDevice> devices = new ArrayList<>();

        if (pairedDevices.size() > 0) {
            for (BluetoothDevice device : pairedDevices) {
                deviceNames.add(device.getName() + "\n" + device.getAddress());
                devices.add(device);
            }
        } else {
            Toast.makeText(this, "No hay dispositivos emparejados", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Selecciona el HC-05");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, deviceNames);
        builder.setAdapter(adapter, (dialog, which) -> {
            BluetoothDevice selectedDevice = devices.get(which);
            connectToDevice(selectedDevice);
        });
        builder.show();
    }

    private void connectToDevice(BluetoothDevice device) {
        new Thread(() -> {
            try {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    return;
                }
                bluetoothSocket = device.createRfcommSocketToServiceRecord(MY_UUID);
                bluetoothSocket.connect();
                outputStream = bluetoothSocket.getOutputStream();
                isConnected = true;

                runOnUiThread(() -> {
                    tvStatus.setText("Estado: Conectado a " + device.getName());
                    tvStatus.setTextColor(Color.GREEN);
                    Toast.makeText(MainActivity.this, "Conectado exitosamente", Toast.LENGTH_SHORT).show();
                });

            } catch (IOException e) {
                isConnected = false;
                runOnUiThread(() -> {
                    tvStatus.setText("Estado: Error de conexión");
                    tvStatus.setTextColor(Color.RED);
                    Toast.makeText(MainActivity.this, "Error al conectar", Toast.LENGTH_SHORT).show();
                });
                try {
                    if (bluetoothSocket != null) bluetoothSocket.close();
                } catch (IOException ignored) {}
            }
        }).start();
    }

    private void sendBluetoothCommand(String command) {
        if (isConnected && outputStream != null) {
            try {
                outputStream.write(command.getBytes());
            } catch (IOException e) {
                Toast.makeText(this, "Error al enviar comando", Toast.LENGTH_SHORT).show();
                isConnected = false;
                tvStatus.setText("Estado: Desconectado");
                tvStatus.setTextColor(Color.RED);
            }
        } else {
            Toast.makeText(this, "No conectado al Bluetooth", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (bluetoothSocket != null) bluetoothSocket.close();
        } catch (IOException ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                showPairedDevicesDialog();
            } else {
                Toast.makeText(this, "Permisos necesarios para Bluetooth", Toast.LENGTH_SHORT).show();
            }
        }
    }
}