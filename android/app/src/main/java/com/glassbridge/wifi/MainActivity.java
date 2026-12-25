package com.glassbridge.wifi;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.wifi.p2p.WifiP2pInfo;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQUEST_WIFI_PERMISSIONS = 41;
    private WifiP2pManager p2p;
    private WifiP2pManager.Channel channel;
    private BroadcastReceiver receiver;
    private boolean receiverRegistered;
    private TextView groupStatus, networkName, passphrase, hostIp, proxyStatus;
    private LinearLayout root, panel;
    private int themeIndex = 0;
    private final int[] backgrounds = {0xFF07111F, 0xFF101827, 0xFF151126, 0xFF08201F, 0xFF1C1C1C};
    private final int[] accents = {0xFF66E6D0, 0xFF7DB7FF, 0xFFC6A0FF, 0xFF8CE0A1, 0xFFFFC078};
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        p2p = (WifiP2pManager) getSystemService(Context.WIFI_P2P_SERVICE);
        if (p2p != null) channel = p2p.initialize(this, getMainLooper(), () ->
                groupStatus.setText("Wi-Fi Direct channel disconnected. Reopen the app and try again."));
        buildUi();
        registerWifiReceiver();
        requestWifiPermissions();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(26), dp(22), dp(30));
        root.setBackgroundColor(backgrounds[themeIndex]);
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("WIRELESS CONNECTIVITY LAB", 11, accents[themeIndex]);
        eyebrow.setLetterSpacing(0.16f);
        root.addView(eyebrow);
        TextView title = text("GlassBridge", 32, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);
        root.addView(text("Wi-Fi Direct + manual proxy", 14, 0xFFB6C4D6));

        panel = card();
        root.addView(panel, marginParams(0, 24, 0, 0));
        panel.addView(text("WI-FI DIRECT GROUP", 12, accents[themeIndex]));
        groupStatus = text("Checking Wi-Fi Direct status…", 16, Color.WHITE);
        groupStatus.setPadding(0, dp(10), 0, dp(12));
        panel.addView(groupStatus);
        Button create = button("Create Wi-Fi Direct group");
        create.setOnClickListener(v -> createGroup());
        panel.addView(create, matchParams());
        Button refresh = button("Refresh connection details");
        refresh.setOnClickListener(v -> refreshGroupInfo());
        panel.addView(refresh, marginParams(0, 8, 0, 0));
        Button remove = button("Remove group");
        remove.setOnClickListener(v -> removeGroup());
        panel.addView(remove, marginParams(0, 8, 0, 0));
        networkName = text("Network name: waiting for group…", 13, 0xFFD7E1EF);
        networkName.setPadding(0, dp(16), 0, dp(4));
        panel.addView(networkName);
        passphrase = text("Password: waiting for group…", 13, 0xFFD7E1EF);
        passphrase.setPadding(0, dp(4), 0, dp(4));
        panel.addView(passphrase);
        hostIp = text("Host IP address: waiting for group…", 14, 0xFF66E6D0);
        hostIp.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        hostIp.setPadding(0, dp(8), 0, dp(4));
        panel.addView(hostIp);

        LinearLayout proxyCard = card();
        root.addView(proxyCard, marginParams(0, 16, 0, 0));
        proxyCard.addView(text("LOCAL PROXY", 12, accents[themeIndex]));
        proxyStatus = text("Stopped · TCP port 8282", 16, Color.WHITE);
        proxyStatus.setPadding(0, dp(10), 0, dp(12));
        proxyCard.addView(proxyStatus);
        Button start = button("Start proxy service");
        start.setOnClickListener(v -> startProxy());
        proxyCard.addView(start, matchParams());
        Button stop = button("Stop proxy service");
        stop.setOnClickListener(v -> stopProxy());
        proxyCard.addView(stop, marginParams(0, 8, 0, 0));

        LinearLayout guide = card();
        root.addView(guide, marginParams(0, 16, 0, 0));
        guide.addView(text("CONNECT A CLIENT", 12, accents[themeIndex]));
        guide.addView(text("1. Turn Wi-Fi on. Create a Wi-Fi Direct group above (this is not the phone's normal Mobile Hotspot).\n2. Connect the second device to the Wi-Fi Direct network using the displayed name and password.\n3. Tap Refresh connection details. Use the Host IP shown above and port 8282.\n4. On the second device, open that Wi-Fi network's advanced settings and set Proxy to Manual. Enter the Host IP and port 8282.\n5. Start the proxy on this phone. This prototype supports HTTP and HTTPS CONNECT for apps that honor manual proxy settings; it is not a full Wi-Fi repeater.", 13, 0xFFD7E1EF));

        LinearLayout appearance = card();
        root.addView(appearance, marginParams(0, 16, 0, 0));
        appearance.addView(text("APPEARANCE", 12, accents[themeIndex]));
        Button theme = button("Change theme");
        theme.setOnClickListener(v -> { themeIndex = (themeIndex + 1) % backgrounds.length; applyTheme(); });
        appearance.addView(theme, marginParams(0, 10, 0, 0));
        appearance.addView(text("Panel opacity", 13, 0xFFD7E1EF));
        SeekBar opacity = new SeekBar(this);
        opacity.setMax(100);
        opacity.setProgress(92);
        opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int value, boolean user) {
                if (panel != null) panel.setAlpha(0.45f + (value / 100f) * 0.55f);
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        appearance.addView(opacity, matchParams());
        TextView foot = text("Prototype only · Device and carrier support varies", 11, 0xFF8192A8);
        foot.setGravity(Gravity.CENTER);
        root.addView(foot, marginParams(0, 22, 0, 0));
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackgroundColor(0x332B4563);
        return box;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setLineSpacing(dp(4), 1f);
        return t;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accents[themeIndex]));
        b.setMinHeight(dp(48));
        return b;
    }

    private LinearLayout.LayoutParams matchParams() { return new LinearLayout.LayoutParams(-1, -2); }

    private LinearLayout.LayoutParams marginParams(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = matchParams();
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private void applyTheme() {
        root.setBackgroundColor(backgrounds[themeIndex]);
        Toast.makeText(this, "Theme " + (themeIndex + 1) + " selected", Toast.LENGTH_SHORT).show();
    }

    private void requestWifiPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.NEARBY_WIFI_DEVICES, Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_WIFI_PERMISSIONS);
        } else if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_WIFI_PERMISSIONS);
        }
    }

    private boolean hasWifiPermission() {
        if (Build.VERSION.SDK_INT >= 33) return checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED;
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_WIFI_PERMISSIONS) {
            if (hasWifiPermission()) refreshGroupInfo();
            else groupStatus.setText("Permission denied. Allow Nearby devices / Location permission in Android Settings.");
        }
    }

    private String reasonText(int reason) {
        if (reason == WifiP2pManager.BUSY) return "Android Wi-Fi Direct is busy. Turn off any existing hotspot, wait 10 seconds, then retry.";
        if (reason == WifiP2pManager.ERROR) return "Android reported an internal Wi-Fi Direct error. Toggle Wi-Fi off/on and retry.";
        if (reason == WifiP2pManager.P2P_UNSUPPORTED) return "This phone or its current firmware does not support Wi-Fi Direct.";
        return "Android error code: " + reason + ". Check Wi-Fi, permissions and existing hotspot connections.";
    }

    private void createGroup() {
        if (!hasWifiPermission()) { requestWifiPermissions(); return; }
        if (p2p == null || channel == null) { groupStatus.setText("Wi-Fi Direct is unavailable on this phone."); return; }
        groupStatus.setText("Requesting Wi-Fi Direct group…");
        p2p.createGroup(channel, new WifiP2pManager.ActionListener() {
            public void onSuccess() {
                groupStatus.setText("Group request accepted. Waiting for Android to create it…");
                handler.postDelayed(() -> refreshGroupInfo(), 1200);
                handler.postDelayed(() -> refreshGroupInfo(), 3500);
            }
            public void onFailure(int reason) { groupStatus.setText("Could not create group. " + reasonText(reason)); }
        });
    }

    private void removeGroup() {
        if (!hasWifiPermission()) { requestWifiPermissions(); return; }
        if (p2p == null || channel == null) return;
        p2p.removeGroup(channel, new WifiP2pManager.ActionListener() {
            public void onSuccess() {
                groupStatus.setText("Wi-Fi Direct group removed.");
                networkName.setText("Network name: —");
                passphrase.setText("Password: —");
                hostIp.setText("Host IP address: —");
            }
            public void onFailure(int reason) { groupStatus.setText("Remove failed. " + reasonText(reason)); }
        });
    }

    private void refreshGroupInfo() {
        if (!hasWifiPermission() || p2p == null || channel == null) return;
        p2p.requestGroupInfo(channel, group -> {
            if (group == null) {
                groupStatus.setText("No active Wi-Fi Direct group. Create a group, wait a few seconds, then refresh.");
                networkName.setText("Network name: —");
                passphrase.setText("Password: —");
            } else {
                groupStatus.setText("Group active · Owner: " + (group.isGroupOwner() ? "This phone" : "Another device"));
                networkName.setText("Network name: " + group.getNetworkName());
                if (Build.VERSION.SDK_INT >= 29) {
                    String key = group.getPassphrase();
                    passphrase.setText("Password: " + (key == null || key.isEmpty() ? "Not exposed by this device" : key));
                } else passphrase.setText("Password: Android does not expose it on this version.");
            }
        });
        p2p.requestConnectionInfo(channel, info -> updateHostAddress(info));
    }

    private void updateHostAddress(WifiP2pInfo info) {
        if (info != null && info.groupFormed && info.groupOwnerAddress != null) {
            String address = info.groupOwnerAddress.getHostAddress();
            hostIp.setText("Host IP address: " + address);
        } else {
            hostIp.setText("Host IP address: waiting for group connection…");
        }
    }

    private void registerWifiReceiver() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(action)) {
                    int state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1);
                    groupStatus.setText(state == WifiP2pManager.WIFI_P2P_STATE_ENABLED ? "Wi-Fi Direct is enabled." : "Enable Wi-Fi to use Wi-Fi Direct.");
                } else if (WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(action)) {
                    handler.postDelayed(() -> refreshGroupInfo(), 700);
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION);
        filter.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
        receiverRegistered = true;
    }

    private void startProxy() {
        try {
            Intent intent = new Intent(this, ProxyService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent); else startService(intent);
            proxyStatus.setText("Starting proxy · TCP port 8282");
            Toast.makeText(this, "Proxy start requested", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            proxyStatus.setText("Could not start proxy: " + e.getClass().getSimpleName());
        }
    }

    private void stopProxy() {
        stopService(new Intent(this, ProxyService.class));
        proxyStatus.setText("Stopped · TCP port 8282");
    }

    @Override protected void onResume() {
        super.onResume();
        if (p2p != null && hasWifiPermission()) refreshGroupInfo();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (receiverRegistered) { try { unregisterReceiver(receiver); } catch (Exception ignored) {} }
        super.onDestroy();
    }
}
