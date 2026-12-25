package il.home.dnsswitch;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private EditText ssid, host;
    private TextView status;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        root.setPadding(p, p * 2, p, p);

        status = new TextView(this);
        status.setTextIsSelectable(true);
        status.setTextSize(15);
        root.addView(status);

        label("שם רשת ה-Wi-Fi של הבית (SSID):");
        ssid = new EditText(this);
        ssid.setSingleLine(true);
        ssid.setText(Dns.prefs(this).getString("ssid", ""));
        root.addView(ssid);
        button("קח את הרשת שאני מחובר אליה עכשיו", v -> fillCurrentSsid());

        label("כתובת ה-Private DNS לשימוש מחוץ לבית:");
        host = new EditText(this);
        host.setSingleLine(true);
        host.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        host.setText(Dns.prefs(this).getString("host", ""));
        host.setHint("dns.adguard-dns.com");
        root.addView(host);

        button("שמור והפעל", v -> saveAndStart());
        button("הרשאת מיקום (חובה כדי לזהות את שם הרשת)", v -> askLocation());
        button("מיקום 'כל הזמן' (שיעבוד ברקע)", v -> askBackgroundLocation());
        button("בטל חיסכון סוללה לאפליקציה", v -> askBattery());
        button("עצור", v -> {
            Dns.prefs(this).edit().putBoolean("enabled", false).apply();
            stopService(new Intent(this, DnsService.class));
            refresh();
        });

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void label(String t) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setPadding(0, 40, 0, 0);
        root.addView(tv);
    }

    private void button(String t, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(t);
        btn.setAllCaps(false);
        btn.setOnClickListener(l);
        root.addView(btn);
    }

    private boolean has(String perm) {
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private void refresh() {
        boolean secure = has(Manifest.permission.WRITE_SECURE_SETTINGS);
        boolean loc = has(Manifest.permission.ACCESS_FINE_LOCATION);
        boolean bg = has(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
        PowerManager pm = getSystemService(PowerManager.class);
        boolean batt = pm.isIgnoringBatteryOptimizations(getPackageName());
        StringBuilder s = new StringBuilder();
        s.append(secure ? "✅" : "❌").append(" הרשאת שינוי DNS (ADB)\n");
        s.append(loc ? "✅" : "❌").append(" מיקום\n");
        s.append(bg ? "✅" : "❌").append(" מיקום כל הזמן\n");
        s.append(batt ? "✅" : "⚠️").append(" פטור מחיסכון סוללה\n");
        s.append("פעיל: ").append(Dns.prefs(this).getBoolean("enabled", false) ? "כן" : "לא").append('\n');
        s.append("Private DNS כרגע: ").append(Dns.current(this));
        if (!secure) {
            s.append("\n\nהרץ במחשב פעם אחת:\nadb shell pm grant ")
             .append(getPackageName()).append(" android.permission.WRITE_SECURE_SETTINGS");
        }
        status.setText(s);
    }

    private void fillCurrentSsid() {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            askLocation();
            return;
        }
        WifiInfo wi = getApplicationContext().getSystemService(WifiManager.class).getConnectionInfo();
        String s = wi == null ? "" : Dns.clean(wi.getSSID());
        if (s.isEmpty()) {
            Toast.makeText(this, "לא הצלחתי לקרוא את שם הרשת – ודא שה-Wi-Fi והמיקום דלוקים", Toast.LENGTH_LONG).show();
        } else {
            ssid.setText(s);
        }
    }

    private void saveAndStart() {
        Dns.prefs(this).edit()
                .putString("ssid", ssid.getText().toString().trim())
                .putString("host", host.getText().toString().trim())
                .putBoolean("enabled", true)
                .apply();
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 3);
        }
        DnsService.start(this);
        Toast.makeText(this, "נשמר ✔", Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void askLocation() {
        requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }

    private void askBackgroundLocation() {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            askLocation();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2);
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        refresh();
        if (Dns.prefs(this).getBoolean("enabled", false)) DnsService.start(this);
    }
}
