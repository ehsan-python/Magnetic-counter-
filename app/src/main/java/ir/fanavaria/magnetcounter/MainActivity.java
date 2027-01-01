package ir.fanavaria.magnetcounter;

import android.app.Activity;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.*;

import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener {
    private SensorManager manager;
    private Sensor magnetic;
    private TextView countView, fieldView, statusView, thresholdView;
    private SeekBar thresholdBar;
    private int count = 0;
    private float baseline = -1f;
    private float threshold = 35f;
    private boolean armed = true;
    private long lastCountTime = 0;
    private final float releaseRatio = 0.35f;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        manager = (SensorManager)getSystemService(SENSOR_SERVICE);
        magnetic = manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        buildUi();
        if (magnetic == null) {
            statusView.setText("این گوشی سنسور مغناطیس‌سنج ندارد.");
        } else {
            statusView.setText("سنسور آماده است؛ چند ثانیه گوشی را دور از آهنربا نگه دار.");
        }
    }

    private TextView label(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setGravity(Gravity.CENTER);
        t.setTextColor(0xFF172554);
        return t;
    }

    private void buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(24, 35, 24, 24);
        page.setBackgroundColor(0xFFF1F5F9);

        TextView title = label("شمارنده نزدیک‌شدن آهنربا", 23);
        title.setTypeface(null, Typeface.BOLD);
        page.addView(title);

        countView = label("۰", 64);
        countView.setTypeface(null, Typeface.BOLD);
        page.addView(countView);

        page.addView(label("تعداد نزدیک‌شدن‌ها", 18));
        fieldView = label("میدان مغناطیسی: -- µT", 17);
        page.addView(fieldView);

        thresholdView = label("حساسیت: 35 µT", 16);
        page.addView(thresholdView);

        thresholdBar = new SeekBar(this);
        thresholdBar.setMax(150);
        thresholdBar.setProgress(35);
        page.addView(thresholdBar);
        thresholdBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                threshold = Math.max(5, p);
                thresholdView.setText(String.format(Locale.US, "حساسیت: %.0f µT", threshold));
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });

        Button reset = new Button(this);
        reset.setText("صفر کردن شمارنده");
        page.addView(reset);
        reset.setOnClickListener(v -> { count = 0; updateCount(); baseline = -1f; armed = true; });

        statusView = label("در حال آماده‌سازی...", 15);
        page.addView(statusView);

        TextView note = label("برای شمارش: آهنربا را نزدیک کن و دوباره دور کن. هر چرخه یک‌بار شمرده می‌شود.", 14);
        page.addView(note);
        setContentView(page);
    }

    private void updateCount() {
        countView.setText(String.format(Locale.US, "%d", count));
    }

    @Override public void onResume() {
        super.onResume();
        if (magnetic != null) manager.registerListener(this, magnetic, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override public void onPause() {
        super.onPause();
        manager.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float x=e.values[0], y=e.values[1], z=e.values[2];
        float magnitude=(float)Math.sqrt(x*x+y*y+z*z);
        fieldView.setText(String.format(Locale.US, "میدان مغناطیسی: %.1f µT", magnitude));

        if (baseline < 0) {
            baseline = magnitude;
            return;
        }

        float delta = Math.abs(magnitude - baseline);
        long now = System.currentTimeMillis();

        if (armed && delta >= threshold && now-lastCountTime > 700) {
            count++;
            updateCount();
            armed = false;
            lastCountTime = now;
            statusView.setText("آهنربا تشخیص داده شد؛ برای شمارش بعدی آن را دور کن.");
        } else if (!armed && delta <= threshold * releaseRatio) {
            armed = true;
            statusView.setText("آماده شمارش نزدیک‌شدن بعدی.");
            // Slowly compensate for small environmental drift while magnet is away.
            baseline = baseline * 0.98f + magnitude * 0.02f;
        } else if (armed) {
            baseline = baseline * 0.999f + magnitude * 0.001f;
        }
    }

    @Override public void onAccuracyChanged(Sensor s, int accuracy) {}
}
