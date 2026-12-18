package com.example.core;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure Java binary AndroidManifest.xml (AXML) chunk parser.
 */
public final class AxmlParser {

    private static final int CHUNK_AXML_FILE = 0x00080003;
    private static final int CHUNK_STRING_POOL = 0x001C0001;
    private static final int CHUNK_RESOURCE_IDS = 0x00080180;
    private static final int CHUNK_START_NAMESPACE = 0x00100100;
    private static final int CHUNK_END_NAMESPACE = 0x00100101;
    private static final int CHUNK_START_TAG = 0x00100102;
    private static final int CHUNK_END_TAG = 0x00100103;
    private static final int CHUNK_TEXT = 0x00100104;

    private static final int TYPE_NULL = 0x00;
    private static final int TYPE_REFERENCE = 0x01;
    private static final int TYPE_ATTRIBUTE = 0x02;
    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_FLOAT = 0x04;
    private static final int TYPE_DIMENSION = 0x05;
    private static final int TYPE_FRACTION = 0x06;
    private static final int TYPE_INT_DEC = 0x10;
    private static final int TYPE_INT_HEX = 0x11;
    private static final int TYPE_INT_BOOLEAN = 0x12;

    public static final class ParsedManifest {
        public final boolean valid;
        public final String errorMessage;
        public final String xmlText;
        public final String packageName;
        public final String versionName;
        public final long versionCode;
        public final int minSdk;
        public final int targetSdk;
        public final String splitName;
        public final String configForSplit;
        public final boolean isFeatureSplit;
        public final List<String> permissions;
        public final List<String> activities;
        public final List<String> services;
        public final List<String> receivers;
        public final List<String> providers;

        public ParsedManifest(
                boolean valid,
                String errorMessage,
                String xmlText,
                String packageName,
                String versionName,
                long versionCode,
                int minSdk,
                int targetSdk,
                String splitName,
                String configForSplit,
                boolean isFeatureSplit,
                List<String> permissions,
                List<String> activities,
                List<String> services,
                List<String> receivers,
                List<String> providers
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.xmlText = xmlText;
            this.packageName = packageName;
            this.versionName = versionName;
            this.versionCode = versionCode;
            this.minSdk = minSdk;
            this.targetSdk = targetSdk;
            this.splitName = splitName;
            this.configForSplit = configForSplit;
            this.isFeatureSplit = isFeatureSplit;
            this.permissions = permissions;
            this.activities = activities;
            this.services = services;
            this.receivers = receivers;
            this.providers = providers;
        }
    }

    private AxmlParser() {}

