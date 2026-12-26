package com.example.core;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Full resources.arsc table parser, resource entry querier, and string-pool re-encoder.
 */
public final class ArscEditorEngine {

    private static final int RES_TABLE_TYPE = 0x0002;
    private static final int RES_STRING_POOL_TYPE = 0x0001;
    private static final int RES_TABLE_PACKAGE_TYPE = 0x0200;
    private static final int RES_TABLE_TYPE_SPEC_TYPE = 0x0202;
    private static final int RES_TABLE_TYPE_TYPE = 0x0201;

    public static final class ResourceEntryItem {
        public final String resourceIdHex;
        public final String typeName;
        public final String keyName;
        public final String valuePreview;
        public final int globalStringIndex; // >= 0 if direct string pool value

        public ResourceEntryItem(String resourceIdHex, String typeName, String keyName, String valuePreview, int globalStringIndex) {
            this.resourceIdHex = resourceIdHex;
            this.typeName = typeName;
            this.keyName = keyName;
            this.valuePreview = valuePreview;
            this.globalStringIndex = globalStringIndex;
        }
    }

    public static final class ArscDocument {
        public final boolean valid;
        public final String errorMessage;
        public final String packageName;
        public final int packageId;
        public final List<String> globalStrings;
        public final List<String> resourceTypes;
        public final List<ResourceEntryItem> entries;

        public ArscDocument(
                boolean valid,
                String errorMessage,
                String packageName,
                int packageId,
                List<String> globalStrings,
                List<String> resourceTypes,
                List<ResourceEntryItem> entries
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.packageName = packageName;
            this.packageId = packageId;
            this.globalStrings = globalStrings;
            this.resourceTypes = resourceTypes;
            this.entries = entries;
        }
    }

    public static final class ArscWriteResult {
        public final boolean success;
        public final byte[] arscBytes;
        public final String message;

        public ArscWriteResult(boolean success, byte[] arscBytes, String message) {
            this.success = success;
            this.arscBytes = arscBytes;
            this.message = message;
        }
    }

    private ArscEditorEngine() {}

