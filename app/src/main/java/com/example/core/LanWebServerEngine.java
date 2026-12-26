package com.example.core;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import org.json.JSONArray;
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
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Hardened on-device LAN HTTP file server + MCP service.
 * Features:
 *  - Per-session token authentication + canonical workspace path confinement + keystore exclusion
 *  - Real-time ring-buffer logging
 *  - MCP endpoints: GET /mcp/tools, POST /mcp/call (list_installed_apps, arsc_delete_entry, list_dir, read_file)
 *  - Token-reduced compact JSON output + pagination/byte-sliced reads
 *  - HTTP file transfer: GET /files/download?path=... & POST /files/upload?path=...
 */
public final class LanWebServerEngine {

    public interface StatusListener {
        void onStateChanged(boolean running, String url, int requestCount, String lastLog);
    }

    private static final String SESSION_COOKIE_NAME = "tk_remote_session";
    private static final int MAX_LOG_LINES = 160;
    private static final int MAX_UPLOAD_BYTES = 64 * 1024 * 1024;
    private static final SimpleDateFormat LOG_TIME = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private ServerSocket serverSocket;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger requests = new AtomicInteger(0);
    private final Deque<String> recentLogs = new ArrayDeque<>();
    private ExecutorService executor;
    private File rootDir;
    private Context appContext;
    private StatusListener listener;
    public static final String[] ALL_MCP_TOOLS = new String[]{
            "list_installed_apps",
            "arsc_delete_entry",
            "list_dir",
            "read_file",
            "transfer_info",
            "device_info",
            "text_search_replace",
            "hex_search_replace",
            "apk_session_diff",
            "so_pseudocode",
            "smali_batch_replace",
            "flutter_dart_edit"
    };

    private volatile java.util.Set<String> disabledTools = Collections.emptySet();
    private volatile List<String> bookmarks = Collections.emptyList();
    private volatile boolean darkWebTheme = true;
    private volatile String sessionDiffSummary = "No active APK modification session diff recorded.";
    private volatile String sessionToken = "";
    private volatile boolean compactMode = true;

    public void setAppContext(Context context) {
        this.appContext = context != null ? context.getApplicationContext() : null;
    }

    public void setCompactMode(boolean compact) {
        this.compactMode = compact;
    }

    public boolean isCompactMode() {
        return compactMode;
    }

    public void setDisabledTools(java.util.Set<String> disabled) {
        this.disabledTools = disabled == null ? Collections.emptySet() : new java.util.HashSet<>(disabled);
    }

    public void setBookmarks(List<String> list) {
        this.bookmarks = list == null ? Collections.emptyList() : new ArrayList<>(list);
    }

    public void setDarkWebTheme(boolean dark) {
        this.darkWebTheme = dark;
    }

    public void setSessionDiffSummary(String summary) {
        this.sessionDiffSummary = summary == null ? "" : summary;
    }

    public boolean isToolEnabled(String toolName) {
        return toolName != null && !disabledTools.contains(toolName);
    }

    /**
     * Properly accepts 1-3 character obfuscated/short Java/Smali class names (e.g. a, ab, abc, R, A$1).
     */
    public static boolean isValidShortClassName(String name) {
        if (name == null) return false;
        String clean = name.trim();
        if (clean.isEmpty()) return false;
        return clean.matches("^[A-Za-z_$][A-Za-z0-9_$.$/-]*;?$");
    }

    public synchronized List<String> getRecentLogs() {
        return new ArrayList<>(recentLogs);
    }

    public synchronized void clearLogs() {
        recentLogs.clear();
    }

    private synchronized void appendLog(String msg) {
        String line = "[" + LOG_TIME.format(new Date()) + "] " + msg;
        recentLogs.addFirst(line);
        while (recentLogs.size() > MAX_LOG_LINES) {
            recentLogs.removeLast();
        }
    }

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
            notifyListener(url, "MCP & LAN server started on port " + serverSocket.getLocalPort());

