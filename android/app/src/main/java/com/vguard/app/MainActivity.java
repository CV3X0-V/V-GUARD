package com.vguard.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import java.text.SimpleDateFormat;
import java.util.*;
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

    SharedPreferences prefs() {
        return getSharedPreferences("vguard", MODE_PRIVATE);
    }

    boolean watching() {
        return prefs().getBoolean("watch", true);
    }

    Set<String> trusted() {
        return new HashSet<>(prefs().getStringSet("trusted", new HashSet<>()));
    }

    List<PackageInfo> userApps() {
        PackageManager pm = getPackageManager();
        List<PackageInfo> apps = new ArrayList<>();
        for (PackageInfo basic : pm.getInstalledPackages(0)) {
            if (basic.packageName.equals(getPackageName())) continue;
            if ((basic.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            try {
                apps.add(pm.getPackageInfo(basic.packageName, Scanner.FLAGS));
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return apps;
    }

    JSONObject item(PackageInfo p, String why) throws JSONException {
        return new JSONObject().put("id", p.packageName)
                .put("name", p.applicationInfo.loadLabel(getPackageManager()).toString())
                .put("why", why);
    }

    class Bridge {
        @JavascriptInterface
        public String scan() {
            try {
                JSONArray found = new JSONArray();
                Set<String> trusted = trusted();
                List<PackageInfo> apps = userApps();
                for (PackageInfo p : apps) {
                    String why = Scanner.risk(p);
                    if (why != null && !trusted.contains(p.packageName)) found.put(item(p, why));
                }
                String line = new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(new Date())
                        + ": " + apps.size() + " apps, " + found.length() + " flagged";
                String[] old = prefs().getString("history", "").split("\n");
                for (int i = 0; i < Math.min(old.length, 9); i++) if (!old[i].isEmpty()) line += "\n" + old[i];
                prefs().edit().putString("history", line).apply();
                return new JSONObject().put("count", apps.size()).put("found", found).toString();
            } catch (JSONException e) {
                return "{\"count\":0,\"found\":[]}";
            }
        }

        @JavascriptInterface
        public String privacy() {
            JSONArray out = new JSONArray();
            String[][] watched = {{"CAMERA", "Camera"}, {"RECORD_AUDIO", "Microphone"}, {"ACCESS_FINE_LOCATION", "Precise location"}, {"READ_CONTACTS", "Contacts"}, {"READ_SMS", "SMS"}};
            for (PackageInfo p : userApps()) {
                if (p.requestedPermissions == null) continue;
                List<String> has = new ArrayList<>();
                for (int i = 0; i < p.requestedPermissions.length; i++) {
                    if ((p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) == 0) continue;
                    for (String[] w : watched)
                        if (p.requestedPermissions[i].equals("android.permission." + w[0])) has.add(w[1]);
                }
                try {
                    if (!has.isEmpty()) out.put(item(p, String.join(", ", has)));
                } catch (JSONException ignored) { }
            }
            return out.toString();
        }

        @JavascriptInterface
        public String device() {
            try {
                return new JSONObject()
                        .put("lock", getSystemService(KeyguardManager.class).isDeviceSecure())
                        .put("adb", Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1)
                        .put("dev", Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1)
                        .put("patch", Build.VERSION.SECURITY_PATCH).toString();
            } catch (JSONException e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public String history() {
            return prefs().getString("history", "");
        }

        @JavascriptInterface
        public void trust(String id) {
            Set<String> set = trusted();
            set.add(id);
            prefs().edit().putStringSet("trusted", set).apply();
        }

        @JavascriptInterface
        public void clearTrusted() {
            prefs().edit().remove("trusted").apply();
        }

        @JavascriptInterface
        public void open(String id) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + id)));
        }

        @JavascriptInterface
        public void settings(String action) {
            try {
                startActivity(new Intent(action));
            } catch (ActivityNotFoundException e) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        }

        @JavascriptInterface
        public boolean isWatching() {
            return watching();
        }

        @JavascriptInterface
        public boolean toggle() {
            boolean on = !watching();
            prefs().edit().putBoolean("watch", on).apply();
            Intent service = new Intent(MainActivity.this, WatchService.class);
            if (on) startForegroundService(service); else stopService(service);
            return on;
        }
    }
}