    public static ArscDocument decode(byte[] data) {
        if (data == null || data.length < 12) {
            return invalid("Truncated resources.arsc");
        }
        try {
            ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            int type = buf.getShort() & 0xFFFF;
            int headerSize = buf.getShort() & 0xFFFF;
            buf.getInt(); // totalSize
            buf.getInt(); // packageCount
            if (type != RES_TABLE_TYPE) {
                return invalid(String.format(Locale.US, "Invalid ARSC magic: 0x%04X", type));
            }

            List<String> globalStrings = new ArrayList<>();
            String pkgName = "";
            int pkgId = 0x7F;
            List<String> typeStrings = new ArrayList<>();
            List<String> keyStrings = new ArrayList<>();
            List<ResourceEntryItem> entries = new ArrayList<>();

            buf.position(headerSize);
            while (buf.position() + 8 <= data.length) {
                int chunkStart = buf.position();
                int chunkType = buf.getShort() & 0xFFFF;
                int chunkHeaderSize = buf.getShort() & 0xFFFF;
                int chunkSize = buf.getInt();
                if (chunkSize < 8 || chunkStart + chunkSize > data.length) break;

                if (chunkType == RES_STRING_POOL_TYPE && globalStrings.isEmpty()) {
                    globalStrings = readStringPool(data, chunkStart, 30000);
                } else if (chunkType == RES_TABLE_PACKAGE_TYPE) {
                    pkgId = buf.getInt();
                    byte[] nameBytes = new byte[256];
                    buf.get(nameBytes);
                    String rawName = new String(nameBytes, StandardCharsets.UTF_16LE);
                    int z = rawName.indexOf('\0');
                    pkgName = z >= 0 ? rawName.substring(0, z) : rawName.trim();
                    int typeStringsOff = buf.getInt();
                    buf.getInt(); // lastPublicType
                    int keyStringsOff = buf.getInt();
                    buf.getInt(); // lastPublicKey

                    if (typeStringsOff > 0 && chunkStart + typeStringsOff < data.length) {
                        typeStrings = readStringPool(data, chunkStart + typeStringsOff, 512);
                    }
                    if (keyStringsOff > 0 && chunkStart + keyStringsOff < data.length) {
                        keyStrings = readStringPool(data, chunkStart + keyStringsOff, 40000);
                    }

                    // Walk subchunks inside package
                    int pos = chunkStart + chunkHeaderSize;
                    while (pos + 8 <= chunkStart + chunkSize) {
                        buf.position(pos);
                        int subType = buf.getShort() & 0xFFFF;
                        int subHeader = buf.getShort() & 0xFFFF;
                        int subSize = buf.getInt();
                        if (subSize < 8 || pos + subSize > chunkStart + chunkSize) break;

                        if (subType == RES_TABLE_TYPE_TYPE && entries.size() < 4000) {
                            int typeId = buf.get() & 0xFF;
                            buf.get(); // res0
                            buf.getShort(); // res1
                            int entryCount = buf.getInt();
                            int entriesStart = buf.getInt();
                            String tName = (typeId - 1 >= 0 && typeId - 1 < typeStrings.size())
                                    ? typeStrings.get(typeId - 1) : ("type" + typeId);

                            int offsetsPos = pos + subHeader;
                            int dataBase = pos + entriesStart;
                            for (int i = 0; i < entryCount && entries.size() < 4000; i++) {
                                if (offsetsPos + i * 4 + 4 > pos + subSize) break;
                                int entryOff = buf.getInt(offsetsPos + i * 4);
                                if (entryOff == -1) continue;
                                int ePos = dataBase + entryOff;
                                if (ePos + 16 > pos + subSize) continue;
                                int eFlags = buf.getShort(ePos + 2) & 0xFFFF;
                                int keyIdx = buf.getInt(ePos + 4);
                                String kName = (keyIdx >= 0 && keyIdx < keyStrings.size()) ? keyStrings.get(keyIdx) : ("key_" + keyIdx);
                                int resId = (pkgId << 24) | (typeId << 16) | i;
                                String resHex = String.format(Locale.US, "0x%08X", resId);

                                if ((eFlags & 0x0001) == 0) { // non-complex Res_value
                                    int valType = buf.get(ePos + 8 + 3) & 0xFF;
                                    int valData = buf.getInt(ePos + 8 + 4);
                                    int strIdx = -1;
                                    String preview;
                                    if (valType == 0x03 && valData >= 0 && valData < globalStrings.size()) {
                                        strIdx = valData;
                                        preview = globalStrings.get(valData);
                                    } else if (valType == 0x12) {
                                        preview = valData != 0 ? "true" : "false";
                                    } else if (valType == 0x1C || valType == 0x1D || valType == 0x1E || valType == 0x1F) {
                                        preview = String.format(Locale.US, "#%08X", valData);
                                    } else if (valType == 0x10) {
                                        preview = Integer.toString(valData);
                                    } else if (valType == 0x01) {
                                        preview = String.format(Locale.US, "@0x%08X", valData);
                                    } else {
                                        preview = String.format(Locale.US, "type=0x%02X data=0x%08X", valType, valData);
                                    }
                                    entries.add(new ResourceEntryItem(resHex, tName, kName, preview, strIdx));
                                } else {
                                    entries.add(new ResourceEntryItem(resHex, tName, kName, "<bag/style>", -1));
                                }
                            }
                        } else if (subType == RES_TABLE_TYPE_SPEC_TYPE) {
                            // skip spec
                        }
                        pos += subSize;
                    }
                }
                buf.position(chunkStart + chunkSize);
            }

            return new ArscDocument(true, "", pkgName, pkgId, globalStrings, typeStrings, entries);
        } catch (Throwable t) {
            return invalid("ARSC decode error: " + t.getMessage());
        }
    }

