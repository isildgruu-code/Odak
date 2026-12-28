package com.odak.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Spinner subject;
    private TextView time, today, social;
    private Button toggle, usage, overlay;
    private int ticks;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad * 2, pad, pad);

        text(page, 30).setText("Odak");
        usage = button(page);
        usage.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        overlay = button(page);
        overlay.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()))));

        subject = new Spinner(this);
        subject.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Store.SUBJECTS));
        page.addView(subject);
        time = text(page, 48);
        time.setGravity(Gravity.CENTER);
        toggle = button(page);
        toggle.setOnClickListener(v -> toggleFocus());
        today = text(page, 17);
        social = text(page, 17);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private TextView text(LinearLayout parent, int size) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(Color.BLACK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 20, 0, 20);
        parent.addView(t);
        return t;
    }

    private Button button(LinearLayout parent) {
        Button b = new Button(this);
        b.setTextColor(Color.BLACK);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(201, 180, 165)));
        parent.addView(b);
        return b;
    }

    private void toggleFocus() {
        SharedPreferences p = Store.prefs(this);
        Intent service = new Intent(this, FocusService.class);
        if (p.getLong("start", 0) != 0) {
            Store.finish(this);
            stopService(service);
        } else if (!Store.canReadUsage(this) || !Store.canOverlay(this)) {
            Toast.makeText(this, "Önce iki izni de ver.", Toast.LENGTH_LONG).show();
            return;
        } else {
            p.edit().putLong("start", System.currentTimeMillis())
                    .putString("subject", (String) subject.getSelectedItem()).apply();
            startForegroundService(service);
        }
        ticks = 0;
        refresh();
    }

    private void refresh() {
        SharedPreferences p = Store.prefs(this);
        long start = p.getLong("start", 0);
        boolean canUsage = Store.canReadUsage(this), canOverlay = Store.canOverlay(this);
        usage.setText(canUsage ? "✓ Kullanım süresi izni verildi" : "Kullanım süresi: İzin ver");
        overlay.setText(canOverlay ? "✓ Engelleme izni verildi" : "Engelleme: İzin ver");
        toggle.setText(start == 0 ? "Odak modunu aç" : "Odak modunu kapat");
        subject.setEnabled(start == 0);
        time.setText(Store.duration(start == 0 ? 0 : (System.currentTimeMillis() - start) / 1000));

        StringBuilder sb = new StringBuilder("Bugün çalışılan");
        for (String s : Store.SUBJECTS) {
            long sec = p.getLong(Store.key(s), 0);
            if (sec > 0) sb.append('\n').append(s).append("  ").append(Store.duration(sec));
        }
        today.setText(sb);
        if (ticks++ % 10 == 0) {
            social.setText(canUsage ? "Bugün sosyal medya  " + Store.duration(Store.socialSecondsToday(this))
                    : "Sosyal medya süresi için izin gerekli.");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        ticks = 0;
        if (Store.prefs(this).getLong("start", 0) != 0) startForegroundService(new Intent(this, FocusService.class));
        handler.post(tick);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }
}
