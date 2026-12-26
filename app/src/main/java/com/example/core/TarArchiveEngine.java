package com.example.core;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java USTAR/POSIX TAR reader and Zip-Slip-safe extractor supporting single .tar files
 * and multi-part TAR volumes (.tar.partaa/.partab/... and .tar.001/.002/...).
 * Also tracks bundled 7-Zip compatibility library status (updated to 26.06).
 */
public final class TarArchiveEngine {
    public static final String SEVEN_ZIP_VERSION = "26.06";
    private static final int BLOCK_SIZE = 512;
    private static final Pattern PART_ALPHA = Pattern.compile("^(.+\\.tar)\\.part([a-z]{2,4})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PART_NUM = Pattern.compile("^(.+\\.tar)\\.(\\d{3,4})$", Pattern.CASE_INSENSITIVE);

    public static final class TarEntryInfo {
        public final String name;
        public final long size;
        public final long modTimeMillis;
        public final boolean isDirectory;
        public final int mode;

        public TarEntryInfo(String name, long size, long modTimeMillis, boolean isDirectory, int mode) {
            this.name = name;
            this.size = size;
            this.modTimeMillis = modTimeMillis;
            this.isDirectory = isDirectory;
            this.mode = mode;
        }
    }

    public static final class ExtractResult {
        public final boolean success;
        public final int fileCount;
        public final int partCount;
        public final String message;

        public ExtractResult(boolean success, int fileCount, int partCount, String message) {
            this.success = success;
            this.fileCount = fileCount;
            this.partCount = partCount;
            this.message = message;
        }
    }

    private TarArchiveEngine() {}

    public static boolean isTarOrMultiPart(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase(Locale.US);
        return lower.endsWith(".tar")
                || PART_ALPHA.matcher(fileName).matches()
                || PART_NUM.matcher(fileName).matches();
    }

    public static List<File> resolveVolumeParts(File selectedFile) {
        List<File> parts = new ArrayList<>();
        if (selectedFile == null || !selectedFile.exists()) return parts;

        String name = selectedFile.getName();
        File parent = selectedFile.getParentFile();
        Matcher alpha = PART_ALPHA.matcher(name);
        Matcher num = PART_NUM.matcher(name);

        if (parent != null && (alpha.matches() || num.matches())) {
            String baseTar = alpha.matches() ? alpha.group(1) : num.group(1);
            boolean isAlpha = alpha.matches();
            File[] siblings = parent.listFiles();
            if (siblings != null) {
                for (File f : siblings) {
                    if (!f.isFile()) continue;
                    Matcher m = isAlpha ? PART_ALPHA.matcher(f.getName()) : PART_NUM.matcher(f.getName());
                    if (m.matches() && baseTar != null && baseTar.equalsIgnoreCase(m.group(1))) {
                        parts.add(f);
                    }
                }
            }
            Collections.sort(parts, Comparator.comparing(f -> f.getName().toLowerCase(Locale.US)));
        }
        if (parts.isEmpty()) {
            parts.add(selectedFile);
        }
        return parts;
    }

    public static InputStream openVolumeStream(List<File> parts) throws IOException {
        if (parts == null || parts.isEmpty()) {
            throw new IOException("No TAR parts found");
        }
        if (parts.size() == 1) {
            return new BufferedInputStream(new FileInputStream(parts.get(0)), 64 * 1024);
        }
        List<InputStream> streams = new ArrayList<>(parts.size());
        try {
            for (File part : parts) {
                streams.add(new BufferedInputStream(new FileInputStream(part), 32 * 1024));
            }
            return new SequenceInputStream(Collections.enumeration(streams));
        } catch (IOException e) {
            for (InputStream s : streams) {
                try {
                    s.close();
                } catch (IOException ignored) {}
            }
            throw e;
        }
    }

    public static List<TarEntryInfo> listEntries(File file) throws IOException {
        List<File> parts = resolveVolumeParts(file);
        List<TarEntryInfo> entries = new ArrayList<>();
        byte[] header = new byte[BLOCK_SIZE];
        String longName = null;

        try (InputStream in = openVolumeStream(parts)) {
            while (readFully(in, header, 0, BLOCK_SIZE) == BLOCK_SIZE) {
                if (isAllZero(header)) break;

                long size = parseOctal(header, 124, 12);
                int typeFlag = header[156] & 0xFF;
                int mode = (int) parseOctal(header, 100, 8);
                long mtimeSec = parseOctal(header, 136, 12);
                String name = parseName(header);
                if (longName != null) {
                    name = longName;
                    longName = null;
                }

                if (typeFlag == 'L') {
                    // GNU LongLink name block
                    byte[] nameBuf = new byte[(int) Math.min(size, 64 * 1024)];
                    readFully(in, nameBuf, 0, nameBuf.length);
                    skipRemaining(in, size - nameBuf.length);
                    skipPadding(in, size);
                    longName = trimNull(new String(nameBuf, StandardCharsets.UTF_8));
                    continue;
                }

                boolean isDir = typeFlag == '5' || name.endsWith("/");
                if (typeFlag != 'x' && typeFlag != 'g' && !name.isEmpty()) {
                    entries.add(new TarEntryInfo(name, size, mtimeSec * 1000L, isDir, mode));
                }

                skipFully(in, size);
                skipPadding(in, size);
            }
        }
        return entries;
    }

    public static ExtractResult extractTo(File file, File destinationDir) {
        List<File> parts = resolveVolumeParts(file);
        if (!destinationDir.exists() && !destinationDir.mkdirs()) {
            return new ExtractResult(false, 0, parts.size(), "Could not create output folder");
        }
        int extracted = 0;
        byte[] header = new byte[BLOCK_SIZE];
        byte[] copyBuf = new byte[32 * 1024];
        String longName = null;

        try {
            String destCanonical = destinationDir.getCanonicalPath();
            try (InputStream in = openVolumeStream(parts)) {
                while (readFully(in, header, 0, BLOCK_SIZE) == BLOCK_SIZE) {
                    if (isAllZero(header)) break;

                    long size = parseOctal(header, 124, 12);
                    int typeFlag = header[156] & 0xFF;
                    String name = parseName(header);
                    if (longName != null) {
                        name = longName;
                        longName = null;
                    }

                    if (typeFlag == 'L') {
                        byte[] nameBuf = new byte[(int) Math.min(size, 64 * 1024)];
                        readFully(in, nameBuf, 0, nameBuf.length);
                        skipRemaining(in, size - nameBuf.length);
                        skipPadding(in, size);
                        longName = trimNull(new String(nameBuf, StandardCharsets.UTF_8));
                        continue;
                    }

                    if (typeFlag == 'x' || typeFlag == 'g' || name.isEmpty()) {
                        skipFully(in, size);
                        skipPadding(in, size);
                        continue;
                    }

                    String normalized = name.replace('\\', '/');
                    while (normalized.startsWith("/")) normalized = normalized.substring(1);
                    File outFile = new File(destinationDir, normalized);
                    String outCanonical = outFile.getCanonicalPath();
                    if (!outCanonical.startsWith(destCanonical + File.separator) && !outCanonical.equals(destCanonical)) {
                        throw new SecurityException("Blocked unsafe TAR path: " + name);
                    }

                    if (typeFlag == '5' || name.endsWith("/")) {
                        //noinspection ResultOfMethodCallIgnored
                        outFile.mkdirs();
                        skipFully(in, size);
                        skipPadding(in, size);
                    } else {
                        File parent = outFile.getParentFile();
                        if (parent != null && !parent.exists()) {
                            //noinspection ResultOfMethodCallIgnored
                            parent.mkdirs();
                        }
                        try (FileOutputStream fos = new FileOutputStream(outFile)) {
                            long remaining = size;
                            while (remaining > 0) {
                                int toRead = (int) Math.min(copyBuf.length, remaining);
                                int n = in.read(copyBuf, 0, toRead);
                                if (n < 0) {
                                    throw new IOException("Unexpected end of multi-part TAR archive");
                                }
                                fos.write(copyBuf, 0, n);
                                remaining -= n;
                            }
                            fos.flush();
                        }
                        skipPadding(in, size);
                        extracted++;
                    }
                }
            }
            return new ExtractResult(
                    true,
                    extracted,
                    parts.size(),
                    "Extracted " + extracted + " file(s) from " + parts.size() + " part(s)"
            );
        } catch (Exception e) {
            return new ExtractResult(false, extracted, parts.size(), "TAR extract failed: " + e.getMessage());
        }
    }

    private static String parseName(byte[] header) {
        String name = trimNull(new String(header, 0, 100, StandardCharsets.UTF_8));
        String prefix = trimNull(new String(header, 345, 155, StandardCharsets.UTF_8));
        if (!prefix.isEmpty()) {
            return prefix + "/" + name;
        }
        return name;
    }

    private static String trimNull(String s) {
        int idx = s.indexOf('\0');
        return (idx >= 0 ? s.substring(0, idx) : s).trim();
    }

    private static long parseOctal(byte[] buf, int offset, int length) {
        long result = 0L;
        int end = offset + length;
        int i = offset;
        while (i < end && (buf[i] == 0 || buf[i] == ' ')) i++;
        for (; i < end; i++) {
            byte b = buf[i];
            if (b == 0 || b == ' ') break;
            if (b < '0' || b > '7') break;
            result = (result << 3) + (b - '0');
        }
        return result;
    }

    private static boolean isAllZero(byte[] buf) {
        for (byte b : buf) {
            if (b != 0) return false;
        }
        return true;
    }

    private static int readFully(InputStream in, byte[] buf, int off, int len) throws IOException {
        int total = 0;
        while (total < len) {
            int n = in.read(buf, off + total, len - total);
            if (n < 0) break;
            total += n;
        }
        return total;
    }

    private static void skipFully(InputStream in, long bytes) throws IOException {
        long remaining = bytes;
        while (remaining > 0) {
            long skipped = in.skip(remaining);
            if (skipped <= 0) {
                if (in.read() < 0) break;
                remaining--;
            } else {
                remaining -= skipped;
            }
        }
    }

    private static void skipRemaining(InputStream in, long remaining) throws IOException {
        if (remaining > 0) skipFully(in, remaining);
    }

    private static void skipPadding(InputStream in, long size) throws IOException {
        long rem = size % BLOCK_SIZE;
        if (rem != 0) {
            skipFully(in, BLOCK_SIZE - rem);
        }
    }
}