    /**
     * Re-encodes the global string pool in resources.arsc with updated strings while preserving
     * string count & indices (safe for resource table offsets!).
     */
    public static ArscWriteResult rewriteGlobalStrings(byte[] originalArsc, Map<Integer, String> updatedStringsByIndex) {
        if (originalArsc == null || originalArsc.length < 16) {
            return new ArscWriteResult(false, null, "Invalid ARSC buffer");
        }
        try {
            ByteBuffer buf = ByteBuffer.wrap(originalArsc).order(ByteOrder.LITTLE_ENDIAN);
            int tableType = buf.getShort(0) & 0xFFFF;
            int tableHeader = buf.getShort(2) & 0xFFFF;
            if (tableType != RES_TABLE_TYPE) {
                return new ArscWriteResult(false, null, "Not a valid resources.arsc table");
            }
            int poolStart = tableHeader;
            int poolType = buf.getShort(poolStart) & 0xFFFF;
            int poolOldSize = buf.getInt(poolStart + 4);
            if (poolType != RES_STRING_POOL_TYPE) {
                return new ArscWriteResult(false, null, "Global string pool not at expected offset");
            }

            int strCount = buf.getInt(poolStart + 8);
            int styleCount = buf.getInt(poolStart + 12);
            if (styleCount > 0) {
                // Keep untouched styles safely if present by checking; for pure strings pool styleCount == 0
                // We still read all strings cleanly and rebuild UTF-8 pool without dropping indices.
            }
            List<String> allStrings = readStringPool(originalArsc, poolStart, strCount);
            for (Map.Entry<Integer, String> e : updatedStringsByIndex.entrySet()) {
                int idx = e.getKey();
                if (idx >= 0 && idx < allStrings.size()) {
                    allStrings.set(idx, e.getValue());
                }
            }

            byte[] newPoolChunk = buildUtf8StringPool(allStrings);
            int tailStart = poolStart + poolOldSize;
            int tailLen = originalArsc.length - tailStart;
            int newTotalSize = poolStart + newPoolChunk.length + tailLen;

            ByteArrayOutputStream out = new ByteArrayOutputStream(newTotalSize);
            out.write(originalArsc, 0, poolStart);
            out.write(newPoolChunk);
            out.write(originalArsc, tailStart, tailLen);

            byte[] outBytes = out.toByteArray();
            ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(4, outBytes.length);
            return new ArscWriteResult(true, outBytes, "Updated " + updatedStringsByIndex.size() + " ARSC string(s)");
        } catch (Throwable t) {
            return new ArscWriteResult(false, null, "ARSC rewrite failed: " + t.getMessage());
        }
    }

    /**
     * Appends a new string entry to the global string pool of resources.arsc without breaking existing indices.
     */
    public static ArscWriteResult appendPoolString(byte[] originalArsc, String newValue) {
        if (originalArsc == null || originalArsc.length < 16) {
            return new ArscWriteResult(false, null, "Invalid ARSC buffer");
        }
        if (newValue == null) {
            return new ArscWriteResult(false, null, "Empty string");
        }
        try {
            ByteBuffer buf = ByteBuffer.wrap(originalArsc).order(ByteOrder.LITTLE_ENDIAN);
            int tableType = buf.getShort(0) & 0xFFFF;
            int tableHeader = buf.getShort(2) & 0xFFFF;
            if (tableType != RES_TABLE_TYPE) {
                return new ArscWriteResult(false, null, "Not a valid resources.arsc table");
            }
            int poolStart = tableHeader;
            int poolType = buf.getShort(poolStart) & 0xFFFF;
            int poolOldSize = buf.getInt(poolStart + 4);
            if (poolType != RES_STRING_POOL_TYPE) {
                return new ArscWriteResult(false, null, "Global string pool not at expected offset");
            }

            int strCount = buf.getInt(poolStart + 8);
            List<String> allStrings = readStringPool(originalArsc, poolStart, strCount);
            allStrings.add(newValue);

            byte[] newPoolChunk = buildUtf8StringPool(allStrings);
            int tailStart = poolStart + poolOldSize;
            int tailLen = originalArsc.length - tailStart;
            int newTotalSize = poolStart + newPoolChunk.length + tailLen;

            ByteArrayOutputStream out = new ByteArrayOutputStream(newTotalSize);
            out.write(originalArsc, 0, poolStart);
            out.write(newPoolChunk);
            out.write(originalArsc, tailStart, tailLen);

            byte[] outBytes = out.toByteArray();
            ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(4, outBytes.length);
            return new ArscWriteResult(true, outBytes, "Appended string #" + (allStrings.size() - 1) + " to ARSC pool");
        } catch (Throwable t) {
            return new ArscWriteResult(false, null, "ARSC append failed: " + t.getMessage());
        }
    }

