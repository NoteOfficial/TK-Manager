package com.example.core;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure Java chunk-level binary AndroidManifest.xml (AXML) sanitizer for AntiSplit merging.
 * Preserves 100% of original string pool, resource IDs, namespaces, line numbers, styles,
 * and typed attribute values byte-for-byte while stripping split/Play Store metadata.
 */
public final class BinaryAxmlSanitizer {

    private static final int CHUNK_AXML_FILE = 0x00080003;
    private static final int CHUNK_STRING_POOL = 0x001C0001;
    private static final int CHUNK_RESOURCE_IDS = 0x00080180;
    private static final int CHUNK_START_TAG = 0x00100102;
    private static final int CHUNK_END_TAG = 0x00100103;

    private static final int TYPE_REFERENCE = 0x01;
    private static final int TYPE_STRING = 0x03;

    // Official Android framework attribute resource IDs stripped by AntiSplit engines
    private static final int ATTR_EXTRACT_NATIVE_LIBS = 0x010104EA;
    private static final int ATTR_IS_SPLIT_REQUIRED = 0x01010591;
    private static final int ATTR_REQUIRED_SPLIT_TYPES = 0x0101064E;
    private static final int ATTR_SPLIT_TYPES = 0x0101064F;

    private static final Set<String> SPLIT_META_NAMES = new HashSet<>(Arrays.asList(
            "com.android.vending.splits.required",
            "com.android.vending.splits",
            "com.android.vending.derived.apk.id",
            "com.android.stamp.source",
            "com.android.stamp.type",
            "com.android.dynamic.apk.fused.modules"
    ));

    private static final Set<String> SPLIT_ATTR_NAMES = new HashSet<>(Arrays.asList(
            "isSplitRequired",
            "requiredSplitTypes",
            "splitTypes",
            "split",
            "configForSplit",
            "isFeatureSplit"
    ));

    public static final class SanitizeResult {
        public final boolean modified;
        public final byte[] axmlBytes;
        public final int removedCount;
        public final List<String> logs;
        public final List<Integer> splitXmlResourceIds;
        public final boolean removedExtractNativeLibs;

        public SanitizeResult(
                boolean modified,
                byte[] axmlBytes,
                int removedCount,
                List<String> logs,
                List<Integer> splitXmlResourceIds,
                boolean removedExtractNativeLibs
        ) {
            this.modified = modified;
            this.axmlBytes = axmlBytes;
            this.removedCount = removedCount;
            this.logs = logs;
            this.splitXmlResourceIds = splitXmlResourceIds;
            this.removedExtractNativeLibs = removedExtractNativeLibs;
        }
    }

    private BinaryAxmlSanitizer() {}

    public static SanitizeResult sanitize(byte[] data, boolean stripExtractNativeLibs) {
        List<String> logs = new ArrayList<>();
        List<Integer> splitXmlResIds = new ArrayList<>();
        if (data == null || data.length < 16) {
            return new SanitizeResult(false, data, 0, logs, splitXmlResIds, false);
        }

        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int fileType = buf.getInt(0);
        int declaredSize = buf.getInt(4);
        if (fileType != CHUNK_AXML_FILE) {
            return new SanitizeResult(false, data, 0, logs, splitXmlResIds, false);
        }
        int limit = Math.min(data.length, declaredSize > 8 ? declaredSize : data.length);

        // Pass 1: locate string pool & resource ID table
        List<String> strings = new ArrayList<>();
        int[] resIds = new int[0];
        int pos = 8;
        while (pos + 8 <= limit) {
            int cType = buf.getInt(pos);
            int cSize = buf.getInt(pos + 4);
            if (cSize < 8 || pos + cSize > limit) break;
            if (cType == CHUNK_STRING_POOL && strings.isEmpty()) {
                strings = parseStringPool(data, pos, cSize);
            } else if (cType == CHUNK_RESOURCE_IDS) {
                int count = (cSize - 8) / 4;
                resIds = new int[Math.max(0, count)];
                for (int i = 0; i < resIds.length; i++) {
                    resIds[i] = buf.getInt(pos + 8 + i * 4);
                }
            }
            pos += cSize;
        }

        // Pass 2: stream chunks byte-for-byte, stripping split attributes & metadata tags
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 8); // placeholder header

