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
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Hardened on-device LAN HTTP file server for Remote Management of TK Managerv0 workspace.
 * Enforces per-session token authentication, canonical path confinement, keystore exclusion,
 * HTML/attribute escaping, CRLF header sanitization, and socket timeouts.
 */
public final class LanWebServerEngine {

    public interface StatusListener {
        void onStateChanged(boolean running, String url, int requestCount, String lastLog);
    }

    private static final String SESSION_COOKIE_NAME = "tk_remote_session";

    private ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger requests = new AtomicInteger(0);
    private ExecutorService executor;
    private File rootDir;
    private StatusListener listener;
    private volatile String sessionToken = "";

    public synchronized boolean start(File workspaceRoot, int port, StatusListener statusListener) {
        if (running.get()) return true;
        this.rootDir = workspaceRoot;
        this.listener = statusListener;
        this.sessionToken = generateSessionToken();
        try {
            serverSocket = new ServerSocket(port);
            running.set(true);
            executor = Executors.newCachedThreadPool();
            String url = "http://" + getLocalIpAddress() + ":" + serverSocket.getLocalPort()
                    + "/?token=" + sessionToken;
            notifyListener(url, "LAN HTTP server listening (token-protected)");

            executor.submit(() -> {
                while (running.get() && serverSocket != null && !serverSocket.isClosed()) {
                    try {
                        Socket client = serverSocket.accept();
                        client.setSoTimeout(10_000);
                        executor.submit(() -> handleClient(client, url));
                    } catch (IOException ignored) {
                        break;
                    }
                }
            });
            return true;
        } catch (IOException e) {
            running.set(false);
            sessionToken = "";
            notifyListener("", "Failed starting server: " + e.getMessage());
            return false;
        }
    }

    public synchronized void stop() {
        running.set(false);
        sessionToken = "";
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

    public String getSessionToken() {
        return sessionToken;
    }

    public int getLocalPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : -1;
    }

    static boolean isSensitiveWorkspacePath(String canonicalRoot, String canonicalTarget) {
        if (canonicalTarget == null || canonicalRoot == null) return true;
        String rel = canonicalTarget.equals(canonicalRoot)
                ? ""
                : canonicalTarget.substring(Math.min(canonicalTarget.length(), canonicalRoot.length()));
        String norm = rel.replace(File.separatorChar, '/').toLowerCase(Locale.US);
        if (norm.startsWith("/")) norm = norm.substring(1);
        if (norm.equals("keystore") || norm.startsWith("keystore/")
                || norm.equals("keys") || norm.startsWith("keys/")
                || norm.equals(".recycle") || norm.startsWith(".recycle/")) {
            return true;
        }
        return norm.endsWith(".pk8") || norm.endsWith(".der")
                || norm.endsWith(".jks") || norm.endsWith(".keystore")
                || norm.endsWith(".bks") || norm.endsWith(".meta");
    }

    static boolean isInsideRoot(String canonicalRoot, String canonicalTarget) {
        return canonicalTarget.equals(canonicalRoot)
                || canonicalTarget.startsWith(canonicalRoot + File.separator);
    }

