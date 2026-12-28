package com.odak.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.*;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> picker;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (picker != null) picker.onReceiveValue(null);
                picker = callback;
                try {
                    startActivityForResult(params.createIntent(), 2);
                } catch (Exception e) {
                    picker = null;
                    return false;
                }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == 2 && picker != null) {
            picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            picker = null;
        }
    }

    private void redrawPermissions() {
        web.evaluateJavascript("if(typeof S!=='undefined'&&!S.permDone)draw()", null);
    }

    @Override protected void onResume() {
        super.onResume();
        redrawPermissions();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        redrawPermissions();
    }

    /** Called from the page inside the app. */
    private class Bridge {
        @JavascriptInterface public boolean canUsage() { return Store.canReadUsage(MainActivity.this); }
        @JavascriptInterface public boolean canOverlay() { return Store.canOverlay(MainActivity.this); }
        @JavascriptInterface public boolean canNotify() {
            return getSystemService(NotificationManager.class).areNotificationsEnabled();
        }
        @JavascriptInterface public int social() { return (int) Store.socialSecondsToday(MainActivity.this); }
        @JavascriptInterface public void startFocus() {
            startForegroundService(new Intent(MainActivity.this, FocusService.class));
        }
        @JavascriptInterface public void stopFocus() {
            stopService(new Intent(MainActivity.this, FocusService.class));
        }
        @JavascriptInterface public void ask(String kind) {
            runOnUiThread(() -> {
                if (kind.equals("usage")) {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } else if (kind.equals("block")) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                } else if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                }
            });
        }
    }
}
