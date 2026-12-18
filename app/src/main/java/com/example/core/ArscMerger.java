package com.example.core;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java binary resources.arsc config-chunk merger for same-package split APKs
 * (e.g. split_config.en.apk, split_config.xhdpi.apk).
 * Merges missing global/key/type strings and appends non-duplicate RES_TABLE_TYPE chunks
 * with remapped indices. Preserves styled string pools intact and validates output.
 */
public final class ArscMerger {

    private static final int RES_TABLE_TYPE = 0x0002;
    private static final int RES_STRING_POOL_TYPE = 0x0001;
    private static final int RES_TABLE_PACKAGE_TYPE = 0x0200;
    private static final int RES_TABLE_TYPE_TYPE = 0x0201;
    private static final int TYPE_STRING = 0x03;
    private static final int FLAG_COMPLEX = 0x0001;
    private static final int FLAG_SPARSE = 0x0001;
    private static final int FLAG_OFFSET16 = 0x0002;

    public static final class MergeArscResult {
        public final boolean modified;
        public final byte[] arscBytes;
        public final int mergedTypeChunks;
        public final int addedStrings;
        public final String note;

        public MergeArscResult(boolean modified, byte[] arscBytes, int mergedTypeChunks, int addedStrings, String note) {
            this.modified = modified;
            this.arscBytes = arscBytes;
            this.mergedTypeChunks = mergedTypeChunks;
            this.addedStrings = addedStrings;
            this.note = note;
        }
    }

    private ArscMerger() {}