            executor.submit(() -> {
                while (running.get() && serverSocket != null && !serverSocket.isClosed()) {
                    try {
                        Socket client = serverSocket.accept();
                        client.setSoTimeout(15_000);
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
        notifyListener("", "Remote & MCP server stopped");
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
             InputStream rawIn = new BufferedInputStream(s.getInputStream());
             OutputStream out = new BufferedOutputStream(s.getOutputStream())) {

            String reqLine = readAsciiLine(rawIn);
            if (reqLine == null || reqLine.isEmpty()) return;
            String[] parts = reqLine.split(" ");
            if (parts.length < 2) {
                sendText(out, 400, "400 Bad Request");
                return;
            }
            String method = parts[0].toUpperCase(Locale.US);
            if (!"GET".equals(method) && !"HEAD".equals(method) && !"POST".equals(method)) {
                sendText(out, 405, "405 Method Not Allowed");
                return;
            }

            String authHeader = "";
            String cookieHeader = "";
            int contentLength = 0;
            String hdrLine;
            int headerLines = 0;
            while ((hdrLine = readAsciiLine(rawIn)) != null && !hdrLine.isEmpty() && headerLines++ < 64) {
                String lowerHdr = hdrLine.toLowerCase(Locale.US);
                if (lowerHdr.startsWith("authorization:")) {
                    authHeader = hdrLine.substring("authorization:".length()).trim();
                } else if (lowerHdr.startsWith("cookie:")) {
                    cookieHeader = hdrLine.substring("cookie:".length()).trim();
                } else if (lowerHdr.startsWith("content-length:")) {
                    try {
                        contentLength = Integer.parseInt(hdrLine.substring("content-length:".length()).trim());
                    } catch (NumberFormatException ignored) {}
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
                notifyListener(baseUrl, "401 Unauthorized " + method + " " + rawTarget);
                sendText(out, 401, "401 Unauthorized: Valid session token required");
                return;
            }

            String decoded = URLDecoder.decode(rawTarget, "UTF-8");
            if (decoded.indexOf('\0') >= 0) {
                sendText(out, 400, "400 Invalid Path");
                return;
            }

            requests.incrementAndGet();

            // MCP Service Routes
            if ("/mcp/tools".equals(decoded) && "GET".equals(method)) {
                notifyListener(baseUrl, "MCP GET /mcp/tools");
                sendJson(out, 200, buildMcpToolsJson());
                return;
            }
            if ("/mcp/logs".equals(decoded) && "GET".equals(method)) {
                JSONArray arr = new JSONArray(getRecentLogs());
                sendJson(out, 200, new JSONObject().put("logs", arr).toString());
                return;
            }
            if ("/mcp/call".equals(decoded) && "POST".equals(method)) {
                byte[] bodyBytes = readFixedBody(rawIn, Math.min(Math.max(contentLength, 0), 512 * 1024));
                String bodyText = new String(bodyBytes, StandardCharsets.UTF_8);
                String resp = handleMcpCall(bodyText, baseUrl);
                sendJson(out, 200, resp);
                return;
            }

            // Remote Management Bookmarks & Phone Clipboard Routes
            if ("/bookmarks".equals(decoded) && "GET".equals(method)) {
                JSONArray arr = new JSONArray(bookmarks);
                sendJson(out, 200, new JSONObject().put("ok", true).put("bookmarks", arr).toString());
                return;
            }
            if ("/clipboard".equals(decoded) && "GET".equals(method)) {
                String clip = readDeviceClipboard();
                sendJson(out, 200, new JSONObject().put("ok", true).put("text", clip).toString());
                return;
            }
            if ("/clipboard".equals(decoded) && "POST".equals(method)) {
                byte[] bodyBytes = readFixedBody(rawIn, Math.min(Math.max(contentLength, 0), 256 * 1024));
                String text = new String(bodyBytes, StandardCharsets.UTF_8);
                // Accept either JSON {"text":"..."} or raw plain text
                if (text.trim().startsWith("{")) {
                    try { text = new JSONObject(text).optString("text", text); } catch (Exception ignored) {}
                }
                boolean ok = writeDeviceClipboard(text);
                notifyListener(baseUrl, "CLIPBOARD SET (" + text.length() + " chars)");
                sendJson(out, 200, new JSONObject().put("ok", ok).put("length", text.length()).toString());
                return;
            }

            // HTTP File Transfer Routes
            if ("/files/download".equals(decoded) && ("GET".equals(method) || "HEAD".equals(method))) {
                String relPath = extractQueryParam(query, "path");
                File target = resolveSafeFile(relPath);
                if (target == null || !target.isFile()) {
                    sendText(out, target == null ? 403 : 404, target == null ? "403 Forbidden" : "404 File Not Found");
                    return;
                }
                notifyListener(baseUrl, "TRANSFER DOWNLOAD " + relPath + " (" + target.length() + " B)");
                streamFileDownload(out, target, method, "");
                return;
            }
            if ("/files/upload".equals(decoded) && "POST".equals(method)) {
                if (contentLength < 0 || contentLength > MAX_UPLOAD_BYTES) {
                    sendText(out, 413, "413 Payload Too Large (max 64 MB)");
                    return;
                }
                String relPath = extractQueryParam(query, "path");
                File target = resolveSafeFile(relPath);
                if (target == null || relPath.trim().isEmpty()) {
                    sendText(out, 403, "403 Invalid or Forbidden Upload Path");
                    return;
                }
                File parent = target.getParentFile();
                if (parent != null && !parent.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                }
                long written = 0L;
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    byte[] buf = new byte[32 * 1024];
                    int remaining = contentLength;
                    while (remaining > 0) {
                        int n = rawIn.read(buf, 0, Math.min(buf.length, remaining));
                        if (n < 0) break;
                        fos.write(buf, 0, n);
                        remaining -= n;
                        written += n;
                    }
                    fos.flush();
                }
                notifyListener(baseUrl, "TRANSFER UPLOAD " + relPath + " (" + written + " B)");
                JSONObject res = new JSONObject()
                        .put("ok", true)
                        .put("path", relPath)
                        .put("bytes", written);
                sendJson(out, 200, res.toString());
                return;
            }

            File target = resolveSafeFile(decoded.startsWith("/") ? decoded.substring(1) : decoded);
            if (target == null) {
                sendText(out, 403, "403 Forbidden");
                return;
            }
            String canonicalRoot = rootDir.getCanonicalPath();
            String canonicalTarget = target.getCanonicalPath();

            notifyListener(baseUrl, method + " " + decoded);
            if (!target.exists()) {
                sendText(out, 404, "404 Not Found");
                return;
            }

            String setCookieHeader = !queryToken.isEmpty()
                    ? "Set-Cookie: " + SESSION_COOKIE_NAME + "=" + sessionToken + "; HttpOnly; SameSite=Strict; Path=/\r\n"
                    : "";

            if (target.isDirectory()) {
                boolean dark = darkWebTheme;
                String bg = dark ? "#1E1F22" : "#F5F7FA";
                String card = dark ? "#2B2D30" : "#FFFFFF";
                String border = dark ? "#3C3F44" : "#D6DCE5";
                String text = dark ? "#EAECEF" : "#18202A";
                String muted = dark ? "#9AA0A6" : "#5A6577";
                String accent = dark ? "#3F8CFF" : "#1A67E0";
                String warn = dark ? "#E5A00D" : "#B4690E";

                StringBuilder html = new StringBuilder();
                html.append("<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>")
                        .append("<title>ApkSplit dev Remote &amp; MCP</title><style>")
                        .append("body{margin:0;background:").append(bg).append(";color:").append(text).append(";font-family:system-ui,monospace;font-size:13px}")
                        .append("header{background:").append(card).append(";border-bottom:1px solid ").append(border).append(";padding:12px 16px;display:flex;justify-content:space-between;align-items:center}")
                        .append(".wrap{max-width:980px;margin:0 auto;padding:12px 16px}")
                        .append(".grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:10px;margin-bottom:12px}")
                        .append(".panel{background:").append(card).append(";border:1px solid ").append(border).append(";border-radius:4px;padding:10px}")
                        .append("h3{margin:0 0 6px;font-size:12px;text-transform:uppercase;letter-spacing:.5px;color:").append(accent).append("}")
                        .append("a{color:").append(text).append(";text-decoration:none;display:block;padding:7px 8px;border-bottom:1px solid ").append(border).append("}")
                        .append("a:hover{background:").append(dark ? "#35373C" : "#EDF2F7").append("}")
                        .append(".bm a{color:").append(accent).append(";padding:4px 0;border:none}")
                        .append(".tip{color:").append(muted).append(";font-size:11px;line-height:1.5}")
                        .append("textarea{width:100%;box-sizing:border-box;background:").append(bg).append(";color:").append(text).append(";border:1px solid ").append(border).append(";border-radius:4px;padding:6px;font-family:monospace}")
                        .append("button{background:").append(accent).append(";color:#fff;border:none;border-radius:4px;padding:6px 10px;margin-top:6px;cursor:pointer;font-size:12px}")
                        .append(".badge{color:").append(warn).append(";font-size:11px}</style></head><body>")
                        .append("<header><strong>ApkSplit dev • HTTP Remote &amp; MCP</strong><span class='badge'>")
                        .append(escapeHtml(decoded.isEmpty() ? "/" : decoded)).append("</span></header><div class='wrap'>")
                        .append("<div class='grid'>")
                        // Bookmarks panel
                        .append("<div class='panel bm'><h3>Bookmarks</h3>");
                if (bookmarks.isEmpty()) {
                    html.append("<div class='tip'>No bookmarks saved yet.</div>");
                } else {
                    for (String bm : bookmarks) {
                        html.append("<div class='tip'>★ ").append(escapeHtml(bm)).append("</div>");
                    }
                }
                html.append("</div>")
                        // Phone Clipboard panel
                        .append("<div class='panel'><h3>Phone Clipboard</h3>")
                        .append("<textarea id='clipBox' rows='2' placeholder='Read or push text to phone clipboard...'></textarea>")
                        .append("<button onclick=\"fetch('/clipboard').then(r=>r.json()).then(d=>{document.getElementById('clipBox').value=d.text||''})\">Read</button> ")
                        .append("<button onclick=\"fetch('/clipboard',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({text:document.getElementById('clipBox').value})}).then(()=>alert('Copied to phone'))\">Push</button>")
                        .append("</div>")
                        // Operation Tips / Help panel
                        .append("<div class='panel'><h3>Operation Tips &amp; MCP</h3><div class='tip'>")
                        .append("• Download: <code>GET /files/download?path=...</code><br>")
                        .append("• Upload: <code>POST /files/upload?path=...</code><br>")
                        .append("• MCP Tools: <code>GET /mcp/tools</code> • <code>POST /mcp/call</code><br>")
                        .append("• Clipboard: <code>GET/POST /clipboard</code> • Bookmarks: <code>GET /bookmarks</code><br>")
                        .append("• Use Authorization: Bearer &lt;token&gt; for CLI/PC AI clients.")
                        .append("</div></div></div><div class='panel'><h3>Workspace Files</h3>");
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
                                .append(f.isDirectory() ? "" : " <span class='tip'>(" + f.length() + " B)</span>")
                                .append("</a>");
                    }
                }
                html.append("</div></div></body></html>");
                byte[] body = html.toString().getBytes(StandardCharsets.UTF_8);
                String headers = "HTTP/1.1 200 OK\r\n"
                        + "Content-Type: text/html; charset=utf-8\r\n"
                        + "X-Content-Type-Options: nosniff\r\n"
                        + "Content-Security-Policy: default-src 'self'; style-src 'unsafe-inline'; script-src 'unsafe-inline'\r\n"
                        + "Cache-Control: no-store\r\n"
                        + setCookieHeader
                        + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
                out.write(headers.getBytes(StandardCharsets.US_ASCII));
                if (!"HEAD".equals(method)) {
                    out.write(body);
                }
                out.flush();
            } else {
                streamFileDownload(out, target, method, setCookieHeader);
            }
        } catch (Throwable ignored) {
        }
    }

