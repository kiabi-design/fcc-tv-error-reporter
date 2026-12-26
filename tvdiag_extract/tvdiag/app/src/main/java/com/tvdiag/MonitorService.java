package com.tvdiag;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MonitorService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String lastWindow = "";
    private boolean started;
    private volatile Process logcat;

    private TvInputManager tv;
    private DisplayManager displays;
    private ConnectivityManager net;

    private final TvInputManager.TvInputCallback tvCallback = new TvInputManager.TvInputCallback() {
        @Override public void onInputStateChanged(String id, int state) {
            log("HDMI/ВХОД", id + " -> " + Tests.inputState(state));
        }
        @Override public void onInputAdded(String id) { log("HDMI/ВХОД", "добавлен " + id); }
        @Override public void onInputRemoved(String id) { log("HDMI/ВХОД", "удалён " + id); }
    };

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { log("ЭКРАН", "подключён дисплей " + id); }
        @Override public void onDisplayRemoved(int id) { log("ЭКРАН", "отключён дисплей " + id); }
        @Override public void onDisplayChanged(int id) { log("ЭКРАН", "изменился режим дисплея " + id); }
    };

    private final ConnectivityManager.NetworkCallback netCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) { log("СЕТЬ", "подключена " + n); }
        @Override public void onLost(Network n) { log("СЕТЬ", "потеряна " + n); }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (AudioManager.ACTION_HDMI_AUDIO_PLUG.equals(a)) {
                int s = i.getIntExtra(AudioManager.EXTRA_AUDIO_PLUG_STATE, -1);
                log("HDMI/ЗВУК", (s == 1 ? "подключён" : "отключён") + ", каналов: "
                        + i.getIntExtra(AudioManager.EXTRA_MAX_CHANNEL_COUNT, 0));
            } else {
                log("СИСТЕМА", a);
            }
        }
    };

    @Override protected void onServiceConnected() {
        if (started) return;
        started = true;
        log("СЛУЖБА", "мониторинг включён");

        tv = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tv != null) tv.registerCallback(tvCallback, handler);
        displays = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        displays.registerDisplayListener(displayListener, handler);
        net = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        try {
            net.registerNetworkCallback(new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), netCallback);
        } catch (RuntimeException ex) {
            log("СЛУЖБА", "сеть: " + ex);
        }

        IntentFilter f = new IntentFilter();
        f.addAction(AudioManager.ACTION_HDMI_AUDIO_PLUG);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(receiver, f);

        if (checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED) {
            new Thread(this::readErrors).start();
        } else {
            log("СЛУЖБА", "READ_LOGS не выдан: ошибки других приложений из logcat недоступны");
        }
    }

    /** Читает ошибки из системного лога, не больше 60 строк в минуту. */
    private void readErrors() {
        try {
            logcat = new ProcessBuilder("logcat", "-v", "brief", "-T", "1", "*:E").start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(logcat.getInputStream()))) {
                String line;
                long minute = 0;
                int count = 0;
                while ((line = r.readLine()) != null) {
                    long now = System.currentTimeMillis() / 60000;
                    if (now != minute) { minute = now; count = 0; }
                    if (++count <= 60) log("ОШИБКА", line);
                }
            }
        } catch (Exception e) {
            log("СЛУЖБА", "logcat: " + e);
        }
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        // Печатные символы не пишем, чтобы в журнал не попали пароли и PIN.
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && !e.isPrintingKey()) {
            log("КНОПКА", KeyEvent.keyCodeToString(e.getKeyCode()) + " (scan " + e.getScanCode() + ")");
        }
        return false; // кнопка работает как обычно
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        String pkg = String.valueOf(e.getPackageName());
        String window = pkg + " / " + e.getClassName();
        if (window.equals(lastWindow)) return;
        lastWindow = window;
        log("ОКНО", window);
        if ("android".equals(pkg)) {
            String text = String.valueOf(e.getText());
            if (window.contains("Error") || window.contains("NotResponding") || window.contains("AlertDialog")) {
                log("СИСТЕМНОЕ ОКНО", text);
            }
        }
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        if (started) {
            if (tv != null) tv.unregisterCallback(tvCallback);
            displays.unregisterDisplayListener(displayListener);
            try { net.unregisterNetworkCallback(netCallback); } catch (RuntimeException ignored) { }
            unregisterReceiver(receiver);
            if (logcat != null) logcat.destroy();
            log("СЛУЖБА", "мониторинг выключен");
        }
        super.onDestroy();
    }

    private void log(String tag, String text) { Journal.add(this, tag, text); }
}
