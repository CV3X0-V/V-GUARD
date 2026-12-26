package com.vguard.app;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())
                && c.getSharedPreferences("vguard", Context.MODE_PRIVATE).getBoolean("watch", true))
            c.startForegroundService(new Intent(c, WatchService.class));
    }
}
