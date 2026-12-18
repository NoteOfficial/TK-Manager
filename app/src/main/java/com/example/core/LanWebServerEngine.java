package com.example.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight on-device LAN HTTP file server for Remote Management of TK Managerv0 workspace.
 */
public final class LanWebServerEngine {

    public interface StatusListener {
        void onStateChanged(boolean running, String url, int requestCount, String lastLog);
    }

    private ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger requests = new AtomicInteger(0);
    private ExecutorService executor;
    private File rootDir;
    private StatusListener listener;

    public synchronized boolean start(File workspaceRoot, int port, StatusListener statusListener) {
        if (running.get()) return true;
        this.rootDir = workspaceRoot;
        this.listener = statusListener;
        try {
            serverSocket = new ServerSocket(port);
            running.set(true);
            executor = Executors.newCachedThreadPool();
            String url = "http://" + getLocalIpAddress() + ":" + serverSocket.getLocalPort() + "/";
            notifyListener(url, "LAN HTTP server listening on " + url);

            executor.submit(() -> {
                while (running.get() && serverSocket != null && !serverSocket.isClosed()) {
                    try {
                        Socket client = serverSocket.accept();
                        executor.submit(() -> handleClient(client, url));
                    } catch (IOException ignored) {
                        break;
                    }
                }
            });
            return true;
        } catch (IOException e) {
            running.set(false);
            notifyListener("", "Failed starting server: " + e.getMessage());
            return false;
        }
    }

    public synchronized void stop() {
        running.set(false);
        if (serverSocket != null) {
            try { serverSocket.close(); } catch (IOException ignored) {}
            serverSocket = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        notifyListener("", "Remote Management server stopped");
    }

    public boolean isRunning() {
        return running.get();
    }

    private void handleClient(Socket socket, String baseUrl) {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = new BufferedOutputStream(s.getOutputStream())) {

            String reqLine = in.readLine();
            if (reqLine == null || reqLine.isEmpty()) return;
            String[] parts = reqLine.split(" ");
            String rawPath = parts.length >= 2 ? parts[1] : "/";
            int q = rawPath.indexOf('?');
            if (q >= 0) rawPath = rawPath.substring(0, q);
            String decoded = URLDecoder.decode(rawPath, "UTF-8");

            File target = new File(rootDir, decoded.startsWith("/") ? decoded.substring(1) : decoded);
            String canonicalRoot = rootDir.getCanonicalPath();
            if (!target.getCanonicalPath().startsWith(canonicalRoot)) {
                sendText(out, 403, "403 Forbidden");
                return;
            }
            int count = requests.incrementAndGet();
            notifyListener(baseUrl, "GET " + decoded);

            if (!target.exists()) {
                sendText(out, 404, "404 Not Found: " + decoded);
                return;
            }
            if (target.isDirectory()) {
                StringBuilder html = new StringBuilder();
                html.append("<!DOCTYPE html><html><head><meta charset='utf-8'><title>ApkSplit dev Remote</title>")
                        .append("<style>body{background:#070B14;color:#EAF2FF;font-family:monospace;padding:20px}a{color:#00E5FF;text-decoration:none;display:block;padding:6px 0;border-bottom:1px solid #1E293B}</style></head><body>")
                        .append("<h2>TK Managerv0 Remote Explorer</h2><p>Path: ").append(escapeHtml(target.getAbsolutePath())).append("</p>");
                if (!target.getCanonicalPath().equals(canonicalRoot)) {
                    String parentRel = target.getParentFile().getCanonicalPath().substring(canonicalRoot.length());
                    if (parentRel.isEmpty()) parentRel = "/";
                    html.append("<a href='").append(parentRel).append("'>[..] Parent Directory</a>");
                }
                File[] files = target.listFiles();
                if (files != null) {
                    for (File f : files) {
                        String rel = f.getCanonicalPath().substring(canonicalRoot.length()).replace(File.separatorChar, '/');
                        if (!rel.startsWith("/")) rel = "/" + rel;
                        String encodedHref = encodePathSegments(rel);
                        html.append("<a href='").append(encodedHref).append("'>")
                                .append(f.isDirectory() ? "[DIR] " : "[FILE] ")
                                .append(escapeHtml(f.getName()))
                                .append(f.isDirectory() ? "" : " (" + f.length() + " B)")
                                .append("</a>");
                    }
                }
                html.append("</body></html>");
                byte[] body = html.toString().getBytes(StandardCharsets.UTF_8);
                String headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
                out.write(headers.getBytes(StandardCharsets.US_ASCII));
                out.write(body);
                out.flush();
            } else {
                String headers = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: "
                        + target.length() + "\r\nContent-Disposition: attachment; filename=\""
                        + target.getName().replace("\"", "") + "\"\r\nConnection: close\r\n\r\n";
                out.write(headers.getBytes(StandardCharsets.US_ASCII));
                try (BufferedInputStream fis = new BufferedInputStream(new FileInputStream(target))) {
                    byte[] buf = new byte[16384];
                    int r;
                    while ((r = fis.read(buf)) != -1) out.write(buf, 0, r);
                }
                out.flush();
            }
        } catch (Throwable ignored) {
        }
    }

    private void sendText(OutputStream out, int code, String msg) throws IOException {
        byte[] body = msg.getBytes(StandardCharsets.UTF_8);
        String hdr = "HTTP/1.1 " + code + " Error\r\nContent-Type: text/plain\r\nContent-Length: " + body.length + "\r\n\r\n";
        out.write(hdr.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private void notifyListener(String url, String log) {
        if (listener != null) {
            listener.onStateChanged(running.get(), url, requests.get(), log);
        }
    }

    private static String encodePathSegments(String path) {
        String[] parts = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            try {
                sb.append('/').append(URLEncoder.encode(p, "UTF-8").replace("+", "%20"));
            } catch (Exception e) {
                sb.append('/').append(p);
            }
        }
        return sb.length() == 0 ? "/" : sb.toString();
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            for (NetworkInterface ni : Collections.list(nis)) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "127.0.0.1";
    }
}
