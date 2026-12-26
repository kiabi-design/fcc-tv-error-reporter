package com.tvdiag;

import android.app.Activity;
import android.media.tv.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** По очереди открывает каждый HDMI-вход на 8 секунд и записывает, что произошло. */
public class HdmiTestActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<TvInputInfo> inputs = new ArrayList<>();
    private TvView view;
    private TextView status;
    private int index = -1;
    private String result;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        status = new TextView(this);
        status.setTextSize(22);
        status.setPadding(48, 32, 48, 32);
        status.setBackgroundColor(0xCC000000);
        status.setTextColor(0xFFFFFFFF);
        try {
            view = new TvView(this);
            root.addView(view);
            TvInputManager tv = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
            for (TvInputInfo i : tv.getInputList()) {
                if (i.getType() == TvInputInfo.TYPE_HDMI && i.isPassthroughInput()) inputs.add(i);
            }
        } catch (RuntimeException e) {
            Journal.add(this, "ТЕСТ HDMI", "ошибка: " + e);
        }
        root.addView(status, new FrameLayout.LayoutParams(-2, -2));
        setContentView(root);
        if (inputs.isEmpty()) {
            status.setText("HDMI-входы не найдены или недоступны приложению. Нажмите «Назад».");
            Journal.add(this, "ТЕСТ HDMI", "входы не найдены");
            return;
        }
        view.setCallback(new TvView.TvInputCallback() {
            @Override public void onConnectionFailed(String id) { result = "ОШИБКА: не удалось подключиться"; }
            @Override public void onDisconnected(String id) { result = "ОШИБКА: соединение разорвано"; }
            @Override public void onVideoAvailable(String id) { result = "OK: есть видеосигнал"; }
            @Override public void onVideoUnavailable(String id, int reason) { result = "нет видео, код причины " + reason; }
        });
        next();
    }

    private void next() {
        if (index >= 0) report(inputs.get(index).loadLabel(this) + ": " + result);
        if (++index >= inputs.size()) {
            view.reset();
            report("Тест завершён. Нажмите «Назад».");
            return;
        }
        TvInputInfo i = inputs.get(index);
        result = "нет ответа за 8 секунд";
        report("Проверяю " + i.loadLabel(this));
        try {
            view.reset();
            view.tune(i.getId(), TvContract.buildChannelUriForPassthroughInput(i.getId()));
        } catch (RuntimeException e) {
            result = "ОШИБКА: " + e;
        }
        handler.postDelayed(this::next, 8000);
    }

    private void report(String text) {
        status.setText(text);
        Journal.add(this, "ТЕСТ HDMI", text);
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        if (view != null) view.reset();
        finish();
    }
}