        int removedCount = 0;
        boolean removedExtractNativeLibs = false;
        int skipDepth = 0;
        boolean inApplication = false;
        int appDepth = -1;
        int currentDepth = 0;

        pos = 8;
        while (pos + 8 <= limit) {
            int cType = buf.getInt(pos);
            int cSize = buf.getInt(pos + 4);
            if (cSize < 8 || pos + cSize > limit) {
                // Copy remaining bytes safely
                out.write(data, pos, limit - pos);
                break;
            }

            if (cType == CHUNK_START_TAG && cSize >= 36) {
                currentDepth++;
                if (skipDepth > 0) {
                    skipDepth++;
                    pos += cSize;
                    continue;
                }

                int nameIdx = buf.getInt(pos + 20);
                int attrStart = buf.getShort(pos + 24) & 0xFFFF;
                int attrSize = buf.getShort(pos + 26) & 0xFFFF;
                int attrCount = buf.getShort(pos + 28) & 0xFFFF;
                String tagName = getString(strings, nameIdx);

                int attrsOffset = pos + 16 + attrStart;
                if (attrSize < 20) attrSize = 20;
                boolean attrsValid = attrsOffset >= pos + 36 && attrsOffset + attrCount * attrSize <= pos + cSize;

                if (!attrsValid) {
                    out.write(data, pos, cSize);
                    pos += cSize;
                    continue;
                }

                if ("application".equals(tagName) && !inApplication) {
                    inApplication = true;
                    appDepth = currentDepth;
                }

                // Check if this is a split/stamp <meta-data> element to drop completely
                if (inApplication && "meta-data".equals(tagName)) {
                    String metaName = null;
                    int metaResRef = 0;
                    for (int i = 0; i < attrCount; i++) {
                        int aOff = attrsOffset + i * attrSize;
                        int aNameIdx = buf.getInt(aOff + 4);
                        int aRawIdx = buf.getInt(aOff + 8);
                        int aSizeType = buf.getInt(aOff + 12);
                        int aData = buf.getInt(aOff + 16);
                        int aType = (aSizeType >>> 24) & 0xFF;
                        String aName = getString(strings, aNameIdx);
                        int aResId = getResId(resIds, aNameIdx);

                        if ("name".equals(aName) || aResId == 0x01010003) {
                            if (aType == TYPE_STRING) {
                                metaName = aRawIdx >= 0 ? getString(strings, aRawIdx) : getString(strings, aData);
                            }
                        } else if (("resource".equals(aName) || aResId == 0x01010025) && aType == TYPE_REFERENCE && aData != 0) {
                            metaResRef = aData;
                        }
                    }

                    if (metaName != null && SPLIT_META_NAMES.contains(metaName)) {
                        if (metaResRef != 0 && "com.android.vending.splits".equals(metaName)) {
                            splitXmlResIds.add(metaResRef);
                        }
                        logs.add("Removed-element : <meta-data> name=\"" + metaName + "\"");
                        removedCount++;
                        skipDepth = 1;
                        pos += cSize;
                        continue;
                    }
                }

                // Check individual attributes on <manifest> and <application>
                boolean isManifestTag = "manifest".equals(tagName);
                boolean isAppTag = "application".equals(tagName);
                if (isManifestTag || isAppTag) {
                    List<Integer> keptAttrOffsets = new ArrayList<>(attrCount);
                    List<String> tagRemovalLogs = new ArrayList<>();
                    int idIndex = buf.getShort(pos + 30) & 0xFFFF;
                    int classIndex = buf.getShort(pos + 32) & 0xFFFF;
                    int styleIndex = buf.getShort(pos + 34) & 0xFFFF;
                    int newIdIndex = 0;
                    int newClassIndex = 0;
                    int newStyleIndex = 0;

                    for (int i = 0; i < attrCount; i++) {
                        int aOff = attrsOffset + i * attrSize;
                        int aNameIdx = buf.getInt(aOff + 4);
                        String aName = getString(strings, aNameIdx);
                        int aResId = getResId(resIds, aNameIdx);

                        boolean drop = false;
                        if (isManifestTag) {
                            if (aResId == ATTR_REQUIRED_SPLIT_TYPES || aResId == ATTR_SPLIT_TYPES || aResId == ATTR_IS_SPLIT_REQUIRED) {
                                drop = true;
                                tagRemovalLogs.add(String.format(Locale.US, "Removed-attribute : @0x%08x", aResId));
                            } else if (SPLIT_ATTR_NAMES.contains(aName)) {
                                drop = true;
                                if (aResId != 0) {
                                    tagRemovalLogs.add(String.format(Locale.US, "Removed-attribute : @0x%08x", aResId));
                                } else {
                                    tagRemovalLogs.add("Removed-attribute : " + aName);
                                }
                            }
                        } else {
                            if (stripExtractNativeLibs && (aResId == ATTR_EXTRACT_NATIVE_LIBS || "extractNativeLibs".equals(aName))) {
                                drop = true;
                                removedExtractNativeLibs = true;
                                tagRemovalLogs.add("Attributes on <application> removed: 0x010104ea (extractNativeLibs)");
                            } else if (aResId == ATTR_IS_SPLIT_REQUIRED || "isSplitRequired".equals(aName)) {
                                drop = true;
                                tagRemovalLogs.add(String.format(Locale.US, "Removed-attribute : @0x%08x", aResId != 0 ? aResId : ATTR_IS_SPLIT_REQUIRED));
                            } else if (aResId == ATTR_REQUIRED_SPLIT_TYPES || aResId == ATTR_SPLIT_TYPES) {
                                drop = true;
                                tagRemovalLogs.add(String.format(Locale.US, "Removed-attribute : @0x%08x", aResId));
                            }
                        }

                        if (!drop) {
                            int newPos1Based = keptAttrOffsets.size() + 1;
                            if (idIndex == i + 1) newIdIndex = newPos1Based;
                            if (classIndex == i + 1) newClassIndex = newPos1Based;
                            if (styleIndex == i + 1) newStyleIndex = newPos1Based;
                            keptAttrOffsets.add(aOff);
                        }
                    }

                    if (keptAttrOffsets.size() != attrCount) {
                        int dropped = attrCount - keptAttrOffsets.size();
                        removedCount += dropped;
                        logs.addAll(tagRemovalLogs);

                        int trailingStart = attrsOffset + attrCount * attrSize;
                        int trailingLen = Math.max(0, (pos + cSize) - trailingStart);
                        int headerLen = attrsOffset - pos;
                        int newChunkSize = headerLen + keptAttrOffsets.size() * attrSize + trailingLen;

                        byte[] chunkBytes = new byte[newChunkSize];
                        System.arraycopy(data, pos, chunkBytes, 0, headerLen);
                        ByteBuffer cb = ByteBuffer.wrap(chunkBytes).order(ByteOrder.LITTLE_ENDIAN);
                        cb.putInt(4, newChunkSize);
                        cb.putShort(28, (short) keptAttrOffsets.size());
                        cb.putShort(30, (short) newIdIndex);
                        cb.putShort(32, (short) newClassIndex);
                        cb.putShort(34, (short) newStyleIndex);

                        int dst = headerLen;
                        for (int srcOff : keptAttrOffsets) {
                            System.arraycopy(data, srcOff, chunkBytes, dst, attrSize);
                            dst += attrSize;
                        }
                        if (trailingLen > 0) {
                            System.arraycopy(data, trailingStart, chunkBytes, dst, trailingLen);
                        }
                        out.write(chunkBytes, 0, chunkBytes.length);
                        pos += cSize;
                        continue;
                    }
                }

                out.write(data, pos, cSize);
            } else if (cType == CHUNK_END_TAG && cSize >= 24) {
                if (skipDepth > 0) {
                    skipDepth--;
                    currentDepth = Math.max(0, currentDepth - 1);
                    pos += cSize;
                    continue;
                }
                if (inApplication && currentDepth == appDepth) {
                    inApplication = false;
                    appDepth = -1;
                }
                currentDepth = Math.max(0, currentDepth - 1);
                out.write(data, pos, cSize);
            } else {
                if (skipDepth == 0) {
                    out.write(data, pos, cSize);
                }
            }

            pos += cSize;
        }

