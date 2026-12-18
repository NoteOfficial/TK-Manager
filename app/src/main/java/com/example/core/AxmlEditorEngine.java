package com.example.core;

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Pure Java binary AndroidManifest.xml (AXML) encoder and APK archive entry patcher.
 */
public final class AxmlEditorEngine {

    private static final int CHUNK_AXML_FILE = 0x00080003;
    private static final int CHUNK_STRING_POOL = 0x001C0001;
    private static final int CHUNK_RESOURCE_IDS = 0x00080180;
    private static final int CHUNK_START_NAMESPACE = 0x00100100;
    private static final int CHUNK_END_NAMESPACE = 0x00100101;
    private static final int CHUNK_START_TAG = 0x00100102;
    private static final int CHUNK_END_TAG = 0x00100103;

    private static final int TYPE_REFERENCE = 0x01;
    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_INT_DEC = 0x10;
    private static final int TYPE_INT_HEX = 0x11;
    private static final int TYPE_INT_BOOLEAN = 0x12;

    private static final Map<String, Integer> ANDROID_ATTR_IDS = new HashMap<>();
    static {
        ANDROID_ATTR_IDS.put("theme", 0x01010000);
        ANDROID_ATTR_IDS.put("label", 0x01010001);
        ANDROID_ATTR_IDS.put("icon", 0x01010002);
        ANDROID_ATTR_IDS.put("name", 0x01010003);
        ANDROID_ATTR_IDS.put("permission", 0x01010006);
        ANDROID_ATTR_IDS.put("exported", 0x01010010);
        ANDROID_ATTR_IDS.put("authorities", 0x01010018);
        ANDROID_ATTR_IDS.put("grantUriPermissions", 0x0101001b);
        ANDROID_ATTR_IDS.put("enabled", 0x0101000e);
        ANDROID_ATTR_IDS.put("debuggable", 0x0101000f);
        ANDROID_ATTR_IDS.put("minSdkVersion", 0x0101020c);
        ANDROID_ATTR_IDS.put("versionCode", 0x0101021b);
        ANDROID_ATTR_IDS.put("versionName", 0x0101021c);
        ANDROID_ATTR_IDS.put("targetSdkVersion", 0x01010270);
        ANDROID_ATTR_IDS.put("allowBackup", 0x01010280);
        ANDROID_ATTR_IDS.put("roundIcon", 0x0101052c);
        ANDROID_ATTR_IDS.put("compileSdkVersion", 0x01010572);
        ANDROID_ATTR_IDS.put("extractNativeLibs", 0x010104ea);
    }

    public static final class EncodeResult {
        public final boolean success;
        public final byte[] axmlBytes;
        public final String message;

        public EncodeResult(boolean success, byte[] axmlBytes, String message) {
            this.success = success;
            this.axmlBytes = axmlBytes;
            this.message = message;
        }
    }

    private AxmlEditorEngine() {}

    private static void walkDomElement(
            Element el,
            int lineCounter,
            Map<String, String> activeNs,
            List<String> parsedAttrNames,
            List<EventRecord> events
    ) {
        NamedNodeMap nodeMap = el.getAttributes();
        List<AttrRecord> attrs = new ArrayList<>();
        for (int i = 0; i < nodeMap.getLength(); i++) {
            Attr a = (Attr) nodeMap.item(i);
            String fullName = safe(a.getName());
            String aNs = safe(a.getNamespaceURI());
            String aVal = safe(a.getValue());
            if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(aNs) || fullName.startsWith("xmlns:")) {
                String prefix = fullName.contains(":") ? fullName.substring(fullName.indexOf(':') + 1) : "android";
                if (!activeNs.containsKey(prefix) && !aVal.isEmpty()) {
                    activeNs.put(prefix, aVal);
                    events.add(EventRecord.nsStart(lineCounter, prefix, aVal));
                }
                continue;
            }
            String localName = a.getLocalName() != null ? a.getLocalName() : fullName;
            attrs.add(new AttrRecord(aNs, localName, aVal));
            if (!aNs.isEmpty() && ANDROID_ATTR_IDS.containsKey(localName) && !parsedAttrNames.contains(localName)) {
                parsedAttrNames.add(localName);
            }
        }
        String tagNs = safe(el.getNamespaceURI());
        String tagName = el.getLocalName() != null ? el.getLocalName() : safe(el.getTagName());
        events.add(EventRecord.tagStart(lineCounter, tagNs, tagName, attrs));

