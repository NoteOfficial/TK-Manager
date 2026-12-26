package com.example.core;

import android.os.Build;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * LAN Quick Transfer Engine shared by the Sidebar File Quick Transfer tool
 * and the Text Editor Floating Menu Text Quick Transfer feature.
 *
 * Uses raw TCP HTTP/1.1 sockets (works with android:usesCleartextTraffic="false")
 * plus UDP LAN discovery broadcasts on port 47621.
 */
public final class LanQuickTransferEngine {

    public static final int DISCOVERY_PORT = 47621;
    public static final int DEFAULT_TRANSFER_PORT = 47622;
    private static final String BEACON_PREFIX = "APKSPLIT_QT|";
    private static final long MAX_FILE_BYTES = 128L * 1024L * 1024L;
    private static final int MAX_HISTORY = 60;
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss", Locale.US);

    public static final class PeerDevice {
        public final String name;
        public final String ip;
        public final int port;
        public final long lastSeenMs;

        public PeerDevice(String name, String ip, int port, long lastSeenMs) {
            this.name = name;
            this.ip = ip;
            this.port = port;
            this.lastSeenMs = lastSeenMs;
        }
    }

    public static final class TransferLogItem {
        public final String time;
        public final String direction; // "IN", "OUT", "SYS"
        public final String kind;      // "FILE", "TEXT", "INFO"
        public final String summary;
        public final String targetPath;

        public TransferLogItem(String time, String direction, String kind, String summary, String targetPath) {
            this.time = time;
            this.direction = direction;
            this.kind = kind;
            this.summary = summary;
            this.targetPath = targetPath;
        }
    }

    public static final class SendResult {
        public final boolean success;
        public final String message;

        public SendResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public interface EventListener {
        void onStateUpdated();
        void onTextReceived(String sender, String text);
        void onFileReceived(File savedFile);
    }

    private static final LanQuickTransferEngine INSTANCE = new LanQuickTransferEngine();
    public static LanQuickTransferEngine getInstance() { return INSTANCE; }

    private final AtomicBoolean running = new AtomicBoolean(false);
    private ServerSocket tcpServer;
    private DatagramSocket udpSocket;
    private ExecutorService pool;
    private volatile int activePort = DEFAULT_TRANSFER_PORT;
    private volatile String pairPin = "";
    private volatile String deviceName = Build.MODEL != null ? Build.MODEL : "Android";
    private volatile File receiveDir;
    private volatile String lastReceivedText = "";
    private volatile String lastReceivedTextSender = "";
    private final Map<String, PeerDevice> peers = new LinkedHashMap<>();
    private final Deque<TransferLogItem> history = new ArrayDeque<>();
    private final List<EventListener> listeners = new ArrayList<>();

    private LanQuickTransferEngine() {
        pairPin = generatePin();
    }

    public synchronized void addListener(EventListener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public synchronized void removeListener(EventListener l) {
        listeners.remove(l);
    }

    public boolean isRunning() { return running.get(); }
    public int getActivePort() { return activePort; }
    public String getPairPin() { return pairPin; }
    public String getDeviceName() { return deviceName; }
    public String getLastReceivedText() { return lastReceivedText; }
    public String getLastReceivedTextSender() { return lastReceivedTextSender; }

    public void setDeviceName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.deviceName = name.trim().replace("|", "_");
        }
    }

    public void setPairPin(String pin) {
        if (pin != null) {
            this.pairPin = pin.trim();
            notifyUpdated();
        }
    }

    public void regeneratePin() {
        this.pairPin = generatePin();
        notifyUpdated();
    }

    public synchronized List<PeerDevice> getPeers() {
        long cutoff = System.currentTimeMillis() - 45_000L;
        peers.entrySet().removeIf(e -> e.getValue().lastSeenMs < cutoff);
        return new ArrayList<>(peers.values());
    }

    public synchronized List<TransferLogItem> getHistory() {
        return new ArrayList<>(history);
    }

    public synchronized void clearHistory() {
        history.clear();
        notifyUpdated();
    }

