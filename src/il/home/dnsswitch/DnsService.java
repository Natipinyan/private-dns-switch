package il.home.dnsswitch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.TransportInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;

import java.util.HashMap;
import java.util.Map;

/** Watches Wi-Fi networks and flips Private DNS when the home SSID comes and goes. */
public class DnsService extends Service {
    private static final String CH = "status";
    private ConnectivityManager cm;
    private ConnectivityManager.NetworkCallback cb;
    private final Map<Network, String> wifi = new HashMap<>();

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, "סטטוס", NotificationManager.IMPORTANCE_MIN));
        Notification n = note("מאזין לרשת…");
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
        cm = getSystemService(ConnectivityManager.class);
        cb = Build.VERSION.SDK_INT >= 31
                ? new Cb(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO)
                : new Cb();
        NetworkRequest req = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
        cm.registerNetworkCallback(req, cb);
        evaluate();
    }

    private class Cb extends ConnectivityManager.NetworkCallback {
        Cb() { super(); }
        Cb(int flags) { super(flags); }

        @Override
        public void onCapabilitiesChanged(Network net, NetworkCapabilities caps) {
            String ssid = "";
            TransportInfo ti = caps.getTransportInfo();
            if (ti instanceof WifiInfo) ssid = Dns.clean(((WifiInfo) ti).getSSID());
            if (ssid.isEmpty()) {
                WifiManager wm = getApplicationContext().getSystemService(WifiManager.class);
                WifiInfo wi = wm.getConnectionInfo();
                if (wi != null) ssid = Dns.clean(wi.getSSID());
            }
            synchronized (wifi) { wifi.put(net, ssid); }
            evaluate();
        }

        @Override
        public void onLost(Network net) {
            synchronized (wifi) { wifi.remove(net); }
            evaluate();
        }
    }

    private void evaluate() {
        String home = Dns.prefs(this).getString("ssid", "");
        String host = Dns.prefs(this).getString("host", "");
        boolean atHome = false;
        synchronized (wifi) {
            for (String s : wifi.values()) if (!home.isEmpty() && home.equals(s)) atHome = true;
        }
        boolean ok = Dns.apply(this, atHome, host);
        String msg = !ok ? "חסרה הרשאת WRITE_SECURE_SETTINGS (ADB)"
                : atHome ? "בבית (" + home + ") – Private DNS כבוי"
                : "בחוץ – Private DNS: " + host;
        getSystemService(NotificationManager.class).notify(1, note(msg));
    }

    private Notification note(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH)
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("DNS Switch")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        evaluate();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (cm != null && cb != null) cm.unregisterNetworkCallback(cb);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    static void start(Context c) {
        c.startForegroundService(new Intent(c, DnsService.class));
    }
}