        if (removedCount == 0) {
            return new SanitizeResult(false, data, 0, logs, splitXmlResIds, false);
        }

        byte[] resultBytes = out.toByteArray();
        ByteBuffer.wrap(resultBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(4, resultBytes.length);

        // Round-trip safety check before returning patched binary AXML
        AxmlParser.ParsedManifest check = AxmlParser.parse(resultBytes);
        if (!check.valid) {
            logs.add("WARN: Binary AXML validation failed (" + check.errorMessage + "); kept original manifest.");
            return new SanitizeResult(false, data, 0, logs, new ArrayList<>(), false);
        }
        return new SanitizeResult(true, resultBytes, removedCount, logs, splitXmlResIds, removedExtractNativeLibs);
    }

    private static List<String> parseStringPool(byte[] raw, int chunkStart, int chunkSize) {
        List<String> list = new ArrayList<>();
        if (chunkSize < 28) return list;
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        int stringCount = buf.getInt(chunkStart + 8);
        int flags = buf.getInt(chunkStart + 16);
        int stringsOffset = buf.getInt(chunkStart + 20);
        boolean isUtf8 = (flags & (1 << 8)) != 0;

        int maxSafe = Math.min(Math.max(0, stringCount), 100000);
        int offsetsBase = chunkStart + 28;
        int dataBase = chunkStart + stringsOffset;
        int chunkEnd = chunkStart + chunkSize;

        for (int i = 0; i < maxSafe; i++) {
            int offPos = offsetsBase + i * 4;
            if (offPos + 4 > chunkEnd) break;
            int off = buf.getInt(offPos);
            int p = dataBase + off;
            if (p < 0 || p >= chunkEnd) {
                list.add("");
                continue;
            }
            try {
                if (isUtf8) {
                    p += ((raw[p] & 0x80) != 0) ? 2 : 1;
                    if (p >= chunkEnd) { list.add(""); continue; }
                    int byteLen;
                    if ((raw[p] & 0x80) != 0) {
                        if (p + 1 >= chunkEnd) { list.add(""); continue; }
                        byteLen = ((raw[p] & 0x7F) << 8) | (raw[p + 1] & 0xFF);
                        p += 2;
                    } else {
                        byteLen = raw[p] & 0xFF;
                        p += 1;
                    }
                    list.add(new String(raw, p, Math.min(byteLen, Math.max(0, chunkEnd - p)), StandardCharsets.UTF_8));
                } else {
                    if (p + 1 >= chunkEnd) { list.add(""); continue; }
                    int lo = raw[p] & 0xFF;
                    int hi = raw[p + 1] & 0xFF;
                    int val = (hi << 8) | lo;
                    int charLen;
                    if ((val & 0x8000) != 0) {
                        if (p + 3 >= chunkEnd) { list.add(""); continue; }
                        int lo2 = raw[p + 2] & 0xFF;
                        int hi2 = raw[p + 3] & 0xFF;
                        charLen = ((val & 0x7FFF) << 16) | ((hi2 << 8) | lo2);
                        p += 4;
                    } else {
                        charLen = val;
                        p += 2;
                    }
                    list.add(new String(raw, p, Math.min(charLen * 2, Math.max(0, chunkEnd - p)), StandardCharsets.UTF_16LE));
                }
            } catch (Throwable t) {
                list.add("");
            }
        }
        return list;
    }

    private static String getString(List<String> list, int idx) {
        if (idx < 0 || idx >= list.size()) return "";
        String s = list.get(idx);
        return s != null ? s : "";
    }

    private static int getResId(int[] resIds, int idx) {
        if (idx < 0 || idx >= resIds.length) return 0;
        return resIds[idx];
    }
}
