package com.odak.app;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.provider.Settings;
import java.text.SimpleDateFormat;
import java.util.*;

final class Store {
    static final String[] SUBJECTS = {"Matematik", "Türkçe", "Fizik", "Kimya", "Biyoloji", "Tarih", "Coğrafya", "İngilizce"};
    static final Set<String> BLOCKED = new HashSet<>(Arrays.asList(
            "com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
            "com.snapchat.android", "com.twitter.android", "com.facebook.katana"));

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("odak", Context.MODE_PRIVATE); }

    static String key(String subject) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + "|" + subject;
    }

    static void finish(Context c) {
        SharedPreferences p = prefs(c);
        long start = p.getLong("start", 0);
        if (start == 0) return;
        String k = key(p.getString("subject", SUBJECTS[0]));
        long sec = (System.currentTimeMillis() - start) / 1000;
        p.edit().putLong(k, p.getLong(k, 0) + sec).remove("start").apply();
    }

    static boolean canReadUsage(Context c) {
        AppOpsManager a = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int mode = a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    static boolean canOverlay(Context c) { return Settings.canDrawOverlays(c); }

    static long socialSecondsToday(Context c) {
        Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        long now = System.currentTimeMillis(), total = 0;
        UsageStatsManager m = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents events = m.queryEvents(day.getTimeInMillis(), now);
        UsageEvents.Event e = new UsageEvents.Event();
        Map<String, Long> open = new HashMap<>();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            String pkg = e.getPackageName();
            if (!BLOCKED.contains(pkg)) continue;
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                open.put(pkg, e.getTimeStamp());
            } else if (e.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED) {
                Long from = open.remove(pkg);
                if (from != null) total += e.getTimeStamp() - from;
            }
        }
        for (long from : open.values()) total += now - from;
        return total / 1000;
    }

    static String duration(long s) {
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60);
    }
}
