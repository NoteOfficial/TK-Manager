package com.example.core;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java Dalvik Executable (.dex) binary header, string pool, type, method, and class inspector.
 */
public final class DexInspector {

    public static final class DexSummary {
        public final boolean valid;
        public final String errorMessage;
        public final String dexVersion;
        public final long checksum;
        public final String sha1Hex;
        public final int fileSize;
        public final int stringCount;
        public final int typeCount;
        public final int protoCount;
        public final int fieldCount;
        public final int methodCount;
        public final int classCount;
        public final List<String> classes;
        public final List<String> sampleMethods;
        public final List<String> sampleStrings;
        public final String smaliOutline;

        public DexSummary(
                boolean valid,
                String errorMessage,
                String dexVersion,
                long checksum,
                String sha1Hex,
                int fileSize,
                int stringCount,
                int typeCount,
                int protoCount,
                int fieldCount,
                int methodCount,
                int classCount,
                List<String> classes,
                List<String> sampleMethods,
                List<String> sampleStrings,
                String smaliOutline
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.dexVersion = dexVersion;
            this.checksum = checksum;
            this.sha1Hex = sha1Hex;
            this.fileSize = fileSize;
            this.stringCount = stringCount;
            this.typeCount = typeCount;
            this.protoCount = protoCount;
            this.fieldCount = fieldCount;
            this.methodCount = methodCount;
            this.classCount = classCount;
            this.classes = classes;
            this.sampleMethods = sampleMethods;
            this.sampleStrings = sampleStrings;
            this.smaliOutline = smaliOutline;
        }
    }

    public static final class MultiDexSegment {
        public final int index;
        public final int offset;
        public final int fileSize;
        public final String version;

        public MultiDexSegment(int index, int offset, int fileSize, String version) {
            this.index = index;
            this.offset = offset;
            this.fileSize = fileSize;
            this.version = version;
        }
    }

    public static List<MultiDexSegment> listMultiDexSegments(byte[] data) {
        List<MultiDexSegment> segments = new ArrayList<>();
        if (data == null || data.length < 112) return segments;
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int offset = 0;
        int idx = 0;
        while (offset + 112 <= data.length && idx < 32) {
            if (data[offset] != 'd' || data[offset + 1] != 'e' || data[offset + 2] != 'x'
                    || data[offset + 3] != '\n' || data[offset + 7] != 0) {
                break;
            }
            String ver = new String(data, offset + 4, 3, StandardCharsets.US_ASCII);
            int fileSize = buf.getInt(offset + 32);
            if (fileSize < 112 || offset + fileSize > data.length) {
                fileSize = data.length - offset;
            }
            segments.add(new MultiDexSegment(idx, offset, fileSize, ver));
            idx++;
            // DEX 041 multi-dex containers concatenate subsequent DEX files right after file_size
            if (!"041".equals(ver)) break;
            int nextOff = offset + fileSize;
            if (nextOff >= data.length) break;
            offset = nextOff;
        }
        return segments;
    }

    public static byte[] extractDexSegment(byte[] container, int index) {
        List<MultiDexSegment> segs = listMultiDexSegments(container);
        if (index < 0 || index >= segs.size()) return container;
        MultiDexSegment s = segs.get(index);
        if (s.offset == 0 && s.fileSize == container.length) return container;
        byte[] out = new byte[s.fileSize];
        System.arraycopy(container, s.offset, out, 0, Math.min(s.fileSize, container.length - s.offset));
        return out;
    }

    private DexInspector() {}

