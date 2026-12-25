package il.home.dnsswitch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Dns.prefs(c).getBoolean("enabled", false)) return;
        try {
            DnsService.start(c);
        } catch (RuntimeException ignored) {
        }
    }
}
