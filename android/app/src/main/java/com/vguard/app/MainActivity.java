package com.vguard.app;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import org.json.*;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WebView web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "app");
        web.loadUrl("file:///android_asset/ui.html");
        setContentView(web);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        if (watching()) startForegroundService(new Intent(this, WatchService.class));
    }

    boolean watching() {
        return getSharedPreferences("vguard", MODE_PRIVATE).getBoolean("watch", true);
    }

    class Bridge {
        @JavascriptInterface
        public String scan() {
            PackageManager pm = getPackageManager();
            JSONArray found = new JSONArray();
            int count = 0;
            try {
                for (PackageInfo basic : pm.getInstalledPackages(0)) {
                    if (basic.packageName.equals(getPackageName())) continue;
                    try {
                        PackageInfo p = pm.getPackageInfo(basic.packageName, Scanner.FLAGS);
                        count++;
                        String why = Scanner.risk(p);
                        if (why != null) found.put(new JSONObject()
                                .put("id", p.packageName)
                                .put("name", p.applicationInfo.loadLabel(pm).toString())
                                .put("why", why));
                    } catch (PackageManager.NameNotFoundException ignored) { }
                }
                return new JSONObject().put("count", count).put("found", found).toString();
            } catch (JSONException e) {
                return "{\"count\":0,\"found\":[]}";
            }
        }

        @JavascriptInterface
        public void open(String id) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + id)));
        }

        @JavascriptInterface
        public boolean isWatching() {
            return watching();
        }

        @JavascriptInterface
        public boolean toggle() {
            boolean on = !watching();
            getSharedPreferences("vguard", MODE_PRIVATE).edit().putBoolean("watch", on).apply();
            Intent service = new Intent(MainActivity.this, WatchService.class);
            if (on) startForegroundService(service); else stopService(service);
            return on;
        }
    }
}
