package com.example.core;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java binary resources.arsc table header and global string pool inspector.
 */
public final class ArscParser {

    private static final int RES_TABLE_TYPE = 0x0002;
    private static final int RES_STRING_POOL_TYPE = 0x0001;
    private static final int RES_TABLE_PACKAGE_TYPE = 0x0200;

    public static final class ArscInfo {
        public final boolean valid;
        public final String errorMessage;
        public final int fileSize;
        public final int packageCount;
        public final List<String> packageNames;
        public final int globalStringCount;
        public final List<String> sampleStrings;
        public final String formattedReport;

        public ArscInfo(
                boolean valid,
                String errorMessage,
                int fileSize,
                int packageCount,
                List<String> packageNames,
                int globalStringCount,
                List<String> sampleStrings,
                String formattedReport
        ) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.fileSize = fileSize;
            this.packageCount = packageCount;
            this.packageNames = packageNames;
            this.globalStringCount = globalStringCount;
            this.sampleStrings = sampleStrings;
            this.formattedReport = formattedReport;
        }
    }

    private ArscParser() {}

    public static ArscInfo parse(byte[] data, int maxSampleStrings) {
        if (data == null || data.length < 12) {
            return invalid("Truncated resources.arsc file");
        }
        try {
            ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            int type = buf.getShort() & 0xFFFF;
            int headerSize = buf.getShort() & 0xFFFF;
            int totalSize = buf.getInt();
            int packageCount = buf.getInt();

            if (type != RES_TABLE_TYPE) {
                return invalid(String.format(Locale.US, "Invalid ARSC chunk type: 0x%04X", type));
            }

            List<String> packageNames = new ArrayList<>();
            List<String> sampleStrings = new ArrayList<>();
            int globalStringCount = 0;

            buf.position(headerSize);
            while (buf.position() + 8 <= data.length) {
                int chunkStart = buf.position();
                int chunkType = buf.getShort() & 0xFFFF;
                int chunkHeaderSize = buf.getShort() & 0xFFFF;
                int chunkSize = buf.getInt();
                if (chunkSize < 8 || chunkStart + chunkSize > data.length) {
                    break;
                }

                if (chunkType == RES_STRING_POOL_TYPE && globalStringCount == 0) {
                    int strCount = buf.getInt();
                    int styleCount = buf.getInt();
                    int flags = buf.getInt();
                    int stringsStart = buf.getInt();
                    buf.getInt(); // stylesStart
                    globalStringCount = strCount;
                    boolean isUtf8 = (flags & (1 << 8)) != 0;

                    int readCount = Math.min(strCount, maxSampleStrings);
                    int[] offsets = new int[readCount];
                    for (int i = 0; i < readCount; i++) {
                        offsets[i] = buf.getInt();
                    }
                    int poolStart = chunkStart + stringsStart;
                    for (int off : offsets) {
                        int p = poolStart + off;
                        if (p >= 0 && p < data.length) {
                            sampleStrings.add(readPoolString(data, p, isUtf8));
                        }
                    }
                } else if (chunkType == RES_TABLE_PACKAGE_TYPE) {
                    buf.getInt(); // packageId
                    byte[] nameBytes = new byte[256];
                    buf.get(nameBytes);
                    String rawName = new String(nameBytes, StandardCharsets.UTF_16LE);
                    int zero = rawName.indexOf('\0');
                    String pkg = zero >= 0 ? rawName.substring(0, zero) : rawName.trim();
                    if (!pkg.isEmpty()) {
                        packageNames.add(pkg);
                    }
                }
                buf.position(chunkStart + chunkSize);
            }

            StringBuilder report = new StringBuilder();
            report.append("# resources.arsc Inspection\n");
            report.append("Declared Size: ").append(totalSize).append(" bytes\n");
            report.append("Packages: ").append(packageCount).append(" -> ").append(packageNames).append('\n');
            report.append("Global Strings: ").append(globalStringCount).append("\n\n");
            for (int i = 0; i < sampleStrings.size(); i++) {
                report.append(String.format(Locale.US, "[%04d] %s\n", i, sampleStrings.get(i)));
            }

            return new ArscInfo(true, "", totalSize, packageCount, packageNames, globalStringCount, sampleStrings, report.toString());
        } catch (Exception e) {
            return invalid("ARSC parse error: " + e.getMessage());
        }
    }

    private static String readPoolString(byte[] raw, int pos, boolean isUtf8) {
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
                int safe = Math.min(byteLen, Math.max(0, raw.length - pos));
                return new String(raw, pos, safe, StandardCharsets.UTF_8);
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
                int safe = Math.min(charLen * 2, Math.max(0, raw.length - pos));
                return new String(raw, pos, safe, StandardCharsets.UTF_16LE);
            }
        } catch (Exception e) {
            return "";
        }
    }

    private static ArscInfo invalid(String msg) {
        return new ArscInfo(false, msg, 0, 0, new ArrayList<>(), 0, new ArrayList<>(), "");
    }
}
