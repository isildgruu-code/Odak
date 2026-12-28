package com.odak.app;

import android.app.*;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.*;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.*;

public class FocusService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout overlay;
    private String front = "";
    private long since;

    private final Runnable check = new Runnable() {
        @Override public void run() {
            UsageStatsManager m = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents events = m.queryEvents(since, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) front = e.getPackageName();
            }
            since = now - 2000;
            if (Store.BLOCKED.contains(front)) block(); else unblock();
            handler.postDelayed(this, 700);
        }
    };

    private void block() {
        if (overlay != null || !Store.canOverlay(this)) return;
        overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(Color.rgb(241, 235, 224));
        TextView text = new TextView(this);
        text.setText("Ders çalışma zamanı");
        text.setTextSize(26);
        text.setTextColor(Color.BLACK);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setPadding(40, 40, 40, 60);
        overlay.addView(text);
        Button home = new Button(this);
        home.setText("Ana ekrana dön");
        home.setOnClickListener(v -> {
            front = "";
            unblock();
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        overlay.addView(home, new LinearLayout.LayoutParams(-2, -2));
        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(overlay, new WindowManager.LayoutParams(
                -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE));
    }

    private void unblock() {
        if (overlay == null) return;
        ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(overlay);
        overlay = null;
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        NotificationManager n = getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("focus", "Odak modu", NotificationManager.IMPORTANCE_LOW));
        Notification note = new Notification.Builder(this, "focus")
                .setContentTitle("Odak modu açık")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                        PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, note);
        }
        since = System.currentTimeMillis() - 10000;
        handler.removeCallbacks(check);
        handler.post(check);
        return START_STICKY;
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(check);
        unblock();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