        NodeList children = el.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node ch = children.item(i);
            if (ch instanceof Element) {
                walkDomElement((Element) ch, lineCounter + i + 1, activeNs, parsedAttrNames, events);
            }
        }
        events.add(EventRecord.tagEnd(lineCounter, tagNs, tagName));
    }

    public static EncodeResult encodeXmlToBinaryAxml(String xmlText) {
        if (xmlText == null || xmlText.trim().isEmpty()) {
            return new EncodeResult(false, null, "Empty XML content");
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xmlText)));

            LinkedHashMap<String, Integer> stringIndexMap = new LinkedHashMap<>();
            List<Integer> resourceIds = new ArrayList<>();
            List<String> strings = new ArrayList<>();
            List<String> parsedAttrNames = new ArrayList<>();
            List<EventRecord> events = new ArrayList<>();
            Map<String, String> activeNs = new LinkedHashMap<>();

            Element root = doc.getDocumentElement();
            if (root == null) {
                return new EncodeResult(false, null, "Missing root XML element");
            }
            walkDomElement(root, 1, activeNs, parsedAttrNames, events);
            for (Map.Entry<String, String> ns : activeNs.entrySet()) {
                events.add(EventRecord.nsEnd(1, ns.getKey(), ns.getValue()));
            }

            // Populate resource-mapped attribute names first in string pool
            for (String attrName : parsedAttrNames) {
                intern(attrName, strings, stringIndexMap);
                resourceIds.add(ANDROID_ATTR_IDS.get(attrName));
            }
            // Intern all other strings
            for (EventRecord ev : events) {
                if (ev.prefix != null && !ev.prefix.isEmpty()) intern(ev.prefix, strings, stringIndexMap);
                if (ev.ns != null && !ev.ns.isEmpty()) intern(ev.ns, strings, stringIndexMap);
                if (ev.name != null && !ev.name.isEmpty()) intern(ev.name, strings, stringIndexMap);
                if (ev.attrs != null) {
                    for (AttrRecord a : ev.attrs) {
                        if (!a.ns.isEmpty()) intern(a.ns, strings, stringIndexMap);
                        intern(a.name, strings, stringIndexMap);
                        intern(a.value, strings, stringIndexMap);
                    }
                }
            }

            byte[] stringPoolChunk = buildStringPoolChunk(strings);
            byte[] resIdChunk = buildResourceIdChunk(resourceIds);

            ByteArrayOutputStream bodyChunks = new ByteArrayOutputStream();
            for (EventRecord ev : events) {
                if (ev.kind == EventKind.NS_START) {
                    writeInt(bodyChunks, CHUNK_START_NAMESPACE);
                    writeInt(bodyChunks, 24);
                    writeInt(bodyChunks, ev.line);
                    writeInt(bodyChunks, -1);
                    writeInt(bodyChunks, idx(stringIndexMap, ev.prefix));
                    writeInt(bodyChunks, idx(stringIndexMap, ev.ns));
                } else if (ev.kind == EventKind.NS_END) {
                    writeInt(bodyChunks, CHUNK_END_NAMESPACE);
                    writeInt(bodyChunks, 24);
                    writeInt(bodyChunks, ev.line);
                    writeInt(bodyChunks, -1);
                    writeInt(bodyChunks, idx(stringIndexMap, ev.prefix));
                    writeInt(bodyChunks, idx(stringIndexMap, ev.ns));
                } else if (ev.kind == EventKind.TAG_START) {
                    int attrCount = ev.attrs.size();
                    int chunkSize = 36 + attrCount * 20;
                    writeInt(bodyChunks, CHUNK_START_TAG);
                    writeInt(bodyChunks, chunkSize);
                    writeInt(bodyChunks, ev.line);
                    writeInt(bodyChunks, -1);
                    writeInt(bodyChunks, idx(stringIndexMap, ev.ns));
                    writeInt(bodyChunks, idx(stringIndexMap, ev.name));
                    writeShort(bodyChunks, 0x0014);
                    writeShort(bodyChunks, 0x0014);
                    writeShort(bodyChunks, attrCount);
                    writeShort(bodyChunks, 0);
                    writeShort(bodyChunks, 0);
                    writeShort(bodyChunks, 0);

                    for (AttrRecord a : ev.attrs) {
                        writeInt(bodyChunks, idx(stringIndexMap, a.ns));
                        writeInt(bodyChunks, idx(stringIndexMap, a.name));
                        EncodedTypedValue tv = encodeTypedValue(a.value, stringIndexMap);
                        writeInt(bodyChunks, tv.rawStringIdx);
                        writeInt(bodyChunks, (0x08) | (tv.dataType << 24));
                        writeInt(bodyChunks, tv.data);
                    }
                } else if (ev.kind == EventKind.TAG_END) {
                    writeInt(bodyChunks, CHUNK_END_TAG);
                    writeInt(bodyChunks, 24);
                    writeInt(bodyChunks, ev.line);
                    writeInt(bodyChunks, -1);
                    writeInt(bodyChunks, idx(stringIndexMap, ev.ns));
                    writeInt(bodyChunks, idx(stringIndexMap, ev.name));
                }
            }

            byte[] bodyBytes = bodyChunks.toByteArray();
            int totalSize = 8 + stringPoolChunk.length + resIdChunk.length + bodyBytes.length;

            ByteArrayOutputStream full = new ByteArrayOutputStream(totalSize);
            writeInt(full, CHUNK_AXML_FILE);
            writeInt(full, totalSize);
            full.write(stringPoolChunk);
            full.write(resIdChunk);
            full.write(bodyBytes);

            byte[] outBytes = full.toByteArray();
            AxmlParser.ParsedManifest verify = AxmlParser.parse(outBytes);
            if (!verify.valid) {
                return new EncodeResult(false, null, "Round-trip AXML verification failed: " + verify.errorMessage);
            }
            return new EncodeResult(true, outBytes, "Encoded binary AXML (" + outBytes.length + " bytes)");
        } catch (Exception e) {
            return new EncodeResult(false, null, "AXML encode error: " + e.getMessage());
        }
    }

    public static WorkspaceStorageEngine.OperationResult patchEntryInApkWithRollback(
            String apkPath,
            String entryName,
            byte[] newPayload,
            boolean createBak
    ) {
        File apkFile = new File(apkPath);
        if (!apkFile.exists()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "APK file not found", 0, 0L);
        }
        File bakFile = new File(apkPath + ".bak");
        WorkspaceStorageEngine.createBackupFile(apkFile);

        File tmpOut = new File(apkFile.getParentFile(), apkFile.getName() + ".patch.tmp");
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(apkFile);
             java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(
                     new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmpOut)))) {
            var en = zf.entries();
            byte[] buf = new byte[16384];
            boolean replaced = false;
            while (en.hasMoreElements()) {
                java.util.zip.ZipEntry entry = en.nextElement();
                String name = entry.getName();
                if (name.equals(entryName)) {
                    writeApkEntry(zos, name, newPayload, "resources.arsc".equals(name));
                    replaced = true;
                } else {
                    java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                    try (java.io.InputStream is = zf.getInputStream(entry)) {
                        int r;
                        while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
                    }
                    byte[] data = baos.toByteArray();
                    writeApkEntry(zos, name, data, "resources.arsc".equals(name) || entry.getMethod() == java.util.zip.ZipEntry.STORED);
                }
            }
            if (!replaced) {
                writeApkEntry(zos, entryName, newPayload, "resources.arsc".equals(entryName));
            }
            zos.flush();
        } catch (Throwable t) {
            tmpOut.delete();
            // Rollback from .bak if needed
            if (bakFile.exists() && !apkFile.exists()) {
                bakFile.renameTo(apkFile);
            }
            return new WorkspaceStorageEngine.OperationResult(false, "", "APK patch rolled back: " + t.getMessage(), 0, 0L);
        }

        if (apkFile.delete() && tmpOut.renameTo(apkFile)) {
            if (!createBak && bakFile.exists()) {
                bakFile.delete();
            }
            return new WorkspaceStorageEngine.OperationResult(true, apkFile.getAbsolutePath(),
                    "Patched " + entryName + " inside " + apkFile.getName(), 1, newPayload.length);
        } else {
            // Rollback from .bak
            if (bakFile.exists()) {
                WorkspaceStorageEngine.copyFileOrDirectory(bakFile.getAbsolutePath(), apkFile.getParent(), true, false);
            }
            tmpOut.delete();
            return new WorkspaceStorageEngine.OperationResult(false, "", "Failed finalizing patched APK; restored backup", 0, 0L);
        }
    }

    private static void writeApkEntry(java.util.zip.ZipOutputStream zos, String name, byte[] data, boolean storeUncompressed) throws java.io.IOException {
        java.util.zip.ZipEntry out = new java.util.zip.ZipEntry(name);
        if (storeUncompressed) {
            out.setMethod(java.util.zip.ZipEntry.STORED);
            out.setSize(data.length);
            out.setCompressedSize(data.length);
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(data);
            out.setCrc(crc.getValue());
        } else {
            out.setMethod(java.util.zip.ZipEntry.DEFLATED);
        }
        zos.putNextEntry(out);
        zos.write(data);
        zos.closeEntry();
    }

    private static byte[] buildStringPoolChunk(List<String> strings) throws Exception {
        ByteArrayOutputStream strData = new ByteArrayOutputStream();
        int[] offsets = new int[strings.size()];
        for (int i = 0; i < strings.size(); i++) {
            offsets[i] = strData.size();
            String s = strings.get(i);
            byte[] utf16 = s.getBytes(StandardCharsets.UTF_16LE);
            writeShort(strData, s.length());
            strData.write(utf16);
            writeShort(strData, 0);
        }
        while (strData.size() % 4 != 0) strData.write(0);

        byte[] strBytes = strData.toByteArray();
        int stringsStart = 28 + offsets.length * 4;
        int chunkSize = stringsStart + strBytes.length;

        ByteArrayOutputStream chunk = new ByteArrayOutputStream(chunkSize);
        writeInt(chunk, CHUNK_STRING_POOL);
        writeInt(chunk, chunkSize);
        writeInt(chunk, strings.size());
        writeInt(chunk, 0); // styleCount
        writeInt(chunk, 0); // UTF-16
        writeInt(chunk, stringsStart);
        writeInt(chunk, 0); // stylesStart
        for (int off : offsets) writeInt(chunk, off);
        chunk.write(strBytes);
        return chunk.toByteArray();
    }

    private static byte[] buildResourceIdChunk(List<Integer> resIds) {
        int chunkSize = 8 + resIds.size() * 4;
        ByteArrayOutputStream out = new ByteArrayOutputStream(chunkSize);
        writeInt(out, CHUNK_RESOURCE_IDS);
        writeInt(out, chunkSize);
        for (int id : resIds) writeInt(out, id);
        return out.toByteArray();
    }

    private static EncodedTypedValue encodeTypedValue(String val, Map<String, Integer> pool) {
        if ("true".equalsIgnoreCase(val)) return new EncodedTypedValue(-1, TYPE_INT_BOOLEAN, -1);
        if ("false".equalsIgnoreCase(val)) return new EncodedTypedValue(-1, TYPE_INT_BOOLEAN, 0);
        if (val.startsWith("@0x") && val.length() > 3) {
            try {
                int ref = (int) Long.parseLong(val.substring(3), 16);
                return new EncodedTypedValue(-1, TYPE_REFERENCE, ref);
            } catch (Exception ignored) {}
        }
        if (val.startsWith("0x") || val.startsWith("0X")) {
            try {
                int hex = (int) Long.parseLong(val.substring(2), 16);
                return new EncodedTypedValue(-1, TYPE_INT_HEX, hex);
            } catch (Exception ignored) {}
        }
        if (val.matches("-?[0-9]+")) {
            try {
                int dec = Integer.parseInt(val);
                return new EncodedTypedValue(-1, TYPE_INT_DEC, dec);
            } catch (Exception ignored) {}
        }
        int sIdx = idx(pool, val);
        return new EncodedTypedValue(sIdx, TYPE_STRING, sIdx);
    }

    private static int intern(String s, List<String> list, Map<String, Integer> map) {
        Integer existing = map.get(s);
        if (existing != null) return existing;
        int i = list.size();
        list.add(s);
        map.put(s, i);
        return i;
    }

    private static int idx(Map<String, Integer> map, String s) {
        if (s == null || s.isEmpty()) return -1;
        Integer v = map.get(s);
        return v != null ? v : -1;
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    private static void writeInt(ByteArrayOutputStream out, int v) {
        ByteBuffer b = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v);
        out.write(b.array(), 0, 4);
    }

    private static void writeShort(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >>> 8) & 0xFF);
    }

    private enum EventKind { NS_START, NS_END, TAG_START, TAG_END }

    private static final class AttrRecord {
        final String ns, name, value;
        AttrRecord(String ns, String name, String value) {
            this.ns = ns; this.name = name; this.value = value;
        }
    }

    private static final class EventRecord {
        final EventKind kind;
        final int line;
        final String prefix, ns, name;
        final List<AttrRecord> attrs;

        private EventRecord(EventKind kind, int line, String prefix, String ns, String name, List<AttrRecord> attrs) {
            this.kind = kind; this.line = line; this.prefix = prefix; this.ns = ns; this.name = name; this.attrs = attrs;
        }

        static EventRecord nsStart(int line, String p, String u) { return new EventRecord(EventKind.NS_START, line, p, u, null, null); }
        static EventRecord nsEnd(int line, String p, String u) { return new EventRecord(EventKind.NS_END, line, p, u, null, null); }
        static EventRecord tagStart(int line, String ns, String n, List<AttrRecord> a) { return new EventRecord(EventKind.TAG_START, line, null, ns, n, a); }
        static EventRecord tagEnd(int line, String ns, String n) { return new EventRecord(EventKind.TAG_END, line, null, ns, n, null); }
    }

    private static final class EncodedTypedValue {
        final int rawStringIdx, dataType, data;
        EncodedTypedValue(int rawStringIdx, int dataType, int data) {
            this.rawStringIdx = rawStringIdx; this.dataType = dataType; this.data = data;
        }
    }
}
