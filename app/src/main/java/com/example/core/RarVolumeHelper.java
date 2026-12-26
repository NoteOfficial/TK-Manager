package com.example.core;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recognizes single and multi-part (split) RAR archives including:
 *   - modern split format:  archive.part1.rar, archive.part01.rar, archive.part001.rar
 *   - legacy split format:  archive.rar + archive.r00, archive.r01 ... archive.r99, archive.s00 ...
 *   - numbered RAR splits:  archive.rar.001, archive.rar.002
 */
public final class RarVolumeHelper {

    private static final Pattern MODERN_RAR_PART = Pattern.compile("^(.+)\\.part(\\d+)\\.rar$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEGACY_RAR_VOL = Pattern.compile("^(.+)\\.([rs]\\d{2,3})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NUM_RAR_VOL = Pattern.compile("^(.+\\.rar)\\.(\\d{3,4})$", Pattern.CASE_INSENSITIVE);

    private RarVolumeHelper() {}

    public static boolean isRarOrMultiPart(String fileName) {
        if (fileName == null || fileName.isEmpty()) return false;
        String lower = fileName.toLowerCase(Locale.US);
        if (lower.endsWith(".rar")) return true;
        return MODERN_RAR_PART.matcher(fileName).matches()
                || LEGACY_RAR_VOL.matcher(fileName).matches()
                || NUM_RAR_VOL.matcher(fileName).matches();
    }

    public static List<File> resolveVolumeParts(File selected) {
        List<File> out = new ArrayList<>();
        if (selected == null || !selected.exists()) return out;
        File parent = selected.getParentFile();
        String name = selected.getName();
        if (parent == null) {
            out.add(selected);
            return out;
        }
        File[] siblings = parent.listFiles();
        if (siblings == null) {
            out.add(selected);
            return out;
        }

        Matcher modern = MODERN_RAR_PART.matcher(name);
        Matcher legacy = LEGACY_RAR_VOL.matcher(name);
        Matcher num = NUM_RAR_VOL.matcher(name);
        if (modern.matches()) {
            String base = modern.group(1);
            for (File f : siblings) {
                if (!f.isFile()) continue;
                Matcher m = MODERN_RAR_PART.matcher(f.getName());
                if (m.matches() && base != null && base.equalsIgnoreCase(m.group(1))) {
                    out.add(f);
                }
            }
            out.sort(Comparator.comparingInt(f -> parsePartNum(MODERN_RAR_PART, f.getName())));
        } else if (legacy.matches() || name.toLowerCase(Locale.US).endsWith(".rar")) {
            String base = legacy.matches() ? legacy.group(1) : name.substring(0, name.length() - 4);
            for (File f : siblings) {
                if (!f.isFile()) continue;
                String fn = f.getName();
                if (base != null && fn.equalsIgnoreCase(base + ".rar")) {
                    out.add(f);
                } else {
                    Matcher m = LEGACY_RAR_VOL.matcher(fn);
                    if (m.matches() && base != null && base.equalsIgnoreCase(m.group(1))) {
                        out.add(f);
                    }
                }
            }
            Collections.sort(out, (a, b) -> {
                boolean aMain = a.getName().toLowerCase(Locale.US).endsWith(".rar");
                boolean bMain = b.getName().toLowerCase(Locale.US).endsWith(".rar");
                if (aMain != bMain) return aMain ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            });
        } else if (num.matches()) {
            String base = num.group(1);
            for (File f : siblings) {
                if (!f.isFile()) continue;
                Matcher m = NUM_RAR_VOL.matcher(f.getName());
                if (m.matches() && base != null && base.equalsIgnoreCase(m.group(1))) {
                    out.add(f);
                }
            }
            out.sort(Comparator.comparingInt(f -> parsePartNum(NUM_RAR_VOL, f.getName())));
        }
        if (out.isEmpty()) out.add(selected);
        return out;
    }

    private static int parsePartNum(Pattern p, String name) {
        Matcher m = p.matcher(name);
        if (m.matches()) {
            try {
                return Integer.parseInt(m.group(2));
            } catch (NumberFormatException ignored) {}
        }
        return 0;
    }
}