    public static ParsedManifest parse(byte[] data) {
        if (data == null || data.length < 8) {
            return invalid("Empty or truncated binary XML payload");
        }
        try {
            ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            int fileType = buf.getInt();
            int fileSize = buf.getInt();
            if (fileType != CHUNK_AXML_FILE) {
                // Check if plain UTF-8 XML text
                String head = new String(data, 0, Math.min(data.length, 64), StandardCharsets.UTF_8).trim();
                if (head.startsWith("<")) {
                    String plain = new String(data, StandardCharsets.UTF_8);
                    return new ParsedManifest(true, "", plain, "", "", 0L, 0, 0, "", "", false,
                            new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
                }
                return invalid(String.format(Locale.US, "Invalid AXML magic: 0x%08X", fileType));
            }

            List<String> strings = new ArrayList<>();
            Map<String, String> nsPrefixes = new HashMap<>();
            StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");

            String pkgName = "";
            String verName = "";
            long verCode = 0L;
            int minSdk = 0;
            int targetSdk = 0;
            String splitName = "";
            String configForSplit = "";
            boolean isFeatureSplit = false;
            List<String> permissions = new ArrayList<>();
            List<String> activities = new ArrayList<>();
            List<String> services = new ArrayList<>();
            List<String> receivers = new ArrayList<>();
            List<String> providers = new ArrayList<>();

            int indent = 0;
            int limit = Math.min(data.length, fileSize > 8 ? fileSize : data.length);

            while (buf.position() + 8 <= limit) {
                int chunkStart = buf.position();
                int chunkType = buf.getInt();
                int chunkSize = buf.getInt();
                if (chunkSize < 8 || chunkStart + chunkSize > limit) {
                    break;
                }

                if (chunkType == CHUNK_STRING_POOL) {
                    strings = parseStringPool(buf, chunkStart);
                } else if (chunkType == CHUNK_RESOURCE_IDS) {
                    // Resource ID table
                } else if (chunkType == CHUNK_START_NAMESPACE) {
                    buf.getInt(); // line
                    buf.getInt(); // comment
                    int prefixIdx = buf.getInt();
                    int uriIdx = buf.getInt();
                    String prefix = getString(strings, prefixIdx);
                    String uri = getString(strings, uriIdx);
                    if (!uri.isEmpty()) {
                        nsPrefixes.put(uri, prefix);
                    }
                } else if (chunkType == CHUNK_END_NAMESPACE) {
                    // skip
                } else if (chunkType == CHUNK_START_TAG) {
                    buf.getInt(); // lineNumber
                    buf.getInt(); // comment
                    int nsIdx = buf.getInt();
                    int nameIdx = buf.getInt();
                    buf.getShort(); // attrStart
                    buf.getShort(); // attrSize
                    int attrCount = buf.getShort() & 0xFFFF;
                    buf.getShort(); // idIndex
                    buf.getShort(); // classIndex
                    buf.getShort(); // styleIndex

                    String tagName = getString(strings, nameIdx);
                    String tagNs = getString(strings, nsIdx);
                    String qTag = (!tagNs.isEmpty() && nsPrefixes.containsKey(tagNs))
                            ? nsPrefixes.get(tagNs) + ":" + tagName : tagName;

                    appendIndent(xml, indent);
                    xml.append('<').append(qTag);
                    if (indent == 0 && !nsPrefixes.isEmpty()) {
                        for (Map.Entry<String, String> entry : nsPrefixes.entrySet()) {
                            xml.append("\n    xmlns:").append(entry.getValue())
                                    .append("=\"").append(escapeXml(entry.getKey())).append('"');
                        }
                    }

                    String currentNameAttr = "";
                    for (int i = 0; i < attrCount; i++) {
                        int aNsIdx = buf.getInt();
                        int aNameIdx = buf.getInt();
                        int aValStrIdx = buf.getInt();
                        int aSizeType = buf.getInt();
                        int aData = buf.getInt();
                        int valueType = (aSizeType >>> 24) & 0xFF;

                        String aName = getString(strings, aNameIdx);
                        String aNs = getString(strings, aNsIdx);
                        String prefix = (!aNs.isEmpty() && nsPrefixes.containsKey(aNs)) ? nsPrefixes.get(aNs) : "";
                        String qAttr = prefix.isEmpty() ? aName : prefix + ":" + aName;
                        String val = formatAttributeValue(valueType, aData, aValStrIdx, strings);

                        xml.append('\n');
                        appendIndent(xml, indent + 1);
                        xml.append(qAttr).append("=\"").append(escapeXml(val)).append('"');

                        if ("name".equals(aName)) {
                            currentNameAttr = val;
                        }
                        if ("manifest".equals(tagName)) {
                            if ("package".equals(aName)) pkgName = val;
                            else if ("versionName".equals(aName)) verName = val;
                            else if ("versionCode".equals(aName)) verCode = parseLongSafe(val);
                            else if ("split".equals(aName)) splitName = val;
                            else if ("configForSplit".equals(aName)) configForSplit = val;
                            else if ("isFeatureSplit".equals(aName)) isFeatureSplit = "true".equalsIgnoreCase(val);
                        } else if ("uses-sdk".equals(tagName)) {
                            if ("minSdkVersion".equals(aName)) minSdk = (int) parseLongSafe(val);
                            else if ("targetSdkVersion".equals(aName)) targetSdk = (int) parseLongSafe(val);
                        }
                    }

                    if ("uses-permission".equals(tagName) && !currentNameAttr.isEmpty()) {
                        permissions.add(currentNameAttr);
                    } else if ("activity".equals(tagName) && !currentNameAttr.isEmpty()) {
                        activities.add(currentNameAttr);
                    } else if ("service".equals(tagName) && !currentNameAttr.isEmpty()) {
                        services.add(currentNameAttr);
                    } else if ("receiver".equals(tagName) && !currentNameAttr.isEmpty()) {
                        receivers.add(currentNameAttr);
                    } else if ("provider".equals(tagName) && !currentNameAttr.isEmpty()) {
                        providers.add(currentNameAttr);
                    }

                    xml.append(">\n");
                    indent++;
                } else if (chunkType == CHUNK_END_TAG) {
                    buf.getInt(); // line
                    buf.getInt(); // comment
                    int nsIdx = buf.getInt();
                    int nameIdx = buf.getInt();
                    indent = Math.max(0, indent - 1);
                    String tagName = getString(strings, nameIdx);
                    String tagNs = getString(strings, nsIdx);
                    String qTag = (!tagNs.isEmpty() && nsPrefixes.containsKey(tagNs))
                            ? nsPrefixes.get(tagNs) + ":" + tagName : tagName;
                    appendIndent(xml, indent);
                    xml.append("</").append(qTag).append(">\n");
                } else if (chunkType == CHUNK_TEXT) {
                    buf.getInt(); // line
                    buf.getInt(); // comment
                    int textIdx = buf.getInt();
                    String txt = getString(strings, textIdx);
                    if (!txt.trim().isEmpty()) {
                        appendIndent(xml, indent);
                        xml.append(escapeXml(txt)).append('\n');
                    }
                }

                buf.position(chunkStart + chunkSize);
            }

            return new ParsedManifest(
                    true,
                    "",
                    xml.toString(),
                    pkgName,
                    verName,
                    verCode,
                    minSdk,
                    targetSdk,
                    splitName,
                    configForSplit,
                    isFeatureSplit,
                    permissions,
                    activities,
                    services,
                    receivers,
                    providers
            );
        } catch (Exception e) {
            return invalid("AXML parse error: " + e.getMessage());
        }
    }

    private static List<String> parseStringPool(ByteBuffer buf, int chunkStart) {
        int stringCount = buf.getInt();
        int styleCount = buf.getInt();
        int flags = buf.getInt();
        int stringsOffset = buf.getInt();
        buf.getInt(); // stylesOffset
        boolean isUtf8 = (flags & (1 << 8)) != 0;

        int[] offsets = new int[Math.max(0, stringCount)];
        for (int i = 0; i < stringCount; i++) {
            offsets[i] = buf.getInt();
        }
        // skip style offsets
        buf.position(buf.position() + Math.max(0, styleCount) * 4);

        List<String> list = new ArrayList<>(offsets.length);
        int poolDataStart = chunkStart + stringsOffset;
        byte[] raw = buf.array();
        for (int off : offsets) {
            int pos = poolDataStart + off;
            if (pos < 0 || pos >= raw.length) {
                list.add("");
                continue;
            }
            try {
                if (isUtf8) {
                    // skip char len (1 or 2 bytes)
                    pos += ((raw[pos] & 0x80) != 0) ? 2 : 1;
                    int byteLen;
                    if ((raw[pos] & 0x80) != 0) {
                        byteLen = ((raw[pos] & 0x7F) << 8) | (raw[pos + 1] & 0xFF);
                        pos += 2;
                    } else {
                        byteLen = raw[pos] & 0xFF;
                        pos += 1;
                    }
                    int safeLen = Math.min(byteLen, Math.max(0, raw.length - pos));
                    list.add(new String(raw, pos, safeLen, StandardCharsets.UTF_8));
                } else {
                    int charLen;
                    int lo = raw[pos] & 0xFF;
                    int hi = raw[pos + 1] & 0xFF;
                    int val = (hi << 8) | lo;
                    if ((val & 0x8000) != 0) {
                        int lo2 = raw[pos + 2] & 0xFF;
                        int hi2 = raw[pos + 3] & 0xFF;
                        charLen = ((val & 0x7FFF) << 16) | ((hi2 << 8) | lo2);
                        pos += 4;
                    } else {
                        charLen = val;
                        pos += 2;
                    }
                    int byteLen = Math.min(charLen * 2, Math.max(0, raw.length - pos));
                    list.add(new String(raw, pos, byteLen, StandardCharsets.UTF_16LE));
                }
            } catch (Exception e) {
                list.add("");
            }
        }
        return list;
    }

    private static String formatAttributeValue(int type, int data, int strIdx, List<String> strings) {
        switch (type) {
            case TYPE_STRING:
                return strIdx >= 0 ? getString(strings, strIdx) : getString(strings, data);
            case TYPE_REFERENCE:
                return String.format(Locale.US, "@0x%08X", data);
            case TYPE_ATTRIBUTE:
                return String.format(Locale.US, "?0x%08X", data);
            case TYPE_INT_BOOLEAN:
                return data != 0 ? "true" : "false";
            case TYPE_INT_HEX:
                return String.format(Locale.US, "0x%X", data);
            case TYPE_INT_DEC:
                return Integer.toString(data);
            case TYPE_FLOAT:
                return Float.toString(Float.intBitsToFloat(data));
            case TYPE_DIMENSION:
                return String.format(Locale.US, "%ddp", data >> 8);
            case TYPE_FRACTION:
                return String.format(Locale.US, "%.2f%%", (data >> 8) / 100f);
            case TYPE_NULL:
                return "";
            default:
                if (strIdx >= 0) {
                    return getString(strings, strIdx);
                }
                return String.format(Locale.US, "0x%08X", data);
        }
    }

    private static String getString(List<String> list, int idx) {
        if (idx < 0 || idx >= list.size()) return "";
        String s = list.get(idx);
        return s != null ? s : "";
    }

    private static long parseLongSafe(String s) {
        try {
            if (s.startsWith("0x") || s.startsWith("0X")) {
                return Long.parseLong(s.substring(2), 16);
            }
            return Long.parseLong(s);
        } catch (Exception e) {
            return 0L;
        }
    }

    private static void appendIndent(StringBuilder sb, int level) {
        for (int i = 0; i < level; i++) {
            sb.append("  ");
        }
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static ParsedManifest invalid(String msg) {
        return new ParsedManifest(false, msg, "", "", "", 0L, 0, 0, "", "", false,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }
}