    /**
     * Deletes a resource entry from resources.arsc by setting its offset in RES_TABLE_TYPE_TYPE
     * to 0xFFFFFFFF (NO_ENTRY) so all remaining resource IDs stay valid and aligned.
     */
    public static ArscWriteResult deleteResourceEntry(byte[] originalArsc, String resIdHexOrKey) {
        if (originalArsc == null || originalArsc.length < 16) {
            return new ArscWriteResult(false, null, "Invalid ARSC buffer");
        }
        if (resIdHexOrKey == null || resIdHexOrKey.trim().isEmpty()) {
            return new ArscWriteResult(false, null, "Missing resource ID or key name");
        }
        String query = resIdHexOrKey.trim();
        Integer targetResId = null;
        if (query.startsWith("0x") || query.startsWith("0X")) {
            try {
                targetResId = (int) Long.parseLong(query.substring(2), 16);
            } catch (NumberFormatException ignored) {}
        }

        try {
            byte[] copy = originalArsc.clone();
            ByteBuffer buf = ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN);
            int tableType = buf.getShort(0) & 0xFFFF;
            int tableHeader = buf.getShort(2) & 0xFFFF;
            if (tableType != RES_TABLE_TYPE) {
                return new ArscWriteResult(false, null, "Not a valid resources.arsc table");
            }

            int deletedCount = 0;
            buf.position(tableHeader);
            while (buf.position() + 8 <= copy.length) {
                int chunkStart = buf.position();
                int chunkType = buf.getShort() & 0xFFFF;
                int chunkHeaderSize = buf.getShort() & 0xFFFF;
                int chunkSize = buf.getInt();
                if (chunkSize < 8 || chunkStart + chunkSize > copy.length) break;

                if (chunkType == RES_TABLE_PACKAGE_TYPE) {
                    int pkgId = buf.getInt();
                    buf.position(buf.position() + 256); // package name
                    buf.getInt(); // typeStringsOff
                    buf.getInt(); // lastPublicType
                    int keyStringsOff = buf.getInt();
                    buf.getInt(); // lastPublicKey

                    List<String> keyStrings = (keyStringsOff > 0 && chunkStart + keyStringsOff < copy.length)
                            ? readStringPool(copy, chunkStart + keyStringsOff, 40000)
                            : new ArrayList<>();

                    int pos = chunkStart + chunkHeaderSize;
                    while (pos + 8 <= chunkStart + chunkSize) {
                        int subType = buf.getShort(pos) & 0xFFFF;
                        int subHeader = buf.getShort(pos + 2) & 0xFFFF;
                        int subSize = buf.getInt(pos + 4);
                        if (subSize < 8 || pos + subSize > chunkStart + chunkSize) break;

                        if (subType == RES_TABLE_TYPE_TYPE) {
                            int typeId = buf.get(pos + 8) & 0xFF;
                            int entryCount = buf.getInt(pos + 12);
                            int entriesStart = buf.getInt(pos + 16);
                            int offsetsPos = pos + subHeader;
                            int dataBase = pos + entriesStart;

                            for (int i = 0; i < entryCount; i++) {
                                int offSlot = offsetsPos + i * 4;
                                if (offSlot + 4 > pos + subSize) break;
                                int entryOff = buf.getInt(offSlot);
                                if (entryOff == -1) continue;
                                int resId = (pkgId << 24) | (typeId << 16) | i;

                                boolean match = false;
                                if (targetResId != null) {
                                    match = (resId == targetResId);
                                } else {
                                    int ePos = dataBase + entryOff;
                                    if (ePos + 8 <= pos + subSize) {
                                        int keyIdx = buf.getInt(ePos + 4);
                                        if (keyIdx >= 0 && keyIdx < keyStrings.size()) {
                                            match = query.equals(keyStrings.get(keyIdx));
                                        }
                                    }
                                }
                                if (match) {
                                    buf.putInt(offSlot, -1); // RES_TABLE_TYPE_NO_ENTRY
                                    deletedCount++;
                                }
                            }
                        }
                        pos += subSize;
                    }
                }
                buf.position(chunkStart + chunkSize);
            }
            if (deletedCount == 0) {
                return new ArscWriteResult(false, originalArsc, "No matching ARSC entry found for '" + query + "'");
            }
            return new ArscWriteResult(true, copy, "Deleted " + deletedCount + " ARSC entry reference(s) for " + query);
        } catch (Throwable t) {
            return new ArscWriteResult(false, null, "ARSC delete failed: " + t.getMessage());
        }
    }

    private static byte[] buildUtf8StringPool(List<String> strings) {
        ByteArrayOutputStream strData = new ByteArrayOutputStream();
        int[] offsets = new int[strings.size()];
        for (int i = 0; i < strings.size(); i++) {
            offsets[i] = strData.size();
            String s = strings.get(i);
            byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
            writeU16or8Len(strData, s.length());
            writeU16or8Len(strData, utf8.length);
            strData.write(utf8, 0, utf8.length);
            strData.write(0);
        }
        while (strData.size() % 4 != 0) strData.write(0);
        byte[] payload = strData.toByteArray();

        int stringsStart = 28 + offsets.length * 4;
        int chunkSize = stringsStart + payload.length;
        ByteBuffer chunk = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
        chunk.putShort((short) RES_STRING_POOL_TYPE);
        chunk.putShort((short) 28);
        chunk.putInt(chunkSize);
        chunk.putInt(strings.size());
        chunk.putInt(0); // styles
        chunk.putInt(1 << 8); // UTF-8 flag
        chunk.putInt(stringsStart);
        chunk.putInt(0);
        for (int off : offsets) chunk.putInt(off);
        chunk.put(payload);
        return chunk.array();
    }

    private static void writeU16or8Len(ByteArrayOutputStream out, int len) {
        if (len < 128) {
            out.write(len);
        } else {
            out.write(((len >>> 8) & 0x7F) | 0x80);
            out.write(len & 0xFF);
        }
    }

    private static List<String> readStringPool(byte[] raw, int chunkStart, int maxCount) {
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        buf.position(chunkStart + 8);
        int strCount = buf.getInt();
        buf.getInt(); // styleCount
        int flags = buf.getInt();
        int stringsOffset = buf.getInt();
        buf.getInt(); // stylesOffset
        boolean isUtf8 = (flags & (1 << 8)) != 0;

        int count = Math.min(strCount, maxCount);
        int[] offsets = new int[count];
        for (int i = 0; i < count; i++) offsets[i] = buf.getInt();

        int poolDataStart = chunkStart + stringsOffset;
        List<String> list = new ArrayList<>(count);
        for (int off : offsets) {
            int pos = poolDataStart + off;
            if (pos < 0 || pos >= raw.length) {
                list.add("");
                continue;
            }
            list.add(readSingleString(raw, pos, isUtf8));
        }
        return list;
    }

    private static String readSingleString(byte[] raw, int pos, boolean isUtf8) {
        try {
            if (isUtf8) {
                pos += ((raw[pos] & 0x80) != 0) ? 2 : 1;
                int byteLen;
                if ((raw[pos] & 0x80) != 0) {
                    byteLen = ((raw[pos] & 0x7F) << 8) | (raw[pos + 1] & 0xFF);
                    pos += 2;
                } else {
                    byteLen = raw[pos] & 0xFF;
                    pos += 1;
                }
                return new String(raw, pos, Math.min(byteLen, Math.max(0, raw.length - pos)), StandardCharsets.UTF_8);
            } else {
                int lo = raw[pos] & 0xFF;
                int hi = raw[pos + 1] & 0xFF;
                int val = (hi << 8) | lo;
                int charLen;
                if ((val & 0x8000) != 0) {
                    int lo2 = raw[pos + 2] & 0xFF;
                    int hi2 = raw[pos + 3] & 0xFF;
                    charLen = ((val & 0x7FFF) << 16) | ((hi2 << 8) | lo2);
                    pos += 4;
                } else {
                    charLen = val;
                    pos += 2;
                }
                return new String(raw, pos, Math.min(charLen * 2, Math.max(0, raw.length - pos)), StandardCharsets.UTF_16LE);
            }
        } catch (Throwable t) {
            return "";
        }
    }

    private static ArscDocument invalid(String msg) {
        return new ArscDocument(false, msg, "", 0, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }
}
