package com.example.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Arrays;

/**
 * Dual-file binary hex comparator and synchronized editor.
 * Supports chunked paging, next/previous diff scanning, live byte edits, and atomic save with .bak backup.
 */
public final class HexCompareEngine {
    public static final int DEFAULT_WINDOW_BYTES = 16 * 1024; // 16 KB window per page
    public static final int BYTES_PER_ROW = 8;

    public static final class HexWindow {
        public final long offset;
        public final byte[] leftBytes;
        public final byte[] rightBytes;
        public final long leftTotalSize;
        public final long rightTotalSize;
        public final int diffCountInWindow;

        public HexWindow(
                long offset,
                byte[] leftBytes,
                byte[] rightBytes,
                long leftTotalSize,
                long rightTotalSize,
                int diffCountInWindow
        ) {
            this.offset = offset;
            this.leftBytes = leftBytes;
            this.rightBytes = rightBytes;
            this.leftTotalSize = leftTotalSize;
            this.rightTotalSize = rightTotalSize;
            this.diffCountInWindow = diffCountInWindow;
        }
    }

    public static final class SaveResult {
        public final boolean success;
        public final String message;
        public final String backupPath;

        public SaveResult(boolean success, String message, String backupPath) {
            this.success = success;
            this.message = message;
            this.backupPath = backupPath;
        }
    }

    private HexCompareEngine() {}

    public static HexWindow readWindow(File leftFile, File rightFile, long offset, int length) throws IOException {
        long safeOffset = Math.max(0L, offset);
        int safeLen = Math.max(BYTES_PER_ROW, Math.min(length, 256 * 1024));
        long leftSize = leftFile != null && leftFile.isFile() ? leftFile.length() : 0L;
        long rightSize = rightFile != null && rightFile.isFile() ? rightFile.length() : 0L;

        byte[] left = readSlice(leftFile, safeOffset, safeLen);
        byte[] right = readSlice(rightFile, safeOffset, safeLen);
        int maxLen = Math.max(left.length, right.length);
        int diffs = 0;
        for (int i = 0; i < maxLen; i++) {
            boolean hasL = i < left.length;
            boolean hasR = i < right.length;
            if (!hasL || !hasR || left[i] != right[i]) {
                diffs++;
            }
        }
        return new HexWindow(safeOffset, left, right, leftSize, rightSize, diffs);
    }

