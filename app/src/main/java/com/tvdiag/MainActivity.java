package com.tvdiag;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    private final ReportServer server = new ReportServer();
    private TextView output;
    private volatile String tests = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setPadding(48, 27, 48, 27);
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);

        button(menu, "1. Включить мониторинг", () -> {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (RuntimeException e) {
                output.setText("Меню спец. возможностей скрыто. Включите через adb (см. README).");
            }
        });
        button(menu, "2. Запустить автотесты", () -> {
            output.setText("Идут тесты…");
            new Thread(() -> {
                tests = Tests.run(this);
                Journal.add(this, "АВТОТЕСТ", "\n" + tests);
                runOnUiThread(() -> output.setText(tests));
            }).start();
        });
        button(menu, "3. Тест HDMI-входов", () -> startActivity(new Intent(this, HdmiTestActivity.class)));
        button(menu, "4. Показать журнал", () -> {
            String log = Journal.read(this);
            output.setText(log.length() > 8000 ? log.substring(log.length() - 8000) : log);
        });
        button(menu, "5. Отчёт на телефон", () -> {
            try {
                String url = server.start(() -> tests + "\n=== ЖУРНАЛ ===\n" + Journal.read(this));
                output.setText("Откройте в браузере телефона (та же Wi-Fi сеть):\n\n" + url
                        + "\n\nАдрес работает, пока открыт этот экран.");
            } catch (Exception e) {
                output.setText("Не удалось запустить: " + e);
            }
        });
        button(menu, "6. Очистить журнал", () -> {
            Journal.clear(this);
            output.setText("Журнал очищен");
        });

        output = new TextView(this);
        output.setTextSize(16);
        output.setText("Начните с пункта 1, затем пользуйтесь телевизором как обычно.");
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(true);
        scroll.setPadding(32, 0, 0, 0);
        scroll.addView(output);

        root.addView(menu, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(scroll, new LinearLayout.LayoutParams(0, -1, 2));
        setContentView(root);
    }

    private void button(LinearLayout menu, String title, Runnable action) {
        Button b = new Button(this);
        b.setText(title);
        b.setOnClickListener(v -> action.run());
        menu.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }

    @Override protected void onPause() {
        super.onPause();
        server.stop();
    }
}