    private void handleClient(Socket socket, String baseUrl) {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = new BufferedOutputStream(s.getOutputStream())) {

            String reqLine = in.readLine();
            if (reqLine == null || reqLine.isEmpty()) return;
            String[] parts = reqLine.split(" ");
            if (parts.length < 2) {
                sendText(out, 400, "400 Bad Request");
                return;
            }
            String method = parts[0].toUpperCase(Locale.US);
            if (!"GET".equals(method) && !"HEAD".equals(method)) {
                sendText(out, 405, "405 Method Not Allowed");
                return;
            }

            String authHeader = "";
            String cookieHeader = "";
            String hdrLine;
            int headerLines = 0;
            while ((hdrLine = in.readLine()) != null && !hdrLine.isEmpty() && headerLines++ < 64) {
                String lowerHdr = hdrLine.toLowerCase(Locale.US);
                if (lowerHdr.startsWith("authorization:")) {
                    authHeader = hdrLine.substring("authorization:".length()).trim();
                } else if (lowerHdr.startsWith("cookie:")) {
                    cookieHeader = hdrLine.substring("cookie:".length()).trim();
                }
            }

            String rawTarget = parts[1];
            String query = "";
            int q = rawTarget.indexOf('?');
            if (q >= 0) {
                query = rawTarget.substring(q + 1);
                rawTarget = rawTarget.substring(0, q);
            }

            String queryToken = extractQueryParam(query, "token");
            String bearerToken = authHeader.toLowerCase(Locale.US).startsWith("bearer ")
                    ? authHeader.substring(7).trim()
                    : "";
            String cookieToken = extractCookieValue(cookieHeader, SESSION_COOKIE_NAME);

            boolean authenticated = constantTimeEquals(sessionToken, queryToken)
                    || constantTimeEquals(sessionToken, bearerToken)
                    || constantTimeEquals(sessionToken, cookieToken);
            if (!authenticated) {
                sendText(out, 401, "401 Unauthorized: Valid session token required");
                return;
            }

            String decoded = URLDecoder.decode(rawTarget, "UTF-8");
            if (decoded.indexOf('\0') >= 0) {
                sendText(out, 400, "400 Invalid Path");
                return;
            }

            File target = new File(rootDir, decoded.startsWith("/") ? decoded.substring(1) : decoded);
            String canonicalRoot = rootDir.getCanonicalPath();
            String canonicalTarget = target.getCanonicalPath();
            if (!isInsideRoot(canonicalRoot, canonicalTarget) || isSensitiveWorkspacePath(canonicalRoot, canonicalTarget)) {
                sendText(out, 403, "403 Forbidden");
                return;
            }

            requests.incrementAndGet();
            notifyListener(baseUrl, method + " " + decoded);

            if (!target.exists()) {
                sendText(out, 404, "404 Not Found");
                return;
            }

            String setCookieHeader = !queryToken.isEmpty()
                    ? "Set-Cookie: " + SESSION_COOKIE_NAME + "=" + sessionToken + "; HttpOnly; SameSite=Strict; Path=/\r\n"
                    : "";

            if (target.isDirectory()) {
                StringBuilder html = new StringBuilder();
                html.append("<!DOCTYPE html><html><head><meta charset='utf-8'><title>ApkSplit dev Remote</title>")
                        .append("<style>body{background:#070B14;color:#EAF2FF;font-family:monospace;padding:20px}a{color:#00E5FF;text-decoration:none;display:block;padding:6px 0;border-bottom:1px solid #1E293B}</style></head><body>")
                        .append("<h2>TK Managerv0 Remote Explorer</h2><p>Path: ")
                        .append(escapeHtml(decoded.isEmpty() ? "/" : decoded))
                        .append("</p>");
                if (!canonicalTarget.equals(canonicalRoot)) {
                    File parent = target.getParentFile();
                    String parentCanon = parent != null ? parent.getCanonicalPath() : canonicalRoot;
                    String parentRel = parentCanon.length() > canonicalRoot.length()
                            ? parentCanon.substring(canonicalRoot.length()).replace(File.separatorChar, '/')
                            : "/";
                    if (!parentRel.startsWith("/")) parentRel = "/" + parentRel;
                    html.append("<a href='").append(escapeHtml(encodePathSegments(parentRel)))
                            .append("'>[..] Parent Directory</a>");
                }
                File[] files = target.listFiles();
                if (files != null) {
                    for (File f : files) {
                        String childCanon = f.getCanonicalPath();
                        if (!isInsideRoot(canonicalRoot, childCanon) || isSensitiveWorkspacePath(canonicalRoot, childCanon)) {
                            continue;
                        }
                        String rel = childCanon.substring(canonicalRoot.length()).replace(File.separatorChar, '/');
                        if (!rel.startsWith("/")) rel = "/" + rel;
                        String encodedHref = escapeHtml(encodePathSegments(rel));
                        html.append("<a href='").append(encodedHref).append("'>")
                                .append(f.isDirectory() ? "[DIR] " : "[FILE] ")
                                .append(escapeHtml(f.getName()))
                                .append(f.isDirectory() ? "" : " (" + f.length() + " B)")
                                .append("</a>");
                    }
                }
                html.append("</body></html>");
                byte[] body = html.toString().getBytes(StandardCharsets.UTF_8);
                String headers = "HTTP/1.1 200 OK\r\n"
                        + "Content-Type: text/html; charset=utf-8\r\n"
                        + "X-Content-Type-Options: nosniff\r\n"
                        + "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'\r\n"
                        + "Cache-Control: no-store\r\n"
                        + setCookieHeader
                        + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
                out.write(headers.getBytes(StandardCharsets.US_ASCII));
                if (!"HEAD".equals(method)) {
                    out.write(body);
                }
                out.flush();
            } else {
                String safeFilename = target.getName()
                        .replace("\r", "")
                        .replace("\n", "")
                        .replace("\"", "")
                        .replace(";", "_")
                        .replace("\\", "_");
                String headers = "HTTP/1.1 200 OK\r\n"
                        + "Content-Type: application/octet-stream\r\n"
                        + "X-Content-Type-Options: nosniff\r\n"
                        + "Cache-Control: no-store\r\n"
                        + setCookieHeader
                        + "Content-Length: " + target.length() + "\r\n"
                        + "Content-Disposition: attachment; filename=\"" + safeFilename + "\"\r\n"
                        + "Connection: close\r\n\r\n";
                out.write(headers.getBytes(StandardCharsets.US_ASCII));
                if (!"HEAD".equals(method)) {
                    try (BufferedInputStream fis = new BufferedInputStream(new FileInputStream(target))) {
                        byte[] buf = new byte[65536];
                        int r;
                        while ((r = fis.read(buf)) != -1) out.write(buf, 0, r);
                    }
                }
                out.flush();
            }
        } catch (Throwable ignored) {
        }
    }

    private void sendText(OutputStream out, int code, String msg) throws IOException {
        byte[] body = msg.getBytes(StandardCharsets.UTF_8);
        String hdr = "HTTP/1.1 " + code + " Error\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Cache-Control: no-store\r\n"
                + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
        out.write(hdr.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private void notifyListener(String url, String log) {
        if (listener != null) {
            listener.onStateChanged(running.get(), url, requests.get(), log);
        }
    }

    private static String generateSessionToken() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return WorkspaceStorageEngine.toHex(bytes);
    }

    private static boolean constantTimeEquals(String expected, String provided) {
        if (expected == null || expected.isEmpty() || provided == null || provided.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String extractQueryParam(String query, String key) {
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

    private static String extractCookieValue(String cookieHeader, String key) {
        if (cookieHeader == null || cookieHeader.isEmpty()) return "";
        for (String part : cookieHeader.split(";")) {
            String trimmed = part.trim();
            int eq = trimmed.indexOf('=');
            if (eq > 0 && trimmed.substring(0, eq).trim().equals(key)) {
                return trimmed.substring(eq + 1).trim();
            }
        }
        return "";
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
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;");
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
