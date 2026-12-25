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
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pGroup;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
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
    private TextView groupStatus, networkName, passphrase, proxyStatus;
    private LinearLayout root, panel;
    private int themeIndex = 0;
    private final int[] backgrounds = {0xFF07111F, 0xFF101827, 0xFF151126, 0xFF08201F, 0xFF1C1C1C};
    private final int[] accents = {0xFF66E6D0, 0xFF7DB7FF, 0xFFC6A0FF, 0xFF8CE0A1, 0xFFFFC078};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        p2p = (WifiP2pManager) getSystemService(Context.WIFI_P2P_SERVICE);
        channel = p2p.initialize(this, getMainLooper(), null);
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
        TextView subtitle = text("Wi-Fi Direct + manual proxy", 14, 0xFFB6C4D6);
        root.addView(subtitle);

        panel = card();
        root.addView(panel, marginParams(0, 24, 0, 0));
        panel.addView(text("WI-FI DIRECT GROUP", 12, accents[themeIndex]));
        groupStatus = text("Checking Wi-Fi Direct status…", 16, Color.WHITE);
        groupStatus.setPadding(0, dp(10), 0, dp(12));
        panel.addView(groupStatus);
        Button create = button("Create Wi-Fi Direct group");
        create.setOnClickListener(v -> createGroup());
        panel.addView(create, matchParams());
        Button remove = button("Remove group");
        remove.setOnClickListener(v -> removeGroup());
        panel.addView(remove, marginParams(0, 8, 0, 0));
        networkName = text("Network name: not available", 13, 0xFFD7E1EF);
        networkName.setPadding(0, dp(16), 0, dp(4));
        panel.addView(networkName);
        passphrase = text("Password: not available", 13, 0xFFD7E1EF);
        panel.addView(passphrase);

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
        guide.addView(text("1. Create a Wi-Fi Direct group and connect the other device to it.\n2. Start the proxy service on this phone.\n3. On the client, set the Wi-Fi network's manual proxy to the group-owner IP and port 8282.\n4. This prototype supports HTTP and HTTPS CONNECT only for apps that respect Android's manual proxy setting.", 13, 0xFFD7E1EF));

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

    private LinearLayout.LayoutParams matchParams() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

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

    private void createGroup() {
        if (!hasWifiPermission()) { requestWifiPermissions(); return; }
        groupStatus.setText("Creating group…");
        p2p.createGroup(channel, new WifiP2pManager.ActionListener() {
            public void onSuccess() { groupStatus.setText("Group creation requested. Waiting for Android…"); refreshGroupInfo(); }
            public void onFailure(int reason) { groupStatus.setText("Could not create group. Error code: " + reason); }
        });
    }

    private void removeGroup() {
        if (!hasWifiPermission()) { requestWifiPermissions(); return; }
        p2p.removeGroup(channel, new WifiP2pManager.ActionListener() {
            public void onSuccess() { groupStatus.setText("Group removed."); networkName.setText("Network name: not available"); passphrase.setText("Password: not available"); }
            public void onFailure(int reason) { groupStatus.setText("Remove failed. Error code: " + reason); }
        });
    }

    private void refreshGroupInfo() {
        if (!hasWifiPermission()) return;
        p2p.requestGroupInfo(channel, group -> {
            if (group == null) { groupStatus.setText("No active group yet. Connect a peer, then refresh by reopening this screen."); return; }
            groupStatus.setText("Group active · Owner: " + (group.isGroupOwner() ? "This phone" : "Another device"));
            networkName.setText("Network name: " + group.getNetworkName());
            if (Build.VERSION.SDK_INT >= 29) passphrase.setText("Password: " + group.getPassphrase());
            else passphrase.setText("Password: Android does not expose it on this version.");
        });
    }

    private void registerWifiReceiver() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(action)) {
                    int state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1);
                    groupStatus.setText(state == WifiP2pManager.WIFI_P2P_STATE_ENABLED ? "Wi-Fi Direct is enabled." : "Enable Wi-Fi to use Wi-Fi Direct.");
                } else if (WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(action)) refreshGroupInfo();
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
        Intent intent = new Intent(this, ProxyService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent); else startService(intent);
        proxyStatus.setText("Starting · TCP port 8282");
    }

    private void stopProxy() {
        stopService(new Intent(this, ProxyService.class));
        proxyStatus.setText("Stopped · TCP port 8282");
    }

    @Override protected void onResume() { super.onResume(); if (p2p != null && hasWifiPermission()) refreshGroupInfo(); }
    @Override protected void onDestroy() {
        if (receiverRegistered) { try { unregisterReceiver(receiver); } catch (Exception ignored) {} }
        super.onDestroy();
    }
}