    private static byte[] readSlice(File file, long offset, int length) throws IOException {
        if (file == null || !file.isFile()) return new byte[0];
        long size = file.length();
        if (offset >= size) return new byte[0];
        int toRead = (int) Math.min(length, size - offset);
        byte[] out = new byte[toRead];
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            raf.seek(offset);
            int read = 0;
            while (read < toRead) {
                int n = raf.read(out, read, toRead - read);
                if (n < 0) break;
                read += n;
            }
            return read == toRead ? out : Arrays.copyOf(out, read);
        }
    }

    public static long findNextDiff(File leftFile, File rightFile, long fromOffset) throws IOException {
        long leftSize = leftFile.length();
        long rightSize = rightFile.length();
        long maxSize = Math.max(leftSize, rightSize);
        long pos = Math.max(0L, fromOffset);
        if (pos >= maxSize) return -1L;

        byte[] bufL = new byte[32 * 1024];
        byte[] bufR = new byte[32 * 1024];
        try (RandomAccessFile rafL = new RandomAccessFile(leftFile, "r");
             RandomAccessFile rafR = new RandomAccessFile(rightFile, "r")) {
            while (pos < maxSize) {
                int nL = 0;
                if (pos < leftSize) {
                    rafL.seek(pos);
                    nL = Math.max(0, rafL.read(bufL));
                }
                int nR = 0;
                if (pos < rightSize) {
                    rafR.seek(pos);
                    nR = Math.max(0, rafR.read(bufR));
                }
                int chunkMax = Math.max(nL, nR);
                if (chunkMax == 0) break;
                for (int i = 0; i < chunkMax; i++) {
                    if (i >= nL || i >= nR || bufL[i] != bufR[i]) {
                        return pos + i;
                    }
                }
                pos += chunkMax;
            }
        }
        return -1L;
    }

    public static long findPreviousDiff(File leftFile, File rightFile, long beforeOffset) throws IOException {
        long leftSize = leftFile.length();
        long rightSize = rightFile.length();
        long end = Math.min(Math.max(leftSize, rightSize), Math.max(0L, beforeOffset));
        if (end <= 0L) return -1L;

        final int chunkSize = 32 * 1024;
        byte[] bufL = new byte[chunkSize];
        byte[] bufR = new byte[chunkSize];
        try (RandomAccessFile rafL = new RandomAccessFile(leftFile, "r");
             RandomAccessFile rafR = new RandomAccessFile(rightFile, "r")) {
            while (end > 0L) {
                long start = Math.max(0L, end - chunkSize);
                int len = (int) (end - start);
                int nL = 0;
                if (start < leftSize) {
                    rafL.seek(start);
                    nL = Math.max(0, rafL.read(bufL, 0, (int) Math.min(len, leftSize - start)));
                }
                int nR = 0;
                if (start < rightSize) {
                    rafR.seek(start);
                    nR = Math.max(0, rafR.read(bufR, 0, (int) Math.min(len, rightSize - start)));
                }
                for (int i = len - 1; i >= 0; i--) {
                    if (i >= nL || i >= nR || bufL[i] != bufR[i]) {
                        return start + i;
                    }
                }
                end = start;
            }
        }
        return -1L;
    }

    public static int countTotalDiffsCapped(File leftFile, File rightFile, int cap) throws IOException {
        long leftSize = leftFile.length();
        long rightSize = rightFile.length();
        long maxSize = Math.max(leftSize, rightSize);
        int diffs = 0;
        byte[] bufL = new byte[32 * 1024];
        byte[] bufR = new byte[32 * 1024];
        long pos = 0L;
        try (RandomAccessFile rafL = new RandomAccessFile(leftFile, "r");
             RandomAccessFile rafR = new RandomAccessFile(rightFile, "r")) {
            while (pos < maxSize && diffs < cap) {
                int nL = pos < leftSize ? Math.max(0, rafL.read(bufL)) : 0;
                int nR = pos < rightSize ? Math.max(0, rafR.read(bufR)) : 0;
                int chunk = Math.max(nL, nR);
                if (chunk == 0) break;
                for (int i = 0; i < chunk; i++) {
                    if (i >= nL || i >= nR || bufL[i] != bufR[i]) {
                        diffs++;
                        if (diffs >= cap) return diffs;
                    }
                }
                pos += chunk;
            }
        }
        return diffs;
    }

    public static SaveResult applyByteEditsAtomic(File targetFile, java.util.Map<Long, Byte> edits, boolean createBackup) {
        if (targetFile == null || !targetFile.isFile()) {
            return new SaveResult(false, "Target file not found", null);
        }
        if (edits == null || edits.isEmpty()) {
            return new SaveResult(true, "No pending edits", null);
        }
        String backupPath = null;
        File tempFile = new File(targetFile.getParentFile(), targetFile.getName() + ".hextmp");
        try {
            if (createBackup) {
                File backupFile = new File(targetFile.getParentFile(), targetFile.getName() + ".bak");
                copyFile(targetFile, backupFile);
                backupPath = backupFile.getAbsolutePath();
            }
            copyFile(targetFile, tempFile);
            try (RandomAccessFile raf = new RandomAccessFile(tempFile, "rw")) {
                for (java.util.Map.Entry<Long, Byte> entry : edits.entrySet()) {
                    long pos = entry.getKey();
                    if (pos < 0L) continue;
                    raf.seek(pos);
                    raf.writeByte(entry.getValue() & 0xFF);
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                copyFile(tempFile, targetFile);
                //noinspection ResultOfMethodCallIgnored
                tempFile.delete();
            }
            return new SaveResult(true, "Saved " + edits.size() + " byte edit(s)", backupPath);
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tempFile.delete();
            return new SaveResult(false, "Save failed: " + e.getMessage(), backupPath);
        }
    }

    public static String toAsciiRow(byte[] bytes, int start, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            int idx = start + i;
            if (idx >= bytes.length) {
                sb.append(' ');
            } else {
                int v = bytes[idx] & 0xFF;
                sb.append(v >= 0x20 && v <= 0x7E ? (char) v : '.');
            }
        }
        return sb.toString();
    }

    public static String formatByteHex(int b) {
        return String.format(java.util.Locale.US, "%02X", b & 0xFF);
    }

    public static Byte parseHexByte(String input) {
        if (input == null) return null;
        String clean = input.trim().replace("0x", "").replace("0X", "");
        if (clean.isEmpty() || clean.length() > 2) return null;
        try {
            int v = Integer.parseInt(clean, 16);
            if (v < 0 || v > 255) return null;
            return (byte) v;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public enum AlignedDiffType { EQUAL, REPLACE, INSERT, DELETE }

    public static final class AlignedDiffRow {
        public final AlignedDiffType type;
        public final long leftOffset;   // -1 for INSERT
        public final long rightOffset;  // -1 for DELETE
        public final byte[] leftBytes;
        public final byte[] rightBytes;

        public AlignedDiffRow(AlignedDiffType type, long leftOffset, long rightOffset, byte[] leftBytes, byte[] rightBytes) {
            this.type = type;
            this.leftOffset = leftOffset;
            this.rightOffset = rightOffset;
            this.leftBytes = leftBytes;
            this.rightBytes = rightBytes;
        }
    }

    /**
     * Produces aligned diff rows that detect consecutive replacements, insertions, and deletions
     * by resynchronizing on matching 4-byte anchor sequences within a 48-byte lookahead window.
     */
    public static java.util.List<AlignedDiffRow> buildAlignedDiffRows(
            byte[] left, byte[] right, long baseOffset, int rowWidth
    ) {
        java.util.List<AlignedDiffRow> rows = new java.util.ArrayList<>();
        int w = Math.max(4, Math.min(16, rowWidth));
        int i = 0, j = 0;
        int nL = left == null ? 0 : left.length;
        int nR = right == null ? 0 : right.length;
        final int lookahead = 48;
        final int anchorLen = 4;

        while (i < nL || j < nR) {
            if (i < nL && j < nR && left[i] == right[j]) {
                int len = 0;
                while (len < w && i + len < nL && j + len < nR && left[i + len] == right[j + len]) {
                    len++;
                }
                rows.add(new AlignedDiffRow(
                        AlignedDiffType.EQUAL,
                        baseOffset + i,
                        baseOffset + j,
                        Arrays.copyOfRange(left, i, i + len),
                        Arrays.copyOfRange(right, j, j + len)
                ));
                i += len;
                j += len;
                continue;
            }

            // Look ahead for matching anchor indicating insertion or deletion
            int bestShiftL = -1;
            int bestShiftR = -1;
            outer:
            for (int d = 1; d <= lookahead; d++) {
                // Check insertion in right (right shifted forward by d)
                if (i + anchorLen <= nL && j + d + anchorLen <= nR && matchAnchor(left, i, right, j + d, anchorLen)) {
                    bestShiftL = 0;
                    bestShiftR = d;
                    break outer;
                }
                // Check deletion from left (left shifted forward by d)
                if (i + d + anchorLen <= nL && j + anchorLen <= nR && matchAnchor(left, i + d, right, j, anchorLen)) {
                    bestShiftL = d;
                    bestShiftR = 0;
                    break outer;
                }
            }

            if (bestShiftR > 0 && bestShiftL == 0) {
                int take = Math.min(bestShiftR, w);
                rows.add(new AlignedDiffRow(
                        AlignedDiffType.INSERT,
                        -1L,
                        baseOffset + j,
                        new byte[0],
                        Arrays.copyOfRange(right, j, j + take)
                ));
                j += take;
            } else if (bestShiftL > 0 && bestShiftR == 0) {
                int take = Math.min(bestShiftL, w);
                rows.add(new AlignedDiffRow(
                        AlignedDiffType.DELETE,
                        baseOffset + i,
                        -1L,
                        Arrays.copyOfRange(left, i, i + take),
                        new byte[0]
                ));
                i += take;
            } else {
                // Consecutive replacement chunk until next equal pair or row width
                int lenL = 0, lenR = 0;
                while (lenL < w && lenR < w && (i + lenL < nL || j + lenR < nR)) {
                    if (i + lenL < nL && j + lenR < nR && left[i + lenL] == right[j + lenR]) {
                        break;
                    }
                    if (i + lenL < nL) lenL++;
                    if (j + lenR < nR) lenR++;
                }
                AlignedDiffType t = (lenL == 0) ? AlignedDiffType.INSERT
                        : (lenR == 0) ? AlignedDiffType.DELETE : AlignedDiffType.REPLACE;
                rows.add(new AlignedDiffRow(
                        t,
                        lenL > 0 ? baseOffset + i : -1L,
                        lenR > 0 ? baseOffset + j : -1L,
                        lenL > 0 ? Arrays.copyOfRange(left, i, i + lenL) : new byte[0],
                        lenR > 0 ? Arrays.copyOfRange(right, j, j + lenR) : new byte[0]
                ));
                i += lenL;
                j += lenR;
            }
        }
        return rows;
    }

    private static boolean matchAnchor(byte[] a, int offA, byte[] b, int offB, int len) {
        for (int k = 0; k < len; k++) {
            if (a[offA + k] != b[offB + k]) return false;
        }
        return true;
    }

    private static void copyFile(File src, File dst) throws IOException {
        byte[] buf = new byte[16 * 1024];
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
    }
}
