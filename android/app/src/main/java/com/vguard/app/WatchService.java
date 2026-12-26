package com.vguard.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;

public class WatchService extends Service {
    private final BroadcastReceiver installs = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String id = i.getData().getSchemeSpecificPart();
            try {
                PackageManager pm = getPackageManager();
                PackageInfo p = pm.getPackageInfo(id, Scanner.FLAGS);
                String why = Scanner.risk(p);
                String name = p.applicationInfo.loadLabel(pm).toString();
                PendingIntent tap = PendingIntent.getActivity(c, id.hashCode(),
                        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + id)),
                        PendingIntent.FLAG_IMMUTABLE);
                getSystemService(NotificationManager.class).notify(id.hashCode(), new Notification.Builder(c, "alerts")
                        .setSmallIcon(R.drawable.icon)
                        .setContentTitle(why == null ? "Checked: " + name : "Review this app: " + name)
                        .setContentText(why == null ? "No risky permission pattern found" : why)
                        .setContentIntent(tap)
                        .build());
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
    };

    @Override
    public void onCreate() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("watch", "Install watch", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("alerts", "App alerts", NotificationManager.IMPORTANCE_HIGH));
        Notification n = new Notification.Builder(this, "watch")
                .setSmallIcon(R.drawable.icon)
                .setContentTitle("V-Guard is watching new installs")
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        IntentFilter filter = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        filter.addDataScheme("package");
        registerReceiver(installs, filter);
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(installs);
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