    public static MergeArscResult mergeSplitArsc(byte[] baseArsc, List<byte[]> splitArscList) {
        if (baseArsc == null || baseArsc.length < 16 || splitArscList == null || splitArscList.isEmpty()) {
            return new MergeArscResult(false, baseArsc, 0, 0, "");
        }
        try {
            ParsedArsc base = parseTable(baseArsc);
            if (base == null || base.packageStart < 0) {
                return new MergeArscResult(false, baseArsc, 0, 0, "Base ARSC layout unsupported; kept untouched");
            }
            if (base.globalHasStyles || base.keyHasStyles || base.typeHasStyles) {
                return new MergeArscResult(false, baseArsc, 0, 0, "Styled ARSC pool detected; kept base resources.arsc intact");
            }

            Map<String, Integer> globalIndex = buildIndexMap(base.globalStrings);
            Map<String, Integer> typeIndex = buildIndexMap(base.typeStrings);
            Map<String, Integer> keyIndex = buildIndexMap(base.keyStrings);

            int initialGlobalCount = base.globalStrings.size();
            int initialTypeCount = base.typeStrings.size();
            int initialKeyCount = base.keyStrings.size();

            Set<String> existingConfigs = new HashSet<>();
            for (byte[] chunk : base.existingTypeChunkSignatures) {
                existingConfigs.add(Arrays.toString(chunk));
            }

            ByteArrayOutputStream appendedChunks = new ByteArrayOutputStream();
            int mergedChunks = 0;

            for (byte[] splitBytes : splitArscList) {
                if (splitBytes == null || splitBytes.length < 16) continue;
                ParsedArsc split = parseTable(splitBytes);
                if (split == null || split.packageStart < 0) continue;
                if (split.packageId != base.packageId) continue;
                if (split.globalHasStyles || split.keyHasStyles || split.typeHasStyles) continue;

                // Remap tables
                int[] globalMap = new int[split.globalStrings.size()];
                for (int i = 0; i < split.globalStrings.size(); i++) {
                    String s = split.globalStrings.get(i);
                    Integer existing = globalIndex.get(s);
                    if (existing != null) {
                        globalMap[i] = existing;
                    } else {
                        int idx = base.globalStrings.size();
                        base.globalStrings.add(s);
                        globalIndex.put(s, idx);
                        globalMap[i] = idx;
                    }
                }

                int[] typeMap = new int[split.typeStrings.size()];
                for (int i = 0; i < split.typeStrings.size(); i++) {
                    String s = split.typeStrings.get(i);
                    Integer existing = typeIndex.get(s);
                    if (existing != null) {
                        typeMap[i] = existing;
                    } else {
                        int idx = base.typeStrings.size();
                        base.typeStrings.add(s);
                        typeIndex.put(s, idx);
                        typeMap[i] = idx;
                    }
                }

                int[] keyMap = new int[split.keyStrings.size()];
                for (int i = 0; i < split.keyStrings.size(); i++) {
                    String s = split.keyStrings.get(i);
                    Integer existing = keyIndex.get(s);
                    if (existing != null) {
                        keyMap[i] = existing;
                    } else {
                        int idx = base.keyStrings.size();
                        base.keyStrings.add(s);
                        keyIndex.put(s, idx);
                        keyMap[i] = idx;
                    }
                }

                for (ChunkSlice slice : split.typeChunks) {
                    byte[] copy = Arrays.copyOfRange(splitBytes, slice.offset, slice.offset + slice.size);
                    ByteBuffer cb = ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN);
                    int subHeader = cb.getShort(2) & 0xFFFF;
                    int typeId1Based = cb.get(8) & 0xFF;
                    int flags = cb.get(10) & 0xFF;
                    int entryCount = cb.getInt(12);
                    int entriesStart = cb.getInt(16);

                    if (typeId1Based < 1 || typeId1Based > typeMap.length) continue;
                    int newTypeId1Based = typeMap[typeId1Based - 1] + 1;
                    cb.put(8, (byte) newTypeId1Based);

                    // Build signature (newTypeId + ResTable_config bytes)
                    int configLen = Math.max(0, subHeader - 20);
                    byte[] sig = new byte[1 + configLen];
                    sig[0] = (byte) newTypeId1Based;
                    if (configLen > 0 && 20 + configLen <= copy.length) {
                        System.arraycopy(copy, 20, sig, 1, configLen);
                    }
                    String sigKey = Arrays.toString(sig);
                    if (existingConfigs.contains(sigKey)) {
                        continue;
                    }

                    // Remap entry keys & global string indices
                    boolean sparseOrOffset16 = (flags & (FLAG_SPARSE | FLAG_OFFSET16)) != 0;
                    if (sparseOrOffset16) {
                        // Skip sparse/offset16 chunks cleanly to avoid offset corruption
                        continue;
                    }
                    boolean safe = true;
                    for (int i = 0; i < entryCount; i++) {
                        int offPos = subHeader + i * 4;
                        if (offPos + 4 > copy.length) { safe = false; break; }
                        int eOff = cb.getInt(offPos);
                        if (eOff == -1) continue;
                        int ePos = entriesStart + eOff;
                        if (ePos + 8 > copy.length) { safe = false; break; }
                        int eSize = cb.getShort(ePos) & 0xFFFF;
                        int eFlags = cb.getShort(ePos + 2) & 0xFFFF;
                        int kIdx = cb.getInt(ePos + 4);
                        if (kIdx >= 0 && kIdx < keyMap.length) {
                            cb.putInt(ePos + 4, keyMap[kIdx]);
                        }
                        if ((eFlags & FLAG_COMPLEX) == 0) {
                            if (ePos + eSize + 8 <= copy.length) {
                                int vType = cb.get(ePos + eSize + 3) & 0xFF;
                                int vData = cb.getInt(ePos + eSize + 4);
                                if (vType == TYPE_STRING && vData >= 0 && vData < globalMap.length) {
                                    cb.putInt(ePos + eSize + 4, globalMap[vData]);
                                }
                            }
                        } else {
                            // ResTable_map_entry
                            if (ePos + 16 <= copy.length) {
                                int mapCount = cb.getInt(ePos + 12);
                                int mPos = ePos + Math.max(eSize, 16);
                                for (int m = 0; m < mapCount; m++) {
                                    if (mPos + 12 > copy.length) break;
                                    int vType = cb.get(mPos + 7) & 0xFF;
                                    int vData = cb.getInt(mPos + 8);
                                    if (vType == TYPE_STRING && vData >= 0 && vData < globalMap.length) {
                                        cb.putInt(mPos + 8, globalMap[vData]);
                                    }
                                    mPos += 12;
                                }
                            }
                        }
                    }
                    if (!safe) continue;
                    existingConfigs.add(sigKey);
                    appendedChunks.write(copy, 0, copy.length);
                    mergedChunks++;
                }
            }

            if (mergedChunks == 0) {
                return new MergeArscResult(false, baseArsc, 0, 0, "");
            }

            int addedStrings = (base.globalStrings.size() - initialGlobalCount)
                    + (base.typeStrings.size() - initialTypeCount)
                    + (base.keyStrings.size() - initialKeyCount);

            // Rebuild table only when new type chunks were actually merged
            byte[] newGlobalPool = buildStringPool(base.globalStrings, base.globalIsUtf8);
            byte[] newTypePool = buildStringPool(base.typeStrings, base.typeIsUtf8);
            byte[] newKeyPool = buildStringPool(base.keyStrings, base.keyIsUtf8);

            // Package chunk: header + typePool + keyPool + original package body (after type/key pools) + appended chunks
            int pkgHeaderSize = ByteBuffer.wrap(baseArsc, base.packageStart + 2, 2).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xFFFF;
            byte[] pkgHeader = Arrays.copyOfRange(baseArsc, base.packageStart, base.packageStart + pkgHeaderSize);
            int newTypeStringsOff = pkgHeaderSize;
            int newKeyStringsOff = pkgHeaderSize + newTypePool.length;
            ByteBuffer pkgHb = ByteBuffer.wrap(pkgHeader).order(ByteOrder.LITTLE_ENDIAN);
            pkgHb.putInt(268, newTypeStringsOff);
            pkgHb.putInt(276, newKeyStringsOff);

            byte[] pkgTail = base.packageBodyBytes;
            byte[] newTypeChunks = appendedChunks.toByteArray();
            int newPkgSize = pkgHeader.length + newTypePool.length + newKeyPool.length + pkgTail.length + newTypeChunks.length;
            pkgHb.putInt(4, newPkgSize);

            int tableHeaderSize = ByteBuffer.wrap(baseArsc, 2, 2).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xFFFF;
            byte[] tableHeader = Arrays.copyOfRange(baseArsc, 0, tableHeaderSize);
            byte[] afterPkg = Arrays.copyOfRange(baseArsc, base.packageStart + base.packageSize, baseArsc.length);
            int newTotalSize = tableHeader.length + newGlobalPool.length + newPkgSize + afterPkg.length;
            ByteBuffer.wrap(tableHeader).order(ByteOrder.LITTLE_ENDIAN).putInt(4, newTotalSize);

            ByteArrayOutputStream out = new ByteArrayOutputStream(newTotalSize);
            out.write(tableHeader);
            out.write(newGlobalPool);
            out.write(pkgHeader);
            out.write(newTypePool);
            out.write(newKeyPool);
            out.write(pkgTail);
            out.write(newTypeChunks);
            out.write(afterPkg);

            byte[] result = out.toByteArray();
            ArscEditorEngine.ArscDocument check = ArscEditorEngine.decode(result);
            if (!check.valid) {
                return new MergeArscResult(false, baseArsc, 0, 0, "ARSC validation failed; kept base resources.arsc");
            }
            return new MergeArscResult(true, result, mergedChunks, addedStrings,
                    "Merged " + mergedChunks + " split config chunk(s) (+" + addedStrings + " strings)");
        } catch (Throwable t) {
            return new MergeArscResult(false, baseArsc, 0, 0, "ARSC merge skipped: " + t.getMessage());
        }
    }

    private static Map<String, Integer> buildIndexMap(List<String> list) {
        Map<String, Integer> map = new HashMap<>(list.size() * 2);
        for (int i = 0; i < list.size(); i++) {
            map.putIfAbsent(list.get(i), i);
        }
        return map;
    }

    private static final class ChunkSlice {
        final int offset;
        final int size;
        ChunkSlice(int offset, int size) { this.offset = offset; this.size = size; }
    }

    private static final class ParsedArsc {
        List<String> globalStrings = new ArrayList<>();
        boolean globalIsUtf8 = true;
        boolean globalHasStyles = false;
        int packageStart = -1;
        int packageSize = 0;
        int packageId = 0x7F;
        List<String> typeStrings = new ArrayList<>();
        boolean typeIsUtf8 = true;
        boolean typeHasStyles = false;
        List<String> keyStrings = new ArrayList<>();
        boolean keyIsUtf8 = true;
        boolean keyHasStyles = false;
        byte[] packageBodyBytes = new byte[0];
        List<ChunkSlice> typeChunks = new ArrayList<>();
        List<byte[]> existingTypeChunkSignatures = new ArrayList<>();
    }

    private static ParsedArsc parseTable(byte[] raw) {
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        int type = buf.getShort(0) & 0xFFFF;
        int headerSize = buf.getShort(2) & 0xFFFF;
        if (type != RES_TABLE_TYPE || headerSize < 12 || headerSize > raw.length) return null;

        ParsedArsc out = new ParsedArsc();
        int pos = headerSize;
        while (pos + 8 <= raw.length) {
            int cType = buf.getShort(pos) & 0xFFFF;
            int cHeader = buf.getShort(pos + 2) & 0xFFFF;
            int cSize = buf.getInt(pos + 4);
            if (cSize < 8 || pos + cSize > raw.length) break;

            if (cType == RES_STRING_POOL_TYPE && out.globalStrings.isEmpty()) {
                PoolData pd = readPool(raw, pos, cSize);
                out.globalStrings = pd.strings;
                out.globalIsUtf8 = pd.isUtf8;
                out.globalHasStyles = pd.styleCount > 0;
            } else if (cType == RES_TABLE_PACKAGE_TYPE && out.packageStart < 0) {
                if (cHeader < 284 || pos + cHeader > raw.length) return null;
                out.packageStart = pos;
                out.packageSize = cSize;
                out.packageId = buf.getInt(pos + 8);
                int typeOff = buf.getInt(pos + 268);
                int keyOff = buf.getInt(pos + 276);
                int typePos = pos + typeOff;
                int keyPos = pos + keyOff;
                if (typePos + 28 > pos + cSize || keyPos + 28 > pos + cSize) return null;
                int typeSize = buf.getInt(typePos + 4);
                int keySize = buf.getInt(keyPos + 4);
                if (typeSize < 28 || keySize < 28 || typePos + typeSize > pos + cSize || keyPos + keySize > pos + cSize) return null;

                PoolData tpd = readPool(raw, typePos, typeSize);
                out.typeStrings = tpd.strings;
                out.typeIsUtf8 = tpd.isUtf8;
                out.typeHasStyles = tpd.styleCount > 0;

                PoolData kpd = readPool(raw, keyPos, keySize);
                out.keyStrings = kpd.strings;
                out.keyIsUtf8 = kpd.isUtf8;
                out.keyHasStyles = kpd.styleCount > 0;

                int bodyStart = Math.max(typePos + typeSize, keyPos + keySize);
                int bodyEnd = pos + cSize;
                if (bodyStart <= bodyEnd) {
                    out.packageBodyBytes = Arrays.copyOfRange(raw, bodyStart, bodyEnd);
                }

                int sub = bodyStart;
                while (sub + 8 <= bodyEnd) {
                    int sType = buf.getShort(sub) & 0xFFFF;
                    int sHeader = buf.getShort(sub + 2) & 0xFFFF;
                    int sSize = buf.getInt(sub + 4);
                    if (sSize < 8 || sub + sSize > bodyEnd) break;
                    if (sType == RES_TABLE_TYPE_TYPE && sHeader >= 20) {
                        out.typeChunks.add(new ChunkSlice(sub, sSize));
                        int tid = buf.get(sub + 8) & 0xFF;
                        int configLen = Math.max(0, sHeader - 20);
                        byte[] sig = new byte[1 + configLen];
                        sig[0] = (byte) tid;
                        if (configLen > 0 && sub + 20 + configLen <= bodyEnd) {
                            System.arraycopy(raw, sub + 20, sig, 1, configLen);
                        }
                        out.existingTypeChunkSignatures.add(sig);
                    }
                    sub += sSize;
                }
            }
            pos += cSize;
        }
        return out;
    }

    private static final class PoolData {
        final List<String> strings;
        final boolean isUtf8;
        final int styleCount;
        PoolData(List<String> strings, boolean isUtf8, int styleCount) {
            this.strings = strings; this.isUtf8 = isUtf8; this.styleCount = styleCount;
        }
    }

    private static PoolData readPool(byte[] raw, int start, int size) {
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        int strCount = buf.getInt(start + 8);
        int styleCount = buf.getInt(start + 12);
        int flags = buf.getInt(start + 16);
        int strOff = buf.getInt(start + 20);
        boolean isUtf8 = (flags & (1 << 8)) != 0;
        int end = Math.min(raw.length, start + size);

        List<String> list = new ArrayList<>(Math.max(0, strCount));
        int dataStart = start + strOff;
        for (int i = 0; i < strCount; i++) {
            int offPos = start + 28 + i * 4;
            if (offPos + 4 > end) { list.add(""); continue; }
            int p = dataStart + buf.getInt(offPos);
            if (p < 0 || p >= end) { list.add(""); continue; }
            try {
                if (isUtf8) {
                    p += ((raw[p] & 0x80) != 0) ? 2 : 1;
                    if (p >= end) { list.add(""); continue; }
                    int byteLen;
                    if ((raw[p] & 0x80) != 0) {
                        if (p + 1 >= end) { list.add(""); continue; }
                        byteLen = ((raw[p] & 0x7F) << 8) | (raw[p + 1] & 0xFF);
                        p += 2;
                    } else {
                        byteLen = raw[p] & 0xFF;
                        p += 1;
                    }
                    list.add(new String(raw, p, Math.min(byteLen, Math.max(0, end - p)), StandardCharsets.UTF_8));
                } else {
                    if (p + 1 >= end) { list.add(""); continue; }
                    int lo = raw[p] & 0xFF;
                    int hi = raw[p + 1] & 0xFF;
                    int val = (hi << 8) | lo;
                    int charLen;
                    if ((val & 0x8000) != 0) {
                        if (p + 3 >= end) { list.add(""); continue; }
                        int lo2 = raw[p + 2] & 0xFF;
                        int hi2 = raw[p + 3] & 0xFF;
                        charLen = ((val & 0x7FFF) << 16) | ((hi2 << 8) | lo2);
                        p += 4;
                    } else {
                        charLen = val;
                        p += 2;
                    }
                    list.add(new String(raw, p, Math.min(charLen * 2, Math.max(0, end - p)), StandardCharsets.UTF_16LE));
                }
            } catch (Throwable t) {
                list.add("");
            }
        }
        return new PoolData(list, isUtf8, styleCount);
    }

    private static byte[] buildStringPool(List<String> strings, boolean asUtf8) {
        ByteArrayOutputStream strData = new ByteArrayOutputStream();
        int[] offsets = new int[strings.size()];
        for (int i = 0; i < strings.size(); i++) {
            offsets[i] = strData.size();
            String s = strings.get(i) != null ? strings.get(i) : "";
            if (asUtf8) {
                byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
                writeUtf8Len(strData, s.length());
                writeUtf8Len(strData, utf8.length);
                strData.write(utf8, 0, utf8.length);
                strData.write(0);
            } else {
                byte[] utf16 = s.getBytes(StandardCharsets.UTF_16LE);
                int len = s.length();
                if (len < 0x8000) {
                    strData.write(len & 0xFF);
                    strData.write((len >>> 8) & 0xFF);
                } else {
                    int hi = ((len >>> 16) & 0x7FFF) | 0x8000;
                    strData.write(hi & 0xFF);
                    strData.write((hi >>> 8) & 0xFF);
                    strData.write(len & 0xFF);
                    strData.write((len >>> 8) & 0xFF);
                }
                strData.write(utf16, 0, utf16.length);
                strData.write(0);
                strData.write(0);
            }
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
        chunk.putInt(0);
        chunk.putInt(asUtf8 ? (1 << 8) : 0);
        chunk.putInt(stringsStart);
        chunk.putInt(0);
        for (int off : offsets) chunk.putInt(off);
        chunk.put(payload);
        return chunk.array();
    }

    private static void writeUtf8Len(ByteArrayOutputStream out, int len) {
        if (len < 128) {
            out.write(len);
        } else {
            out.write(((len >>> 8) & 0x7F) | 0x80);
            out.write(len & 0xFF);
        }
    }
}