    private String buildMcpToolsJson() throws Exception {
        JSONArray tools = new JSONArray();
        addToolIfEnabled(tools, "list_installed_apps",
                "List installed Android apps with package name, version, and flags (compact pagination).",
                "includeSystem(bool), offset(int), limit(int)");
        addToolIfEnabled(tools, "arsc_delete_entry",
                "Safely delete an entry from resources.arsc inside workspace by hex ID or key name.",
                "path(string), resIdOrKey(string)");
        addToolIfEnabled(tools, "list_dir",
                "List workspace directory entries (compact token-optimized output).",
                "path(string), offset(int), limit(int)");
        addToolIfEnabled(tools, "read_file",
                "Read a byte-sliced text window from a workspace file to reduce AI token usage.",
                "path(string), offset(int), limit(int)");
        addToolIfEnabled(tools, "transfer_info",
                "Returns HTTP download/upload endpoints for PC AI file transfer.",
                "none");
        addToolIfEnabled(tools, "device_info",
                "Returns Android device model, SDK version, ABI list, CPU cores, and free storage.",
                "none");
        addToolIfEnabled(tools, "text_search_replace",
                "Search and optionally replace text inside a workspace file (supports short 1-3 char class/symbol names).",
                "path(string), find(string), replace(string, optional), regex(bool, optional)");
        addToolIfEnabled(tools, "hex_search_replace",
                "Search and optionally replace a hex byte pattern inside a workspace binary file (creates .bak).",
                "path(string), findHex(string), replaceHex(string, optional)");
        addToolIfEnabled(tools, "apk_session_diff",
                "Returns the latest APK modification session diff summary (and accepts short class names).",
                "className(string, optional)");
        addToolIfEnabled(tools, "so_pseudocode",
                "Disassembles an ELF .so shared library and returns pseudo-C decompilation and CFG summary.",
                "path(string), symbol(string, optional), maxLines(int, optional)");
        addToolIfEnabled(tools, "smali_batch_replace",
                "Performs batch search and replace across all .smali files inside a workspace folder (supports regex and dryRun).",
                "dir(string), find(string), replace(string), regex(bool, optional), dryRun(bool, optional)");
        addToolIfEnabled(tools, "flutter_dart_edit",
                "Inspects Flutter/Dart libapp.so snapshots or patches Dart/Flutter strings and project files.",
                "path(string), action(inspect|patch_so|replace_text), offset(long, optional), oldText(string, optional), newText(string, optional)");

        return new JSONObject()
                .put("service", "ApkSplit-dev-MCP")
                .put("version", "2.26.12")
                .put("compactMode", compactMode)
                .put("disabledCount", disabledTools.size())
                .put("tools", tools)
                .toString();
    }

