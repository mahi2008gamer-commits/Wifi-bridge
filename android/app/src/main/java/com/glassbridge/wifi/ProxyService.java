package com.glassbridge.wifi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProxyService extends Service {
    private static final int PORT = 8282;
    private static final String CHANNEL = "glassbridge_proxy";
    private volatile boolean running;
    private ServerSocket server;
    private ExecutorService workers;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        else startForeground(7, notification);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!running) startServer();
        return START_NOT_STICKY;
    }

    private void startServer() {
        running = true;
        workers = Executors.newCachedThreadPool();
        workers.execute(() -> {
            try (ServerSocket listener = new ServerSocket(PORT)) {
                server = listener;
                while (running) {
                    Socket client = listener.accept();
                    client.setSoTimeout(12000);
                    if (!isPeerAddress(client.getInetAddress())) { client.close(); continue; }
                    workers.execute(() -> handleClient(client));
                }
            } catch (Exception e) {
                if (running) stopSelf();
            } finally { running = false; }
        });
    }

    private boolean isPeerAddress(InetAddress address) {
        // Restrict proxy access to the common Wi-Fi Direct group subnet.
        return address.getHostAddress() != null && address.getHostAddress().startsWith("192.168.49.");
    }

    private void handleClient(Socket client) {
        try (Socket incoming = client) {
            InputStream in = incoming.getInputStream();
            OutputStream clientOut = incoming.getOutputStream();
            byte[] header = readHeader(in, 16384);
            String request = new String(header, StandardCharsets.ISO_8859_1);
            String[] lines = request.split("\\r\\n");
            if (lines.length == 0) return;
            String[] first = lines[0].split(" ");
            if (first.length < 3) return;
            String method = first[0].toUpperCase(Locale.ROOT);
            String target = first[1];
            String host;
            int port;
            String outgoingHeader;
            if ("CONNECT".equals(method)) {
                String[] authority = target.split(":");
                host = authority[0];
                port = authority.length > 1 ? Integer.parseInt(authority[1]) : 443;
                try (Socket upstream = new Socket(host, port)) {
                    upstream.setSoTimeout(15000);
                    clientOut.write("HTTP/1.1 200 Connection Established\r\nProxy-Agent: GlassBridge\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
                    clientOut.flush();
                    relay(incoming, upstream);
                }
                return;
            }
            java.net.URI uri = java.net.URI.create(target);
            host = uri.getHost();
            if (host == null) {
                for (String line : lines) if (line.toLowerCase(Locale.ROOT).startsWith("host:")) host = line.substring(5).trim();
            }
            if (host == null || host.isEmpty()) return;
            port = uri.getPort() > 0 ? uri.getPort() : 80;
            String path = uri.getRawPath();
            if (path == null || path.isEmpty()) path = "/";
            if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
            StringBuilder clean = new StringBuilder(first[0]).append(' ').append(path).append(' ').append(first[2]).append("\r\n");
            for (int i = 1; i < lines.length; i++) {
                String line = lines[i];
                if (line.isEmpty() || line.toLowerCase(Locale.ROOT).startsWith("proxy-connection:") || line.toLowerCase(Locale.ROOT).startsWith("proxy-authorization:")) continue;
                clean.append(line).append("\r\n");
            }
            clean.append("Connection: close\r\n\r\n");
            try (Socket upstream = new Socket(host, port)) {
                upstream.setSoTimeout(15000);
                OutputStream out = upstream.getOutputStream();
                out.write(clean.toString().getBytes(StandardCharsets.ISO_8859_1));
                out.flush();
                copy(upstream.getInputStream(), clientOut);
            }
        } catch (SocketTimeoutException ignored) {
        } catch (Exception ignored) {
        }
    }

    private byte[] readHeader(InputStream in, int max) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int state = 0, value;
        while (out.size() < max && (value = in.read()) != -1) {
            out.write(value);
            if ((state == 0 && value == 13) || (state == 2 && value == 13)) state++;
            else if ((state == 1 && value == 10) || (state == 3 && value == 10)) state++;
            else state = value == 13 ? 1 : 0;
            if (state == 4) return out.toByteArray();
        }
        throw new IllegalArgumentException("Incomplete or oversized HTTP header");
    }

    private void relay(Socket client, Socket upstream) {
        ExecutorService pair = Executors.newFixedThreadPool(2);
        pair.execute(() -> pipe(client, upstream));
        pair.execute(() -> pipe(upstream, client));
        pair.shutdown();
        try { pair.awaitTermination(10, java.util.concurrent.TimeUnit.MINUTES); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void pipe(Socket from, Socket to) {
        try {
            copy(from.getInputStream(), to.getOutputStream());
        } catch (Exception ignored) {
        } finally { try { to.shutdownOutput(); } catch (Exception ignored) {} }
    }

    private void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) != -1) { out.write(buffer, 0, count); out.flush(); }
    }

    private Notification buildNotification() {
        if (Build.VERSION.SDK_INT >= 26) return new Notification.Builder(this, CHANNEL)
                .setContentTitle("GlassBridge proxy is running")
                .setContentText("Listening on TCP port " + PORT)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setOngoing(true).build();
        return new Notification.Builder(this)
                .setContentTitle("GlassBridge proxy is running")
                .setContentText("Listening on TCP port " + PORT)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setOngoing(true).build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Proxy service", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }

    @Override public void onDestroy() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        if (workers != null) workers.shutdownNow();
        stopForeground(true);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