    public synchronized boolean start(File targetReceiveDir) {
        if (running.get()) return true;
        this.receiveDir = targetReceiveDir;
        if (this.receiveDir != null && !this.receiveDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            this.receiveDir.mkdirs();
        }
        try {
            try {
                tcpServer = new ServerSocket(DEFAULT_TRANSFER_PORT);
            } catch (IOException busy) {
                tcpServer = new ServerSocket(0);
            }
            activePort = tcpServer.getLocalPort();
            running.set(true);
            pool = Executors.newCachedThreadPool();

            addLog("SYS", "INFO", "Quick Transfer listening on " + LanWebServerEngine.getLocalIpAddress() + ":" + activePort, "");

            // TCP Receiver Loop
            pool.submit(() -> {
                while (running.get() && tcpServer != null && !tcpServer.isClosed()) {
                    try {
                        Socket s = tcpServer.accept();
                        s.setSoTimeout(30_000);
                        pool.submit(() -> handleIncoming(s));
                    } catch (IOException ignored) {
                        break;
                    }
                }
            });

            // UDP Discovery Listener
            pool.submit(this::runDiscoveryListener);
            // Send initial broadcast beacon
            broadcastPresenceAsync();
            notifyUpdated();
            return true;
        } catch (IOException e) {
            running.set(false);
            addLog("SYS", "INFO", "Start failed: " + e.getMessage(), "");
            notifyUpdated();
            return false;
        }
    }

    public synchronized void stop() {
        running.set(false);
        if (tcpServer != null) {
            try { tcpServer.close(); } catch (IOException ignored) {}
            tcpServer = null;
        }
        if (udpSocket != null) {
            udpSocket.close();
            udpSocket = null;
        }
        if (pool != null) {
            pool.shutdownNow();
            pool = null;
        }
        addLog("SYS", "INFO", "Quick Transfer stopped", "");
        notifyUpdated();
    }

    public void broadcastPresenceAsync() {
        new Thread(() -> {
            try (DatagramSocket ds = new DatagramSocket()) {
                ds.setBroadcast(true);
                String payload = BEACON_PREFIX + deviceName + "|" + activePort;
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                DatagramPacket pkt = new DatagramPacket(
                        bytes, bytes.length, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT
                );
                ds.send(pkt);
            } catch (Throwable ignored) {
            }
        }, "qt-beacon").start();
    }

