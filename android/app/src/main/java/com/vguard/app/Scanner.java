package com.vguard.app;

import android.content.pm.*;
import java.util.*;

class Scanner {
    static final int FLAGS = PackageManager.GET_PERMISSIONS | PackageManager.GET_SERVICES | PackageManager.GET_RECEIVERS;

    /** Returns why an app looks risky, or null if no rule matches. */
    static String risk(PackageInfo p) {
        if ((p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) return null;
        List<String> asked = p.requestedPermissions == null ? new ArrayList<>() : Arrays.asList(p.requestedPermissions);
        boolean sms = asked.contains("android.permission.READ_SMS") || asked.contains("android.permission.RECEIVE_SMS");
        boolean overlay = asked.contains("android.permission.SYSTEM_ALERT_WINDOW");
        boolean installs = asked.contains("android.permission.REQUEST_INSTALL_PACKAGES");
        boolean access = false, admin = false;
        if (p.services != null) for (ServiceInfo s : p.services)
            if ("android.permission.BIND_ACCESSIBILITY_SERVICE".equals(s.permission)) access = true;
        if (p.receivers != null) for (ActivityInfo r : p.receivers)
            if ("android.permission.BIND_DEVICE_ADMIN".equals(r.permission)) admin = true;
        if (access && sms) return "Has an accessibility service and asks for SMS";
        if (access && overlay) return "Has an accessibility service and can ask to draw over apps";
        if (access && installs) return "Has an accessibility service and can ask to install apps";
        if (sms && overlay) return "Asks for SMS and to draw over apps";
        if (admin && (sms || overlay)) return "Can ask for device admin plus SMS or overlay access";
        return null;
    }
}
