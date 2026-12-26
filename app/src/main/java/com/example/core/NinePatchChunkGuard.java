package com.example.core;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Preserves and inspects Android 9-patch (.9.png) binary chunks including npTc (stretchable regions)
 * and npOl (optical bounds / rounded-corner outline radii) so repacked APKs never lose outline info.
 */
public final class NinePatchChunkGuard {
    private static final byte[] PNG_SIG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    public static final class NinePatchMetadata {
        public final boolean isPng;
        public final boolean hasNpTc;
        public final boolean hasNpOl;
        public final float outlineRadiusPx;
        public final float outlineAlpha;

        public NinePatchMetadata(boolean isPng, boolean hasNpTc, boolean hasNpOl, float outlineRadiusPx, float outlineAlpha) {
            this.isPng = isPng;
            this.hasNpTc = hasNpTc;
            this.hasNpOl = hasNpOl;
            this.outlineRadiusPx = outlineRadiusPx;
            this.outlineAlpha = outlineAlpha;
        }
    }

    private NinePatchChunkGuard() {}

    public static boolean isNinePatchEntry(String entryName) {
        return entryName != null && entryName.toLowerCase(java.util.Locale.US).endsWith(".9.png");
    }

    public static NinePatchMetadata inspect(byte[] bytes) {
        if (bytes == null || bytes.length < 16) {
            return new NinePatchMetadata(false, false, false, 0f, 0f);
        }
        for (int i = 0; i < PNG_SIG.length; i++) {
            if (bytes[i] != PNG_SIG[i]) {
                return new NinePatchMetadata(false, false, false, 0f, 0f);
            }
        }
        boolean hasNpTc = false;
        boolean hasNpOl = false;
        float radius = 0f;
        float alpha = 0f;

        int pos = 8;
        ByteBuffer bb = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
        while (pos + 12 <= bytes.length) {
            int len = bb.getInt(pos);
            if (len < 0 || pos + 12L + len > bytes.length) break;
            String type = new String(bytes, pos + 4, 4, StandardCharsets.US_ASCII);
            if ("npTc".equals(type)) {
                hasNpTc = true;
            } else if ("npOl".equals(type)) {
                hasNpOl = true;
                if (len >= 24) {
                    ByteBuffer ol = ByteBuffer.wrap(bytes, pos + 8, len).order(ByteOrder.LITTLE_ENDIAN);
                    // Res_png_9patch_outline: left, top, right, bottom (int32), radius (float), alpha (uint8)
                    radius = ol.getFloat(16);
                    alpha = (ol.get(20) & 0xFF) / 255f;
                }
            } else if ("IEND".equals(type)) {
                break;
            }
            pos += 12 + len;
        }
        return new NinePatchMetadata(true, hasNpTc, hasNpOl, radius, alpha);
    }

    /**
     * If re-encoded bytes accidentally stripped npTc or npOl chunks, splice the original chunks back
     * before IEND so rounded-corner outline metadata is preserved intact.
     */
    public static byte[] preserveMissingChunks(byte[] originalBytes, byte[] candidateBytes) {
        if (originalBytes == null || candidateBytes == null) return candidateBytes;
        NinePatchMetadata orig = inspect(originalBytes);
        NinePatchMetadata cand = inspect(candidateBytes);
        if (!orig.isPng || !cand.isPng) return candidateBytes;

        boolean needNpTc = orig.hasNpTc && !cand.hasNpTc;
        boolean needNpOl = orig.hasNpOl && !cand.hasNpOl;
        if (!needNpTc && !needNpOl) return candidateBytes;

        byte[] extraNpTc = needNpTc ? extractRawChunk(originalBytes, "npTc") : null;
        byte[] extraNpOl = needNpOl ? extractRawChunk(originalBytes, "npOl") : null;
        int iendPos = findChunkOffset(candidateBytes, "IEND");
        if (iendPos < 8) return candidateBytes;

        int extraLen = (extraNpTc != null ? extraNpTc.length : 0) + (extraNpOl != null ? extraNpOl.length : 0);
        byte[] merged = new byte[candidateBytes.length + extraLen];
        System.arraycopy(candidateBytes, 0, merged, 0, iendPos);
        int cursor = iendPos;
        if (extraNpTc != null) {
            System.arraycopy(extraNpTc, 0, merged, cursor, extraNpTc.length);
            cursor += extraNpTc.length;
        }
        if (extraNpOl != null) {
            System.arraycopy(extraNpOl, 0, merged, cursor, extraNpOl.length);
            cursor += extraNpOl.length;
        }
        System.arraycopy(candidateBytes, iendPos, merged, cursor, candidateBytes.length - iendPos);
        return merged;
    }

    private static int findChunkOffset(byte[] png, String targetType) {
        int pos = 8;
        ByteBuffer bb = ByteBuffer.wrap(png).order(ByteOrder.BIG_ENDIAN);
        while (pos + 12 <= png.length) {
            int len = bb.getInt(pos);
            if (len < 0 || pos + 12L + len > png.length) break;
            String type = new String(png, pos + 4, 4, StandardCharsets.US_ASCII);
            if (targetType.equals(type)) return pos;
            pos += 12 + len;
        }
        return -1;
    }

    private static byte[] extractRawChunk(byte[] png, String targetType) {
        int pos = findChunkOffset(png, targetType);
        if (pos < 0) return null;
        int len = ByteBuffer.wrap(png).order(ByteOrder.BIG_ENDIAN).getInt(pos);
        return Arrays.copyOfRange(png, pos, pos + 12 + len);
    }
}
