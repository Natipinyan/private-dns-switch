package il.home.dnsswitch;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

/** Shared config + the actual Private DNS switch. */
final class Dns {
    static final String MODE = "private_dns_mode";
    static final String SPEC = "private_dns_specifier";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    static String clean(String ssid) {
        if (ssid == null) return "";
        ssid = ssid.trim();
        if (ssid.length() >= 2 && ssid.startsWith("\"") && ssid.endsWith("\"")) {
            ssid = ssid.substring(1, ssid.length() - 1);
        }
        return "<unknown ssid>".equals(ssid) ? "" : ssid;
    }

    /** home=true -> Private DNS off; home=false -> hostname. Returns false if not permitted. */
    static boolean apply(Context c, boolean home, String host) {
        ContentResolver r = c.getContentResolver();
        try {
            String cur = Settings.Global.getString(r, MODE);
            if (home) {
                if (!"off".equals(cur)) Settings.Global.putString(r, MODE, "off");
            } else {
                if (host == null || host.trim().isEmpty()) return true;
                host = host.trim();
                if (!host.equals(Settings.Global.getString(r, SPEC))) {
                    Settings.Global.putString(r, SPEC, host);
                }
                if (!"hostname".equals(cur)) Settings.Global.putString(r, MODE, "hostname");
            }
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    static String current(Context c) {
        ContentResolver r = c.getContentResolver();
        String m = Settings.Global.getString(r, MODE);
        if ("hostname".equals(m)) return "hostname: " + Settings.Global.getString(r, SPEC);
        return m == null ? "(default)" : m;
    }
}
