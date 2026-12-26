package com.example.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java LAN DLNA/UPnP MediaRenderer discoverer and SOAP AVTransport caster.
 * Uses raw TCP HTTP/1.1 sockets so it functions cleanly even with usesCleartextTraffic="false".
 */
public final class DlnaCastEngine {

    public static final class CastDevice {
        public final String friendlyName;
        public final String locationUrl;
        public final String controlUrl;
        public final String host;
        public final int port;

        public CastDevice(String friendlyName, String locationUrl, String controlUrl, String host, int port) {
            this.friendlyName = friendlyName;
            this.locationUrl = locationUrl;
            this.controlUrl = controlUrl;
            this.host = host;
            this.port = port;
        }
    }

    public static final class CastResult {
        public final boolean success;
        public final String message;

        public CastResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    private static final String SSDP_ADDR = "239.255.255.250";
    private static final int SSDP_PORT = 1900;
    private static final Pattern FRIENDLY_NAME = Pattern.compile("<friendlyName>(.*?)</friendlyName>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern AV_SERVICE_BLOCK = Pattern.compile("<service>(.*?AVTransport.*?)</service>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern CONTROL_URL = Pattern.compile("<controlURL>(.*?)</controlURL>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private ServerSocket mediaServer;
    private ExecutorService mediaPool;
    private volatile boolean serving = false;

    public List<CastDevice> discoverDevices(int timeoutMs) {
        Map<String, CastDevice> found = new LinkedHashMap<>();
        String mSearch = "M-SEARCH * HTTP/1.1\r\n"
                + "HOST: 239.255.255.250:1900\r\n"
                + "MAN: \"ssdp:discover\"\r\n"
                + "MX: 2\r\n"
                + "ST: urn:schemas-upnp-org:service:AVTransport:1\r\n\r\n";
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(600);
            byte[] req = mSearch.getBytes(StandardCharsets.US_ASCII);
            socket.send(new DatagramPacket(req, req.length, InetAddress.getByName(SSDP_ADDR), SSDP_PORT));

            long deadline = System.currentTimeMillis() + Math.max(1200, timeoutMs);
            byte[] buf = new byte[2048];
            while (System.currentTimeMillis() < deadline) {
                try {
                    DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                    socket.receive(pkt);
                    String resp = new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8);
                    String loc = extractHeader(resp, "LOCATION");
                    if (loc != null && !loc.isEmpty() && !found.containsKey(loc)) {
                        CastDevice dev = fetchDeviceDescription(loc);
                        if (dev != null) found.put(loc, dev);
                    }
                } catch (IOException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return new ArrayList<>(found.values());
    }

    public String startLocalMediaServer(File videoFile) {
        stopLocalMediaServer();
        try {
            mediaServer = new ServerSocket(0);
            serving = true;
            mediaPool = Executors.newCachedThreadPool();
            int port = mediaServer.getLocalPort();
            String mime = guessMime(videoFile.getName());
            mediaPool.submit(() -> {
                while (serving && mediaServer != null && !mediaServer.isClosed()) {
                    try {
                        Socket s = mediaServer.accept();
                        mediaPool.submit(() -> serveVideoClient(s, videoFile, mime));
                    } catch (IOException ignored) {
                        break;
                    }
                }
            });
            return "http://" + LanWebServerEngine.getLocalIpAddress() + ":" + port + "/media";
        } catch (IOException e) {
            return null;
        }
    }

    public void stopLocalMediaServer() {
        serving = false;
        if (mediaServer != null) {
            try { mediaServer.close(); } catch (IOException ignored) {}
            mediaServer = null;
        }
        if (mediaPool != null) {
            mediaPool.shutdownNow();
            mediaPool = null;
        }
    }

    public CastResult castVideo(CastDevice device, File videoFile) {
        if (device == null || videoFile == null || !videoFile.isFile()) {
            return new CastResult(false, "Invalid cast target or video file");
        }
        String mediaUrl = startLocalMediaServer(videoFile);
        if (mediaUrl == null) {
            return new CastResult(false, "Failed starting local LAN stream server");
        }
        String escapedUrl = escapeXml(mediaUrl);
        String title = escapeXml(videoFile.getName());
        String setBody = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:SetAVTransportURI xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                + "<InstanceID>0</InstanceID>"
                + "<CurrentURI>" + escapedUrl + "</CurrentURI>"
                + "<CurrentURIMetaData>&lt;DIDL-Lite xmlns=&quot;urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/&quot; "
                + "xmlns:dc=&quot;http://purl.org/dc/elements/1.1/&quot;&gt;&lt;item id=&quot;0&quot; parentID=&quot;-1&quot;&gt;"
                + "&lt;dc:title&gt;" + title + "&lt;/dc:title&gt;&lt;/item&gt;&lt;/DIDL-Lite&gt;</CurrentURIMetaData>"
                + "</u:SetAVTransportURI></s:Body></s:Envelope>";
        CastResult setRes = sendSoap(device, "SetAVTransportURI", setBody);
        if (!setRes.success) return setRes;

        String playBody = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:Play xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                + "<InstanceID>0</InstanceID><Speed>1</Speed>"
                + "</u:Play></s:Body></s:Envelope>";
        CastResult playRes = sendSoap(device, "Play", playBody);
        if (playRes.success) {
            return new CastResult(true, "Casting to " + device.friendlyName);
        }
        return playRes;
    }

    public CastResult stopCast(CastDevice device) {
        if (device == null) return new CastResult(false, "No device selected");
        String body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:Stop xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                + "<InstanceID>0</InstanceID>"
                + "</u:Stop></s:Body></s:Envelope>";
        CastResult res = sendSoap(device, "Stop", body);
        stopLocalMediaServer();
        return res;
    }

    private CastResult sendSoap(CastDevice device, String action, String xmlBody) {
        try {
            URI ctrlUri = URI.create(device.controlUrl);
            String host = ctrlUri.getHost() != null ? ctrlUri.getHost() : device.host;
            int port = ctrlUri.getPort() > 0 ? ctrlUri.getPort() : device.port;
            String path = ctrlUri.getRawPath();
            if (path == null || path.isEmpty()) path = "/";
            if (ctrlUri.getRawQuery() != null) path += "?" + ctrlUri.getRawQuery();

            byte[] payload = xmlBody.getBytes(StandardCharsets.UTF_8);
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 5000);
                s.setSoTimeout(8000);
                OutputStream out = new BufferedOutputStream(s.getOutputStream());
                String req = "POST " + path + " HTTP/1.1\r\n"
                        + "Host: " + host + ":" + port + "\r\n"
                        + "Content-Type: text/xml; charset=\"utf-8\"\r\n"
                        + "SOAPACTION: \"urn:schemas-upnp-org:service:AVTransport:1#" + action + "\"\r\n"
                        + "Content-Length: " + payload.length + "\r\n"
                        + "Connection: close\r\n\r\n";
                out.write(req.getBytes(StandardCharsets.US_ASCII));
                out.write(payload);
                out.flush();
                String status = readLine(s.getInputStream());
                if (status != null && status.contains(" 200 ")) {
                    return new CastResult(true, action + " OK");
                }
                return new CastResult(false, action + " failed: " + (status == null ? "no reply" : status));
            }
        } catch (Exception e) {
            return new CastResult(false, action + " error: " + e.getMessage());
        }
    }

    private void serveVideoClient(Socket s, File file, String mime) {
        try (Socket sock = s;
             InputStream in = new BufferedInputStream(sock.getInputStream());
             OutputStream out = new BufferedOutputStream(sock.getOutputStream(), 64 * 1024)) {
            String reqLine = readLine(in);
            if (reqLine == null) return;
            long rangeStart = 0L;
            boolean hasRange = false;
            String hdr;
            while ((hdr = readLine(in)) != null && !hdr.isEmpty()) {
                if (hdr.toLowerCase(Locale.US).startsWith("range: bytes=")) {
                    String val = hdr.substring(13).trim();
                    int dash = val.indexOf('-');
                    if (dash > 0) {
                        try {
                            rangeStart = Long.parseLong(val.substring(0, dash).trim());
                            hasRange = true;
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
            long total = file.length();
            if (rangeStart >= total) rangeStart = 0L;
            long remaining = total - rangeStart;
            String resp = hasRange
                    ? "HTTP/1.1 206 Partial Content\r\nContent-Range: bytes " + rangeStart + "-" + (total - 1) + "/" + total + "\r\n"
                    : "HTTP/1.1 200 OK\r\n";
            resp += "Content-Type: " + mime + "\r\n"
                    + "Accept-Ranges: bytes\r\n"
                    + "Content-Length: " + remaining + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(resp.getBytes(StandardCharsets.US_ASCII));
            if (!reqLine.startsWith("HEAD")) {
                try (FileInputStream fis = new FileInputStream(file)) {
                    if (rangeStart > 0) fis.skip(rangeStart);
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = fis.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
            out.flush();
        } catch (Throwable ignored) {
        }
    }

    private CastDevice fetchDeviceDescription(String locationUrl) {
        try {
            URI uri = URI.create(locationUrl);
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : 80;
            String path = uri.getRawPath();
            if (path == null || path.isEmpty()) path = "/";
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 2500);
                s.setSoTimeout(2500);
                OutputStream out = s.getOutputStream();
                out.write(("GET " + path + " HTTP/1.1\r\nHost: " + host + ":" + port + "\r\nConnection: close\r\n\r\n")
                        .getBytes(StandardCharsets.US_ASCII));
                out.flush();
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = s.getInputStream().read(buf)) > 0 && baos.size() < 64 * 1024) {
                    baos.write(buf, 0, n);
                }
                String xml = baos.toString(StandardCharsets.UTF_8.name());
                Matcher fm = FRIENDLY_NAME.matcher(xml);
                String name = fm.find() ? fm.group(1).trim() : host;
                String ctrl = "/upnp/control/AVTransport1";
                Matcher sm = AV_SERVICE_BLOCK.matcher(xml);
                if (sm.find()) {
                    Matcher cm = CONTROL_URL.matcher(sm.group(1));
                    if (cm.find()) ctrl = cm.group(1).trim();
                }
                String fullCtrl = ctrl.startsWith("http")
                        ? ctrl
                        : "http://" + host + ":" + port + (ctrl.startsWith("/") ? ctrl : "/" + ctrl);
                return new CastDevice(name, locationUrl, fullCtrl, host, port);
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String extractHeader(String resp, String key) {
        String target = key.toLowerCase(Locale.US) + ":";
        for (String line : resp.split("\r?\n")) {
            if (line.toLowerCase(Locale.US).startsWith(target)) {
                return line.substring(target.length()).trim();
            }
        }
        return null;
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

    private static String guessMime(String name) {
        String lower = name.toLowerCase(Locale.US);
        if (lower.endsWith(".mkv")) return "video/x-matroska";
        if (lower.endsWith(".webm")) return "video/webm";
        if (lower.endsWith(".avi")) return "video/x-msvideo";
        if (lower.endsWith(".mov")) return "video/quicktime";
        return "video/mp4";
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