    public static DexSummary inspect(byte[] data, int maxItemsPerList) {
        if (data == null || data.length < 112) {
            return invalid("Truncated DEX header (< 112 bytes)");
        }
        try {
            if (data[0] != 'd' || data[1] != 'e' || data[2] != 'x' || data[3] != '\n' || data[7] != 0) {
                return invalid("Invalid DEX magic signature");
            }
            String version = new String(data, 4, 3, StandardCharsets.US_ASCII);
            ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);

            buf.position(8);
            long checksum = buf.getInt() & 0xFFFFFFFFL;
            byte[] sha1 = new byte[20];
            buf.get(sha1);
            String sha1Hex = WorkspaceStorageEngine.toHex(sha1);

            int fileSize = buf.getInt();
            int headerSize = buf.getInt();
            int endianTag = buf.getInt();
            if (endianTag != 0x12345678) {
                return invalid(String.format(Locale.US, "Unsupported DEX endian tag: 0x%08X", endianTag));
            }
            buf.getInt(); // link_size
            buf.getInt(); // link_off
            buf.getInt(); // map_off
            int stringIdsSize = buf.getInt();
            int stringIdsOff = buf.getInt();
            int typeIdsSize = buf.getInt();
            int typeIdsOff = buf.getInt();
            int protoIdsSize = buf.getInt();
            int protoIdsOff = buf.getInt();
            int fieldIdsSize = buf.getInt();
            int fieldIdsOff = buf.getInt();
            int methodIdsSize = buf.getInt();
            int methodIdsOff = buf.getInt();
            int classDefsSize = buf.getInt();
            int classDefsOff = buf.getInt();

            // Decode string pool (capped safely for huge dex files so UI remains snappy)
            int decodeStringLimit = Math.min(stringIdsSize, 40000);
            String[] strings = new String[decodeStringLimit];
            for (int i = 0; i < decodeStringLimit; i++) {
                int entryPos = stringIdsOff + i * 4;
                if (entryPos + 4 > data.length) break;
                int strDataOff = buf.getInt(entryPos);
                strings[i] = readMutf8String(data, strDataOff);
            }

            List<String> sampleStrings = new ArrayList<>();
            for (int i = 0; i < strings.length && sampleStrings.size() < maxItemsPerList; i++) {
                String s = strings[i];
                if (s != null && !s.isEmpty() && !s.startsWith("[") && s.length() <= 160) {
                    sampleStrings.add(s);
                }
            }

            // Decode types
            int decodeTypeLimit = Math.min(typeIdsSize, 20000);
            String[] types = new String[decodeTypeLimit];
            for (int i = 0; i < decodeTypeLimit; i++) {
                int pos = typeIdsOff + i * 4;
                if (pos + 4 > data.length) break;
                int descIdx = buf.getInt(pos);
                types[i] = (descIdx >= 0 && descIdx < strings.length && strings[descIdx] != null)
                        ? strings[descIdx] : ("type#" + descIdx);
            }

            // Decode classes
            List<String> classes = new ArrayList<>();
            int classLimit = Math.min(classDefsSize, maxItemsPerList);
            for (int i = 0; i < classLimit; i++) {
                int pos = classDefsOff + i * 32;
                if (pos + 32 > data.length) break;
                int classIdx = buf.getInt(pos);
                String cls = (classIdx >= 0 && classIdx < types.length && types[classIdx] != null)
                        ? types[classIdx] : ("Lunknown_" + classIdx + ";");
                classes.add(cls);
            }

            // Decode sample methods
            List<String> methods = new ArrayList<>();
            int methodLimit = Math.min(methodIdsSize, maxItemsPerList);
            for (int i = 0; i < methodLimit; i++) {
                int pos = methodIdsOff + i * 8;
                if (pos + 8 > data.length) break;
                int classIdx = buf.getShort(pos) & 0xFFFF;
                int protoIdx = buf.getShort(pos + 2) & 0xFFFF;
                int nameIdx = buf.getInt(pos + 4);
                String cls = (classIdx < types.length && types[classIdx] != null) ? types[classIdx] : ("type#" + classIdx);
                String mName = (nameIdx >= 0 && nameIdx < strings.length && strings[nameIdx] != null) ? strings[nameIdx] : ("m#" + nameIdx);
                methods.add(cls + "->" + mName + "(proto#" + protoIdx + ")");
            }

            StringBuilder smali = new StringBuilder();
            smali.append("# DEX Format v").append(version).append(" (Header ").append(headerSize).append(" bytes)\n");
            smali.append("# File Size: ").append(fileSize).append(" bytes | Checksum: 0x")
                    .append(Long.toHexString(checksum)).append('\n');
            smali.append("# SHA-1: ").append(sha1Hex).append('\n');
            smali.append("# Counts -> Strings: ").append(stringIdsSize)
                    .append(", Types: ").append(typeIdsSize)
                    .append(", Protos: ").append(protoIdsSize)
                    .append(", Fields: ").append(fieldIdsSize)
                    .append(", Methods: ").append(methodIdsSize)
                    .append(", Classes: ").append(classDefsSize).append("\n\n");

            int previewCls = Math.min(classes.size(), 60);
            for (int i = 0; i < previewCls; i++) {
                smali.append(".class public ").append(classes.get(i)).append('\n');
                smali.append(".super Ljava/lang/Object;\n");
                String prefix = classes.get(i) + "->";
                int mShown = 0;
                for (String m : methods) {
                    if (m.startsWith(prefix)) {
                        smali.append("  .method ").append(m.substring(prefix.length())).append('\n');
                        if (++mShown >= 6) break;
                    }
                }
                smali.append(".end class\n\n");
            }

            return new DexSummary(
                    true,
                    "",
                    version,
                    checksum,
                    sha1Hex,
                    fileSize,
                    stringIdsSize,
                    typeIdsSize,
                    protoIdsSize,
                    fieldIdsSize,
                    methodIdsSize,
                    classDefsSize,
                    classes,
                    methods,
                    sampleStrings,
                    smali.toString()
            );
        } catch (Exception e) {
            return invalid("DEX parse failed: " + e.getMessage());
        }
    }

    private static String readMutf8String(byte[] data, int offset) {
        if (offset < 0 || offset >= data.length) return "";
        int pos = offset;
        // Skip ULEB128 utf16_size
        for (int i = 0; i < 5 && pos < data.length; i++) {
            int b = data[pos++] & 0xFF;
            if ((b & 0x80) == 0) break;
        }
        int start = pos;
        int end = pos;
        int maxEnd = Math.min(data.length, start + 512);
        while (end < maxEnd && data[end] != 0) {
            end++;
        }
        return new String(data, start, end - start, StandardCharsets.UTF_8);
    }

    private static DexSummary invalid(String msg) {
        return new DexSummary(false, msg, "", 0L, "", 0, 0, 0, 0, 0, 0, 0,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), "");
    }
}