    private void addToolIfEnabled(JSONArray tools, String name, String desc, String params) throws Exception {
        if (!isToolEnabled(name)) return;
        tools.put(new JSONObject().put("name", name).put("desc", desc).put("params", params));
    }

    private String handleMcpCall(String jsonBody, String baseUrl) throws Exception {
        JSONObject req = new JSONObject(jsonBody);
        String name = req.optString("name", "");
        JSONObject args = req.optJSONObject("arguments");
        if (args == null) args = new JSONObject();

        notifyListener(baseUrl, "MCP CALL " + name + (compactMode ? " [compact]" : ""));
        if (!isToolEnabled(name)) {
            return new JSONObject().put("ok", false).put("error", "Tool disabled in MCP Settings: " + name).toString();
        }

        switch (name) {
            case "list_installed_apps": {
                if (appContext == null) {
                    return new JSONObject().put("error", "Package context unavailable").toString();
                }
                boolean includeSys = args.optBoolean("includeSystem", false);
                int offset = Math.max(0, args.optInt("offset", 0));
                int limit = Math.max(1, Math.min(200, args.optInt("limit", compactMode ? 40 : 120)));
                PackageManager pm = appContext.getPackageManager();
                List<PackageInfo> pkgs = pm.getInstalledPackages(0);
                JSONArray list = new JSONArray();
                int matched = 0;
                for (PackageInfo pi : pkgs) {
                    boolean isSys = pi.applicationInfo != null && (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    if (!includeSys && isSys) continue;
                    if (matched >= offset && list.length() < limit) {
                        if (compactMode) {
                            list.put(pi.packageName + "|" + (pi.versionName == null ? "?" : pi.versionName));
                        } else {
                            String label = pi.applicationInfo != null ? String.valueOf(pm.getApplicationLabel(pi.applicationInfo)) : pi.packageName;
                            list.put(new JSONObject()
                                    .put("pkg", pi.packageName)
                                    .put("label", label)
                                    .put("ver", pi.versionName == null ? "" : pi.versionName)
                                    .put("sys", isSys));
                        }
                    }
                    matched++;
                }
                return new JSONObject()
                        .put("ok", true)
                        .put("total", matched)
                        .put("offset", offset)
                        .put("compact", compactMode)
                        .put("apps", list)
                        .toString();
            }
            case "arsc_delete_entry": {
                String relPath = args.optString("path", "");
                String key = args.optString("resIdOrKey", "");
                File arscFile = resolveSafeFile(relPath);
                if (arscFile == null || !arscFile.isFile()) {
                    return new JSONObject().put("ok", false).put("error", "ARSC file not found or forbidden").toString();
                }
                byte[] orig = readFileBytes(arscFile);
                ArscEditorEngine.ArscWriteResult res = ArscEditorEngine.deleteResourceEntry(orig, key);
                if (res.success && res.arscBytes != null) {
                    File bak = new File(arscFile.getParentFile(), arscFile.getName() + ".bak");
                    try (FileOutputStream bf = new FileOutputStream(bak)) { bf.write(orig); }
                    try (FileOutputStream out = new FileOutputStream(arscFile)) { out.write(res.arscBytes); }
                }
                return new JSONObject()
                        .put("ok", res.success)
                        .put("message", res.message)
                        .toString();
            }
            case "list_dir": {
                String relPath = args.optString("path", "");
                int offset = Math.max(0, args.optInt("offset", 0));
                int limit = Math.max(1, Math.min(200, args.optInt("limit", compactMode ? 50 : 120)));
                File dir = resolveSafeFile(relPath);
                if (dir == null || !dir.isDirectory()) {
                    return new JSONObject().put("ok", false).put("error", "Directory not found or forbidden").toString();
                }
                String canonRoot = rootDir.getCanonicalPath();
                File[] files = dir.listFiles();
                JSONArray items = new JSONArray();
                int total = 0;
                if (files != null) {
                    for (File f : files) {
                        String cf = f.getCanonicalPath();
                        if (!isInsideRoot(canonRoot, cf) || isSensitiveWorkspacePath(canonRoot, cf)) continue;
                        if (total >= offset && items.length() < limit) {
                            if (compactMode) {
                                items.put((f.isDirectory() ? "D:" : "F:") + f.getName() + (f.isDirectory() ? "" : ":" + f.length()));
                            } else {
                                items.put(new JSONObject()
                                        .put("name", f.getName())
                                        .put("dir", f.isDirectory())
                                        .put("size", f.length()));
                            }
                        }
                        total++;
                    }
                }
                return new JSONObject().put("ok", true).put("total", total).put("items", items).toString();
            }
            case "read_file": {
                String relPath = args.optString("path", "");
                int offset = Math.max(0, args.optInt("offset", 0));
                int limit = Math.max(64, Math.min(32768, args.optInt("limit", compactMode ? 4096 : 16384)));
                File f = resolveSafeFile(relPath);
                if (f == null || !f.isFile()) {
                    return new JSONObject().put("ok", false).put("error", "File not found or forbidden").toString();
                }
                byte[] all = readFileBytes(f);
                int start = Math.min(offset, all.length);
                int end = Math.min(all.length, start + limit);
                String slice = new String(all, start, end - start, StandardCharsets.UTF_8);
                return new JSONObject()
                        .put("ok", true)
                        .put("totalBytes", all.length)
                        .put("offset", start)
                        .put("returnedBytes", end - start)
                        .put("hasMore", end < all.length)
                        .put("content", slice)
                        .toString();
            }
            case "transfer_info":
                return new JSONObject()
                        .put("ok", true)
                        .put("download", "GET /files/download?path=<relPath>&token=<token>")
                        .put("upload", "POST /files/upload?path=<relPath>&token=<token>")
                        .put("maxUploadBytes", MAX_UPLOAD_BYTES)
                        .toString();
            case "device_info": {
                long freeBytes = rootDir != null ? rootDir.getUsableSpace() : 0L;
                long totalBytes = rootDir != null ? rootDir.getTotalSpace() : 0L;
                return new JSONObject()
                        .put("ok", true)
                        .put("manufacturer", android.os.Build.MANUFACTURER)
                        .put("model", android.os.Build.MODEL)
                        .put("sdkInt", android.os.Build.VERSION.SDK_INT)
                        .put("release", android.os.Build.VERSION.RELEASE)
                        .put("abis", new JSONArray(java.util.Arrays.asList(android.os.Build.SUPPORTED_ABIS)))
                        .put("cpuCores", Runtime.getRuntime().availableProcessors())
                        .put("freeBytes", freeBytes)
                        .put("totalBytes", totalBytes)
                        .put("ip", getLocalIpAddress())
                        .toString();
            }
            case "text_search_replace": {
                String relPath = args.optString("path", "");
                String find = args.optString("find", "");
                boolean hasReplace = args.has("replace");
                String replace = args.optString("replace", "");
                boolean useRegex = args.optBoolean("regex", false);
                File f = resolveSafeFile(relPath);
                if (f == null || !f.isFile() || find.isEmpty()) {
                    return new JSONObject().put("ok", false).put("error", "Valid workspace path and find query required").toString();
                }
                String content = new String(readFileBytes(f), StandardCharsets.UTF_8);
                int matches = 0;
                String updated = content;
                if (useRegex) {
                    java.util.regex.Pattern p = java.util.regex.Pattern.compile(find);
                    java.util.regex.Matcher m = p.matcher(content);
                    StringBuffer sb = new StringBuffer();
                    while (m.find()) {
                        matches++;
                        if (hasReplace) m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replace));
                    }
                    if (hasReplace && matches > 0) {
                        m.appendTail(sb);
                        updated = sb.toString();
                    }
                } else {
                    int idx = 0;
                    while ((idx = content.indexOf(find, idx)) >= 0) {
                        matches++;
                        idx += Math.max(1, find.length());
                    }
                    if (hasReplace && matches > 0) {
                        updated = content.replace(find, replace);
                    }
                }
                if (hasReplace && matches > 0) {
                    WorkspaceStorageEngine.createBackupFile(f);
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        fos.write(updated.getBytes(StandardCharsets.UTF_8));
                    }
                }
                return new JSONObject().put("ok", true).put("matches", matches).put("replaced", hasReplace && matches > 0).toString();
            }
            case "hex_search_replace": {
                String relPath = args.optString("path", "");
                byte[] findBytes = parseHexString(args.optString("findHex", ""));
                boolean hasRep = args.has("replaceHex") && !args.optString("replaceHex", "").trim().isEmpty();
                byte[] repBytes = hasRep ? parseHexString(args.optString("replaceHex", "")) : null;
                File f = resolveSafeFile(relPath);
                if (f == null || !f.isFile() || findBytes.length == 0) {
                    return new JSONObject().put("ok", false).put("error", "Valid path and hex findHex required").toString();
                }
                if (hasRep && repBytes.length != findBytes.length) {
                    return new JSONObject().put("ok", false).put("error", "replaceHex byte length must match findHex").toString();
                }
                byte[] data = readFileBytes(f);
                JSONArray offsets = new JSONArray();
                int count = 0;
                for (int i = 0; i <= data.length - findBytes.length; i++) {
                    boolean eq = true;
                    for (int j = 0; j < findBytes.length; j++) {
                        if (data[i + j] != findBytes[j]) { eq = false; break; }
                    }
                    if (eq) {
                        count++;
                        if (offsets.length() < 40) offsets.put("0x" + Integer.toHexString(i).toUpperCase(Locale.US));
                        if (hasRep) {
                            System.arraycopy(repBytes, 0, data, i, repBytes.length);
                            i += findBytes.length - 1;
                        }
                    }
                }
                if (hasRep && count > 0) {
                    WorkspaceStorageEngine.createBackupFile(f);
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        fos.write(data);
                    }
                }
                return new JSONObject().put("ok", true).put("matches", count).put("offsets", offsets).put("replaced", hasRep && count > 0).toString();
            }
            case "apk_session_diff": {
                String cls = args.optString("className", "").trim();
                if (!cls.isEmpty() && !isValidShortClassName(cls)) {
                    return new JSONObject().put("ok", false).put("error", "Invalid class name: " + cls).toString();
                }
                return new JSONObject()
                        .put("ok", true)
                        .put("classNameFilter", cls)
                        .put("summary", sessionDiffSummary)
                        .toString();
            }
            case "so_pseudocode": {
                String relPath = args.optString("path", "").trim();
                String symbol = args.optString("symbol", "").trim();
                int maxLines = Math.max(20, Math.min(args.optInt("maxLines", 120), 400));
                File soFile = resolveSafeFile(relPath);
                if (!soFile.isFile()) {
                    return new JSONObject().put("ok", false).put("error", "SO file not found: " + relPath).toString();
                }
                String pseudo = SoEditorEngine.decompileForMcp(soFile, symbol, maxLines);
                appendLog("MCP so_pseudocode: " + soFile.getName());
                return new JSONObject()
                        .put("ok", true)
                        .put("file", soFile.getName())
                        .put("pseudocode", pseudo)
                        .toString();
            }
            case "smali_batch_replace": {
                String relDir = args.optString("dir", "").trim();
                String find = args.optString("find", "");
                String replace = args.optString("replace", "");
                boolean regex = args.optBoolean("regex", false);
                boolean dryRun = args.optBoolean("dryRun", true);
                if (find.isEmpty()) {
                    return new JSONObject().put("ok", false).put("error", "Missing 'find' parameter").toString();
                }
                File dir = resolveSafeFile(relDir);
                if (!dir.isDirectory()) {
                    return new JSONObject().put("ok", false).put("error", "Directory not found: " + relDir).toString();
                }
                java.util.regex.Pattern pat = regex ? java.util.regex.Pattern.compile(find) : null;
                int filesScanned = 0;
                int filesModified = 0;
                int totalMatches = 0;
                JSONArray changedFiles = new JSONArray();
                java.util.Deque<File> stack = new java.util.ArrayDeque<>();
                stack.push(dir);
                while (!stack.isEmpty() && filesScanned < 1000) {
                    File cur = stack.pop();
                    File[] kids = cur.listFiles();
                    if (kids == null) continue;
                    for (File k : kids) {
                        if (k.isDirectory()) {
                            stack.push(k);
                        } else if (k.getName().toLowerCase(Locale.US).endsWith(".smali") && k.length() <= 2 * 1024 * 1024) {
                            filesScanned++;
                            String content = WorkspaceStorageEngine.readTextFile(k.getAbsolutePath(), 2 * 1024 * 1024);
                            if (content == null) continue;
                            int hits = 0;
                            String updated = content;
                            if (pat != null) {
                                java.util.regex.Matcher m = pat.matcher(content);
                                StringBuffer sb = new StringBuffer();
                                while (m.find()) {
                                    hits++;
                                    m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replace));
                                }
                                m.appendTail(sb);
                                updated = sb.toString();
                            } else {
                                int idx = 0;
                                while ((idx = content.indexOf(find, idx)) >= 0) {
                                    hits++;
                                    idx += find.length();
                                }
                                if (hits > 0) updated = content.replace(find, replace);
                            }
                            if (hits > 0) {
                                totalMatches += hits;
                                filesModified++;
                                if (changedFiles.length() < 40) changedFiles.put(k.getName() + " (" + hits + ")");
                                if (!dryRun) {
                                    WorkspaceStorageEngine.writeTextFile(k.getAbsolutePath(), updated, false, true);
                                }
                            }
                        }
                    }
                }
                appendLog("MCP smali_batch_replace: " + totalMatches + " hit(s) in " + filesModified + " file(s) dryRun=" + dryRun);
                return new JSONObject()
                        .put("ok", true)
                        .put("dryRun", dryRun)
                        .put("filesScanned", filesScanned)
                        .put("filesMatched", filesModified)
                        .put("totalMatches", totalMatches)
                        .put("changedFiles", changedFiles)
                        .toString();
            }
            case "flutter_dart_edit": {
                String relPath = args.optString("path", "").trim();
                String action = args.optString("action", "inspect").trim().toLowerCase(Locale.US);
                File f = resolveSafeFile(relPath);
                if (!f.isFile()) {
                    return new JSONObject().put("ok", false).put("error", "File not found: " + relPath).toString();
                }
                if ("patch_so".equals(action)) {
                    long off = args.optLong("offset", -1L);
                    String oldText = args.optString("oldText", "");
                    String newText = args.optString("newText", "");
                    WorkspaceStorageEngine.OperationResult res = SoEditorEngine.patchStringInPlace(f, off, oldText, newText, true);
                    appendLog("MCP flutter_dart_edit patch_so: " + res.message);
                    return new JSONObject().put("ok", res.success).put("message", res.message).toString();
                } else if ("replace_text".equals(action)) {
                    String oldText = args.optString("oldText", "");
                    String newText = args.optString("newText", "");
                    if (oldText.isEmpty()) {
                        return new JSONObject().put("ok", false).put("error", "Missing oldText").toString();
                    }
                    String text = WorkspaceStorageEngine.readTextFile(f.getAbsolutePath(), 2 * 1024 * 1024);
                    if (text == null) return new JSONObject().put("ok", false).put("error", "Unable to read text").toString();
                    if (!text.contains(oldText)) {
                        return new JSONObject().put("ok", false).put("error", "Pattern not found in file").toString();
                    }
                    String updated = text.replace(oldText, newText);
                    WorkspaceStorageEngine.OperationResult res = WorkspaceStorageEngine.writeTextFile(f.getAbsolutePath(), updated, false, true);
                    return new JSONObject().put("ok", res.success).put("message", res.message).toString();
                } else {
                    SoEditorEngine.ElfSummary sum = SoEditorEngine.analyze(f);
                    JSONArray dartStrings = new JSONArray();
                    if (sum.valid) {
                        for (SoEditorEngine.StringItem si : sum.strings) {
                            if (si.isDartHint && dartStrings.length() < 50) {
                                dartStrings.put(new JSONObject()
                                        .put("offset", si.fileOffset)
                                        .put("value", si.value));
                            }
                        }
                    }
                    return new JSONObject()
                            .put("ok", sum.valid)
                            .put("arch", sum.arch)
                            .put("isFlutterDart", sum.isFlutterDart)
                            .put("symbolCount", sum.symbols.size())
                            .put("dartStrings", dartStrings)
                            .put("error", sum.error)
                            .toString();
                }
            }
            default:
                return new JSONObject().put("ok", false).put("error", "Unknown MCP tool: " + name).toString();
        }
    }

    private String readDeviceClipboard() {
        if (appContext == null) return "";
        final String[] holder = new String[]{""};
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            try {
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        appContext.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                        && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(appContext);
                    if (cs != null) holder[0] = cs.toString();
                }
            } catch (Throwable ignored) {}
            latch.countDown();
        });
        try { latch.await(1200, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {}
        return holder[0];
    }

    private boolean writeDeviceClipboard(String text) {
        if (appContext == null) return false;
        final boolean[] ok = new boolean[]{false};
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            try {
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        appContext.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Remote", text));
                    ok[0] = true;
                }
            } catch (Throwable ignored) {}
            latch.countDown();
        });
        try { latch.await(1200, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {}
        return ok[0];
    }

    private static byte[] parseHexString(String raw) {
        if (raw == null) return new byte[0];
        String clean = raw.replaceAll("[^0-9A-Fa-f]", "");
        if (clean.length() < 2 || (clean.length() % 2) != 0) return new byte[0];
        byte[] out = new byte[clean.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(clean.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private File resolveSafeFile(String relPath) throws IOException {
        if (rootDir == null) return null;
        String clean = relPath == null ? "" : relPath;
        while (clean.startsWith("/")) clean = clean.substring(1);
        File target = new File(rootDir, clean);
        String canonicalRoot = rootDir.getCanonicalPath();
        String canonicalTarget = target.getCanonicalPath();
        if (!isInsideRoot(canonicalRoot, canonicalTarget) || isSensitiveWorkspacePath(canonicalRoot, canonicalTarget)) {
            return null;
        }
        return target;
    }

    private void streamFileDownload(OutputStream out, File target, String method, String extraHeader) throws IOException {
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
                + extraHeader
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

    private static String readAsciiLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(64);
        int prev = -1;
        int cur;
        while ((cur = in.read()) != -1) {
            if (cur == '\n') break;
            if (cur != '\r') baos.write(cur);
            prev = cur;
        }
        if (cur == -1 && baos.size() == 0 && prev == -1) return null;
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static byte[] readFixedBody(InputStream in, int len) throws IOException {
        if (len <= 0) return new byte[0];
        byte[] buf = new byte[len];
        int read = 0;
        while (read < len) {
            int n = in.read(buf, read, len - read);
            if (n < 0) break;
            read += n;
        }
        return buf;
    }

    private static byte[] readFileBytes(File f) throws IOException {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream baos = new ByteArrayOutputStream((int) Math.min(f.length(), 1024 * 1024))) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) baos.write(buf, 0, n);
            return baos.toByteArray();
        }
    }

    private void sendJson(OutputStream out, int code, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String hdr = "HTTP/1.1 " + code + " OK\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Cache-Control: no-store\r\n"
                + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
        out.write(hdr.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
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
        appendLog(log);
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
