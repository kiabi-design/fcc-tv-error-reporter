package com.tvdiag;

import android.app.ActivityManager;
import android.content.Context;
import android.media.*;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.*;
import android.os.*;
import android.view.Display;
import android.view.WindowManager;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;

/** Автотесты. Вызывать не из главного потока (есть проверка сети). */
final class Tests {
    interface Check { String run() throws Exception; }

    static String run(Context c) {
        StringBuilder sb = new StringBuilder("=== ОТЧЁТ АВТОТЕСТОВ ===\n");
        add(sb, "Устройство", () -> Build.MANUFACTURER + " " + Build.MODEL + ", Android "
                + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + "), прошивка " + Build.DISPLAY);
        add(sb, "Работает без перезагрузки", () -> (SystemClock.elapsedRealtime() / 3600000) + " ч");
        add(sb, "Память", () -> {
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
            return "свободно " + mb(m.availMem) + " из " + mb(m.totalMem)
                    + (m.lowMemory ? " — ПРОБЛЕМА: мало памяти" : " — OK");
        });
        add(sb, "Накопитель", () -> {
            StatFs s = new StatFs(Environment.getDataDirectory().getPath());
            return "свободно " + mb(s.getAvailableBytes()) + " из " + mb(s.getTotalBytes())
                    + (s.getAvailableBytes() < s.getTotalBytes() / 10 ? " — ПРОБЛЕМА: меньше 10%" : " — OK");
        });
        add(sb, "Сеть", () -> {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkCapabilities n = cm.getNetworkCapabilities(cm.getActiveNetwork());
            if (n == null) return "ПРОБЛЕМА: нет подключения";
            if (n.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
            if (n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
            return "другое подключение";
        });
        add(sb, "Интернет", () -> {
            long t = System.currentTimeMillis();
            HttpURLConnection h = (HttpURLConnection)
                    new URL("https://connectivitycheck.gstatic.com/generate_204").openConnection();
            h.setConnectTimeout(5000);
            h.setReadTimeout(5000);
            int code = h.getResponseCode();
            h.disconnect();
            return (code == 204 ? "OK" : "ПРОБЛЕМА: код " + code) + ", " + (System.currentTimeMillis() - t) + " мс";
        });
        add(sb, "Экран", () -> {
            Display d = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
            StringBuilder r = new StringBuilder();
            for (Display.Mode m : d.getSupportedModes()) {
                r.append("\n  ").append(m.getPhysicalWidth()).append('x').append(m.getPhysicalHeight())
                        .append(" @ ").append(Math.round(m.getRefreshRate())).append(" Гц");
            }
            if (Build.VERSION.SDK_INT >= 24 && d.getHdrCapabilities() != null) {
                r.append("\n  HDR типы: ").append(Arrays.toString(d.getHdrCapabilities().getSupportedHdrTypes()))
                        .append(" (1=DolbyVision 2=HDR10 3=HLG 4=HDR10+)");
            }
            return r.toString();
        });
        add(sb, "Аудиовыходы", () -> {
            AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            StringBuilder r = new StringBuilder();
            for (AudioDeviceInfo d : a.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                r.append("\n  ").append(d.getProductName()).append(", тип ").append(d.getType());
            }
            return r.toString();
        });
        add(sb, "Видеодекодеры", () -> {
            StringBuilder r = new StringBuilder();
            String[][] formats = {{"H.264", "video/avc"}, {"H.265", "video/hevc"},
                    {"VP9", "video/x-vnd.on2.vp9"}, {"AV1", "video/av01"}};
            for (String[] f : formats) {
                boolean found = false;
                for (MediaCodecInfo i : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                    if (i.isEncoder()) continue;
                    for (String type : i.getSupportedTypes()) found |= type.equalsIgnoreCase(f[1]);
                }
                r.append("\n  ").append(f[0]).append(found ? ": есть" : ": нет");
            }
            return r.toString();
        });
        add(sb, "ТВ-входы", () -> {
            TvInputManager tv = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
            if (tv == null) return "недоступны на этом устройстве";
            StringBuilder r = new StringBuilder();
            for (TvInputInfo i : tv.getInputList()) {
                r.append("\n  ").append(i.loadLabel(c)).append(i.getType() == TvInputInfo.TYPE_HDMI ? " [HDMI]" : "")
                        .append(": ").append(inputState(tv.getInputState(i.getId())));
            }
            return r.length() == 0 ? "список пуст" : r.toString();
        });
        return sb.toString();
    }

    static String inputState(int s) {
        if (s == TvInputManager.INPUT_STATE_CONNECTED) return "подключён";
        if (s == TvInputManager.INPUT_STATE_CONNECTED_STANDBY) return "подключён, в ожидании";
        if (s == TvInputManager.INPUT_STATE_DISCONNECTED) return "не подключён";
        return "состояние " + s;
    }

    private static void add(StringBuilder sb, String name, Check check) {
        try {
            sb.append(name).append(": ").append(check.run()).append('\n');
        } catch (Exception e) {
            sb.append(name).append(": ОШИБКА ").append(e).append('\n');
        }
    }

    private static String mb(long bytes) { return (bytes / 1048576) + " МБ"; }
}