    private void runDiscoveryListener() {
        try {
            udpSocket = new DatagramSocket(null);
            udpSocket.setReuseAddress(true);
            udpSocket.bind(new InetSocketAddress(DISCOVERY_PORT));
            udpSocket.setBroadcast(true);
            byte[] buf = new byte[512];
            String myIp = LanWebServerEngine.getLocalIpAddress();
            while (running.get() && udpSocket != null && !udpSocket.isClosed()) {
                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                udpSocket.receive(pkt);
                String msg = new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8).trim();
                String senderIp = pkt.getAddress() != null ? pkt.getAddress().getHostAddress() : "";
                if (senderIp == null || senderIp.isEmpty() || senderIp.equals(myIp)) continue;
                if (msg.startsWith(BEACON_PREFIX)) {
                    String[] parts = msg.substring(BEACON_PREFIX.length()).split("\\|");
                    if (parts.length >= 2) {
                        String peerName = parts[0];
                        int peerPort = DEFAULT_TRANSFER_PORT;
                        try { peerPort = Integer.parseInt(parts[1]); } catch (NumberFormatException ignored) {}
                        synchronized (this) {
                            peers.put(senderIp + ":" + peerPort,
                                    new PeerDevice(peerName, senderIp, peerPort, System.currentTimeMillis()));
                        }
                        notifyUpdated();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void handleIncoming(Socket socket) {
        try (Socket s = socket;
             InputStream in = new BufferedInputStream(s.getInputStream());
             OutputStream out = new BufferedOutputStream(s.getOutputStream())) {
            String reqLine = readLine(in);
            if (reqLine == null || reqLine.isEmpty()) return;
            String[] parts = reqLine.split(" ");
            if (parts.length < 2) {
                writeHttp(out, 400, "Bad Request");
                return;
            }
            String method = parts[0].toUpperCase(Locale.US);
            String rawTarget = parts[1];
            String query = "";
            int q = rawTarget.indexOf('?');
            if (q >= 0) {
                query = rawTarget.substring(q + 1);
                rawTarget = rawTarget.substring(0, q);
            }

            long contentLength = 0L;
            String hdr;
            int count = 0;
            String pinHeader = "";
            String senderHeader = "";
            while ((hdr = readLine(in)) != null && !hdr.isEmpty() && count++ < 48) {
                String lower = hdr.toLowerCase(Locale.US);
                if (lower.startsWith("content-length:")) {
                    try { contentLength = Long.parseLong(hdr.substring(15).trim()); } catch (NumberFormatException ignored) {}
                } else if (lower.startsWith("x-qt-pin:")) {
                    pinHeader = hdr.substring(9).trim();
                } else if (lower.startsWith("x-qt-sender:")) {
                    senderHeader = URLDecoder.decode(hdr.substring(12).trim(), "UTF-8");
                }
            }

            if ("/qt/ping".equals(rawTarget) && "GET".equals(method)) {
                String json = new JSONObject()
                        .put("ok", true)
                        .put("device", deviceName)
                        .put("port", activePort)
                        .toString();
                writeHttp(out, 200, json);
                return;
            }

            if (!pairPin.isEmpty() && !pairPin.equals(pinHeader)) {
                writeHttp(out, 401, "Invalid pairing PIN");
                addLog("SYS", "INFO", "Rejected transfer from " + s.getInetAddress().getHostAddress() + " (wrong PIN)", "");
                notifyUpdated();
                return;
            }

            String sender = senderHeader.isEmpty() ? s.getInetAddress().getHostAddress() : senderHeader;

            if ("/qt/text".equals(rawTarget) && "POST".equals(method)) {
                if (contentLength < 0 || contentLength > 2 * 1024 * 1024) {
                    writeHttp(out, 413, "Text payload too large");
                    return;
                }
                ByteArrayOutputStream baos = new ByteArrayOutputStream((int) Math.min(contentLength, 65536));
                byte[] buf = new byte[8192];
                long rem = contentLength;
                while (rem > 0) {
                    int n = in.read(buf, 0, (int) Math.min(buf.length, rem));
                    if (n < 0) break;
                    baos.write(buf, 0, n);
                    rem -= n;
                }
                String text = baos.toString(StandardCharsets.UTF_8.name());
                lastReceivedText = text;
                lastReceivedTextSender = sender;
                String preview = text.replace('\n', ' ').trim();
                if (preview.length() > 64) preview = preview.substring(0, 64) + "...";
                addLog("IN", "TEXT", "From " + sender + ": " + preview, "");
                writeHttp(out, 200, "{\"ok\":true}");
                notifyTextReceived(sender, text);
                return;
            }

            if ("/qt/file".equals(rawTarget) && "POST".equals(method)) {
                if (contentLength < 0 || contentLength > MAX_FILE_BYTES) {
                    writeHttp(out, 413, "File exceeds 128 MB limit");
                    return;
                }
                String rawName = extractParam(query, "name");
                if (rawName.isEmpty()) rawName = "received_" + System.currentTimeMillis() + ".bin";
                String safeName = new File(rawName).getName().replaceAll("[\\\\/:*?\"<>|\\0]", "_");
                if (safeName.isEmpty() || ".".equals(safeName) || "..".equals(safeName)) {
                    safeName = "received_" + System.currentTimeMillis() + ".bin";
                }
                File dir = receiveDir != null ? receiveDir : new File("/storage/emulated/0/Download/ApkSplitTransfer");
                if (!dir.exists()) dir.mkdirs();
                File target = WorkspaceStorageEngine.uniqueTargetFile(new File(dir, safeName));
                String canonDir = dir.getCanonicalPath();
                if (!target.getCanonicalPath().startsWith(canonDir + File.separator)) {
                    writeHttp(out, 403, "Forbidden target path");
                    return;
                }
                long written = 0L;
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    byte[] buf = new byte[64 * 1024];
                    long rem = contentLength;
                    while (rem > 0) {
                        int n = in.read(buf, 0, (int) Math.min(buf.length, rem));
                        if (n < 0) break;
                        fos.write(buf, 0, n);
                        rem -= n;
                        written += n;
                    }
                    fos.flush();
                }
                addLog("IN", "FILE", "Received " + target.getName() + " (" + written + " B) from " + sender, target.getAbsolutePath());
                writeHttp(out, 200, "{\"ok\":true,\"bytes\":" + written + "}");
                notifyFileReceived(target);
                return;
            }

            writeHttp(out, 404, "Not Found");
        } catch (Throwable ignored) {
        }
    }

    public SendResult sendText(String targetIp, int port, String pin, String text) {
        if (targetIp == null || targetIp.trim().isEmpty()) {
            return new SendResult(false, "Target IP is empty");
        }
        if (text == null || text.isEmpty()) {
            return new SendResult(false, "Text is empty");
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(targetIp.trim(), port), 5000);
            socket.setSoTimeout(15000);
            byte[] payload = text.getBytes(StandardCharsets.UTF_8);
            OutputStream out = new BufferedOutputStream(socket.getOutputStream());
            String hdr = "POST /qt/text HTTP/1.1\r\n"
                    + "Host: " + targetIp.trim() + ":" + port + "\r\n"
                    + "Content-Type: text/plain; charset=utf-8\r\n"
                    + "X-QT-Pin: " + (pin == null ? "" : pin.trim()) + "\r\n"
                    + "X-QT-Sender: " + URLEncoder.encode(deviceName, "UTF-8") + "\r\n"
                    + "Content-Length: " + payload.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(hdr.getBytes(StandardCharsets.US_ASCII));
            out.write(payload);
            out.flush();

            String status = readLine(socket.getInputStream());
            if (status != null && status.contains(" 200 ")) {
                addLog("OUT", "TEXT", "Sent " + payload.length + " B text to " + targetIp + ":" + port, "");
                notifyUpdated();
                return new SendResult(true, "Text sent to " + targetIp + ":" + port);
            }
            return new SendResult(false, "Receiver rejected: " + (status == null ? "no response" : status));
        } catch (Exception e) {
            return new SendResult(false, "Send failed: " + e.getMessage());
        }
    }

    public SendResult sendFile(String targetIp, int port, String pin, File file) {
        if (targetIp == null || targetIp.trim().isEmpty()) {
            return new SendResult(false, "Target IP is empty");
        }
        if (file == null || !file.isFile()) {
            return new SendResult(false, "File not found");
        }
        if (file.length() > MAX_FILE_BYTES) {
            return new SendResult(false, "File exceeds 128 MB limit");
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(targetIp.trim(), port), 5000);
            socket.setSoTimeout(30000);
            OutputStream out = new BufferedOutputStream(socket.getOutputStream(), 64 * 1024);
            String encodedName = URLEncoder.encode(file.getName(), "UTF-8");
            String hdr = "POST /qt/file?name=" + encodedName + " HTTP/1.1\r\n"
                    + "Host: " + targetIp.trim() + ":" + port + "\r\n"
                    + "Content-Type: application/octet-stream\r\n"
                    + "X-QT-Pin: " + (pin == null ? "" : pin.trim()) + "\r\n"
                    + "X-QT-Sender: " + URLEncoder.encode(deviceName, "UTF-8") + "\r\n"
                    + "Content-Length: " + file.length() + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(hdr.getBytes(StandardCharsets.US_ASCII));
            try (InputStream fis = new BufferedInputStream(new FileInputStream(file), 64 * 1024)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = fis.read(buf)) > 0) out.write(buf, 0, n);
            }
            out.flush();

            String status = readLine(socket.getInputStream());
            if (status != null && status.contains(" 200 ")) {
                addLog("OUT", "FILE", "Sent " + file.getName() + " (" + file.length() + " B) to " + targetIp + ":" + port, file.getAbsolutePath());
                notifyUpdated();
                return new SendResult(true, "Sent " + file.getName() + " to " + targetIp + ":" + port);
            }
            return new SendResult(false, "Receiver rejected: " + (status == null ? "no response" : status));
        } catch (Exception e) {
            return new SendResult(false, "Send failed: " + e.getMessage());
        }
    }

    private synchronized void addLog(String dir, String kind, String summary, String targetPath) {
        history.addFirst(new TransferLogItem(TIME_FMT.format(new Date()), dir, kind, summary, targetPath));
        while (history.size() > MAX_HISTORY) history.removeLast();
    }

    private void notifyUpdated() {
        List<EventListener> copy;
        synchronized (this) { copy = new ArrayList<>(listeners); }
        for (EventListener l : copy) l.onStateUpdated();
    }

    private void notifyTextReceived(String sender, String text) {
        List<EventListener> copy;
        synchronized (this) { copy = new ArrayList<>(listeners); }
        for (EventListener l : copy) {
            l.onStateUpdated();
            l.onTextReceived(sender, text);
        }
    }

    private void notifyFileReceived(File file) {
        List<EventListener> copy;
        synchronized (this) { copy = new ArrayList<>(listeners); }
        for (EventListener l : copy) {
            l.onStateUpdated();
            l.onFileReceived(file);
        }
    }

    private static String generatePin() {
        int val = 1000 + new SecureRandom().nextInt(9000);
        return String.valueOf(val);
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(64);
        int b;
        int prev = -1;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') baos.write(b);
            prev = b;
        }
        if (b == -1 && baos.size() == 0 && prev == -1) return null;
        return baos.toString(StandardCharsets.UTF_8.name());
    }

    private static void writeHttp(OutputStream out, int code, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        String msg = code == 200 ? "OK" : (code == 401 ? "Unauthorized" : "Error");
        String hdr = "HTTP/1.1 " + code + " " + msg + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + b.length + "\r\nConnection: close\r\n\r\n";
        out.write(hdr.getBytes(StandardCharsets.US_ASCII));
        out.write(b);
        out.flush();
    }

    private static String extractParam(String query, String key) {
        if (query == null || query.isEmpty()) return "";
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equals(key)) {
                try {
                    return URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                } catch (Exception ignored) {
                    return "";
                }
            }
        }
        return "";
    }
}
