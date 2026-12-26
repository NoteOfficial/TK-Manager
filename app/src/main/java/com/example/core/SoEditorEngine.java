package com.example.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java ELF32/ELF64 Shared Object (.so) Inspector, Disassembler, Control-Flow Analyzer,
 * Pseudo-C Decompiler, and Flutter/Dart Snapshot String Editor.
 */
public final class SoEditorEngine {

    private static final int MAX_PARSE_BYTES = 48 * 1024 * 1024;
    private static final int MAX_DISASM_INSNS = 600;
    private static final int MAX_STRINGS = 1200;

    public static final class SectionInfo {
        public final String name;
        public final long type;
        public final long flags;
        public final long vaddr;
        public final long offset;
        public final long size;

        public SectionInfo(String name, long type, long flags, long vaddr, long offset, long size) {
            this.name = name;
            this.type = type;
            this.flags = flags;
            this.vaddr = vaddr;
            this.offset = offset;
            this.size = size;
        }

        public boolean isExecutable() {
            return (flags & 0x4L) != 0L;
        }
    }

    public static final class SymbolInfo {
        public final String name;
        public final long value;
        public final long size;
        public final int bind;
        public final int type;
        public final boolean isExport;

        public SymbolInfo(String name, long value, long size, int bind, int type, boolean isExport) {
            this.name = name;
            this.value = value;
            this.size = size;
            this.bind = bind;
            this.type = type;
            this.isExport = isExport;
        }
    }

    public static final class DisasmLine {
        public final long address;
        public final String hexBytes;
        public final String mnemonic;
        public final String operands;
        public final boolean isBranch;
        public final boolean isCall;
        public final boolean isReturn;
        public final long branchTarget;

        public DisasmLine(
                long address, String hexBytes, String mnemonic, String operands,
                boolean isBranch, boolean isCall, boolean isReturn, long branchTarget
        ) {
            this.address = address;
            this.hexBytes = hexBytes;
            this.mnemonic = mnemonic;
            this.operands = operands;
            this.isBranch = isBranch;
            this.isCall = isCall;
            this.isReturn = isReturn;
            this.branchTarget = branchTarget;
        }
    }

    public static final class BasicBlock {
        public final int id;
        public final long startAddr;
        public final long endAddr;
        public final int insnCount;
        public final List<Long> successors;
        public final String summary;

        public BasicBlock(int id, long startAddr, long endAddr, int insnCount, List<Long> successors, String summary) {
            this.id = id;
            this.startAddr = startAddr;
            this.endAddr = endAddr;
            this.insnCount = insnCount;
            this.successors = successors;
            this.summary = summary;
        }
    }

    public static final class StringItem {
        public final long fileOffset;
        public final String value;
        public final boolean isDartHint;

        public StringItem(long fileOffset, String value, boolean isDartHint) {
            this.fileOffset = fileOffset;
            this.value = value;
            this.isDartHint = isDartHint;
        }
    }

    public static final class ElfSummary {
        public final boolean valid;
        public final String error;
        public final String arch;
        public final boolean is64Bit;
        public final boolean littleEndian;
        public final long entryPoint;
        public final long fileSize;
        public final boolean isFlutterDart;
        public final List<String> flutterSymbols;
        public final List<SectionInfo> sections;
        public final List<SymbolInfo> symbols;
        public final List<String> neededLibs;
        public final List<DisasmLine> disassembly;
        public final List<BasicBlock> cfgBlocks;
        public final String pseudocode;
        public final List<StringItem> strings;

        public ElfSummary(
                boolean valid, String error, String arch, boolean is64Bit, boolean littleEndian,
                long entryPoint, long fileSize, boolean isFlutterDart, List<String> flutterSymbols,
                List<SectionInfo> sections, List<SymbolInfo> symbols, List<String> neededLibs,
                List<DisasmLine> disassembly, List<BasicBlock> cfgBlocks, String pseudocode,
                List<StringItem> strings
        ) {
            this.valid = valid;
            this.error = error;
            this.arch = arch;
            this.is64Bit = is64Bit;
            this.littleEndian = littleEndian;
            this.entryPoint = entryPoint;
            this.fileSize = fileSize;
            this.isFlutterDart = isFlutterDart;
            this.flutterSymbols = flutterSymbols;
            this.sections = sections;
            this.symbols = symbols;
            this.neededLibs = neededLibs;
            this.disassembly = disassembly;
            this.cfgBlocks = cfgBlocks;
            this.pseudocode = pseudocode;
            this.strings = strings;
        }
    }

    private SoEditorEngine() {}

    public static ElfSummary analyze(File soFile) {
        if (soFile == null || !soFile.isFile()) {
            return invalid("File not found");
        }
        long fSize = soFile.length();
        if (fSize < 52) {
            return invalid("File too small to be a valid ELF binary");
        }
        try {
            int readLen = (int) Math.min(fSize, MAX_PARSE_BYTES);
            byte[] data = readUpTo(soFile, readLen);
            if (data.length < 52 || data[0] != 0x7F || data[1] != 'E' || data[2] != 'L' || data[3] != 'F') {
                return invalid("Invalid ELF magic header");
            }
            boolean is64 = data[4] == 2;
            boolean little = data[5] == 1;
            ByteBuffer bb = ByteBuffer.wrap(data).order(little ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);

            int eMachine = bb.getShort(18) & 0xFFFF;
            String arch = mapMachine(eMachine);
            long eEntry = is64 ? bb.getLong(24) : (bb.getInt(24) & 0xFFFFFFFFL);
            long eShoff = is64 ? bb.getLong(40) : (bb.getInt(32) & 0xFFFFFFFFL);
            int eShentsize = bb.getShort(is64 ? 58 : 46) & 0xFFFF;
            int eShnum = bb.getShort(is64 ? 60 : 48) & 0xFFFF;
            int eShstrndx = bb.getShort(is64 ? 62 : 50) & 0xFFFF;

            List<SectionInfo> sections = new ArrayList<>();
            long shstrOff = 0;
            long shstrSize = 0;
            if (eShoff > 0 && eShentsize >= (is64 ? 64 : 40) && eShstrndx < eShnum) {
                long strHdrOff = eShoff + (long) eShstrndx * eShentsize;
                if (strHdrOff + eShentsize <= data.length) {
                    shstrOff = is64 ? bb.getLong((int) (strHdrOff + 24)) : (bb.getInt((int) (strHdrOff + 16)) & 0xFFFFFFFFL);
                    shstrSize = is64 ? bb.getLong((int) (strHdrOff + 32)) : (bb.getInt((int) (strHdrOff + 20)) & 0xFFFFFFFFL);
                }
            }

            SectionInfo textSection = null;
            SectionInfo dynsym = null;
            SectionInfo dynstr = null;
            SectionInfo symtab = null;
            SectionInfo strtab = null;
            SectionInfo rodata = null;

            for (int i = 0; i < eShnum && i < 256; i++) {
                long off = eShoff + (long) i * eShentsize;
                if (off < 0 || off + eShentsize > data.length) break;
                int pos = (int) off;
                int nameOff = bb.getInt(pos);
                long shType = bb.getInt(pos + 4) & 0xFFFFFFFFL;
                long shFlags = is64 ? bb.getLong(pos + 8) : (bb.getInt(pos + 8) & 0xFFFFFFFFL);
                long shAddr = is64 ? bb.getLong(pos + 16) : (bb.getInt(pos + 12) & 0xFFFFFFFFL);
                long shOffset = is64 ? bb.getLong(pos + 24) : (bb.getInt(pos + 16) & 0xFFFFFFFFL);
                long shSize = is64 ? bb.getLong(pos + 32) : (bb.getInt(pos + 20) & 0xFFFFFFFFL);
                String name = readCString(data, shstrOff + nameOff, shstrOff + shstrSize);
                SectionInfo s = new SectionInfo(name, shType, shFlags, shAddr, shOffset, shSize);
                sections.add(s);
                if (".text".equals(name) || (textSection == null && s.isExecutable() && shSize > 0)) {
                    textSection = s;
                }
                if (".dynsym".equals(name)) dynsym = s;
                if (".dynstr".equals(name)) dynstr = s;
                if (".symtab".equals(name)) symtab = s;
                if (".strtab".equals(name)) strtab = s;
                if (".rodata".equals(name)) rodata = s;
            }

            List<SymbolInfo> symbols = new ArrayList<>();
            if (symtab != null && strtab != null) {
                parseSymbols(data, bb, is64, symtab, strtab, symbols, 500);
            }
            if (dynsym != null && dynstr != null) {
                parseSymbols(data, bb, is64, dynsym, dynstr, symbols, 500);
            }

            List<String> flutterSymbols = new ArrayList<>();
            Set<String> needed = new LinkedHashSet<>();
            boolean isFlutter = soFile.getName().equalsIgnoreCase("libapp.so")
                    || soFile.getName().equalsIgnoreCase("libflutter.so");

            for (SymbolInfo sym : symbols) {
                if (sym.name.contains("Dart") || sym.name.contains("flutter") || sym.name.contains("Flutter")) {
                    isFlutter = true;
                    if (flutterSymbols.size() < 40) flutterSymbols.add(sym.name);
                }
            }
            if (dynstr != null && dynstr.offset >= 0 && dynstr.offset < data.length) {
                List<String> dstrs = scanStrings(data, (int) dynstr.offset,
                        (int) Math.min(data.length, dynstr.offset + dynstr.size), 4, 250, false);
                for (String s : dstrs) {
                    if (s.endsWith(".so") && s.length() < 64) needed.add(s);
                    if (s.contains("DartVmSnapshot") || s.contains("DartIsolateSnapshot")) {
                        isFlutter = true;
                    }
                }
            }

            long codeOffset = textSection != null ? textSection.offset : 0;
            long codeVaddr = textSection != null ? textSection.vaddr : 0;
            long codeSize = textSection != null ? textSection.size : 0;
            List<DisasmLine> disasm = disassemble(data, bb, eMachine, codeOffset, codeVaddr, codeSize, MAX_DISASM_INSNS);
            List<BasicBlock> blocks = buildCfg(disasm);
            String pseudo = buildPseudocode(soFile.getName(), arch, isFlutter, symbols, disasm, blocks);

            List<StringItem> strings = new ArrayList<>();
            if (rodata != null && rodata.offset >= 0 && rodata.offset < data.length) {
                extractStringItems(data, (int) rodata.offset,
                        (int) Math.min(data.length, rodata.offset + Math.min(rodata.size, 2 * 1024 * 1024)),
                        strings, MAX_STRINGS);
            }
            if (strings.size() < 120) {
                extractStringItems(data, 0, Math.min(data.length, 4 * 1024 * 1024), strings, MAX_STRINGS);
            }

            return new ElfSummary(
                    true, "", arch, is64, little, eEntry, fSize, isFlutter, flutterSymbols,
                    sections, symbols, new ArrayList<>(needed), disasm, blocks, pseudo, strings
            );
        } catch (Throwable t) {
            return invalid("SO analysis error: " + t.getMessage());
        }
    }

    /**
     * Generates a compact pseudo-C summary for a specific symbol/address (used by MCP so_pseudocode).
     */
    public static String decompileForMcp(File soFile, String symbolFilter, int maxLines) {
        ElfSummary sum = analyze(soFile);
        if (!sum.valid) return "ERROR: " + sum.error;
        StringBuilder sb = new StringBuilder();
        sb.append("// File: ").append(soFile.getName())
                .append(" | Arch: ").append(sum.arch)
                .append(" | ").append(sum.is64Bit ? "ELF64" : "ELF32")
                .append(sum.isFlutterDart ? " | Flutter/Dart" : "")
                .append('\n');
        if (symbolFilter != null && !symbolFilter.trim().isEmpty()) {
            String f = symbolFilter.trim().toLowerCase(Locale.US);
            sb.append("// Matched symbols:\n");
            int hits = 0;
            for (SymbolInfo s : sum.symbols) {
                if (s.name.toLowerCase(Locale.US).contains(f)) {
                    sb.append(String.format(Locale.US, "//   0x%x (size=%d) %s\n", s.value, s.size, s.name));
                    if (++hits >= 15) break;
                }
            }
        }
        String[] lines = sum.pseudocode.split("\n");
        int limit = Math.min(lines.length, Math.max(20, maxLines));
        for (int i = 0; i < limit; i++) {
            sb.append(lines[i]).append('\n');
        }
        if (lines.length > limit) {
            sb.append("// ... truncated (").append(lines.length - limit).append(" more lines)\n");
        }
        return sb.toString();
    }

    /**
     * Safely patches a UTF-8 string in-place inside an .so / Flutter libapp.so binary.
     * New string byte length must be <= old string byte length (padded with NUL bytes).
     */
    public static WorkspaceStorageEngine.OperationResult patchStringInPlace(
            File soFile, long fileOffset, String oldValue, String newValue, boolean createBackup
    ) {
        if (soFile == null || !soFile.isFile()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "SO file not found", 0, 0L);
        }
        if (fileOffset < 0 || oldValue == null || newValue == null) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Invalid patch parameters", 0, 0L);
        }
        byte[] oldBytes = oldValue.getBytes(StandardCharsets.UTF_8);
        byte[] newBytes = newValue.getBytes(StandardCharsets.UTF_8);
        if (newBytes.length > oldBytes.length) {
            return new WorkspaceStorageEngine.OperationResult(
                    false, "",
                    "Replacement (" + newBytes.length + " B) exceeds original slot (" + oldBytes.length + " B). Shorten text to preserve ELF offsets.",
                    0, 0L
            );
        }
        try {
            if (createBackup) {
                File bak = new File(soFile.getParentFile(), soFile.getName() + ".bak");
                if (!bak.exists()) {
                    try (FileInputStream in = new FileInputStream(soFile);
                         FileOutputStream out = new FileOutputStream(bak)) {
                        byte[] buf = new byte[64 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                }
            }
            try (RandomAccessFile raf = new RandomAccessFile(soFile, "rw")) {
                if (fileOffset + oldBytes.length > raf.length()) {
                    return new WorkspaceStorageEngine.OperationResult(false, "", "Offset out of bounds", 0, 0L);
                }
                raf.seek(fileOffset);
                byte[] existing = new byte[oldBytes.length];
                raf.readFully(existing);
                if (!Arrays.equals(existing, oldBytes)) {
                    return new WorkspaceStorageEngine.OperationResult(false, "", "Original bytes changed at offset 0x" + Long.toHexString(fileOffset), 0, 0L);
                }
                byte[] padded = new byte[oldBytes.length];
                System.arraycopy(newBytes, 0, padded, 0, newBytes.length);
                raf.seek(fileOffset);
                raf.write(padded);
            }
            return new WorkspaceStorageEngine.OperationResult(
                    true, soFile.getAbsolutePath(),
                    "Patched string at 0x" + Long.toHexString(fileOffset) + " (" + newBytes.length + "/" + oldBytes.length + " B)",
                    1, newBytes.length
            );
        } catch (IOException e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Patch failed: " + e.getMessage(), 0, 0L);
        }
    }

    private static void parseSymbols(
            byte[] data, ByteBuffer bb, boolean is64,
            SectionInfo symSec, SectionInfo strSec, List<SymbolInfo> out, int limit
    ) {
        int entSize = is64 ? 24 : 16;
        if (symSec.offset < 0 || symSec.size <= 0 || symSec.offset + symSec.size > data.length) return;
        int count = (int) Math.min(symSec.size / entSize, limit);
        for (int i = 0; i < count; i++) {
            int pos = (int) (symSec.offset + (long) i * entSize);
            if (pos + entSize > data.length) break;
            int stName = bb.getInt(pos);
            int stInfo;
            int stShndx;
            long stValue;
            long stSize;
            if (is64) {
                stInfo = bb.get(pos + 4) & 0xFF;
                stShndx = bb.getShort(pos + 6) & 0xFFFF;
                stValue = bb.getLong(pos + 8);
                stSize = bb.getLong(pos + 16);
            } else {
                stValue = bb.getInt(pos + 4) & 0xFFFFFFFFL;
                stSize = bb.getInt(pos + 8) & 0xFFFFFFFFL;
                stInfo = bb.get(pos + 12) & 0xFF;
                stShndx = bb.getShort(pos + 14) & 0xFFFF;
            }
            String name = readCString(data, strSec.offset + stName, strSec.offset + strSec.size);
            if (name.isEmpty()) continue;
            int bind = (stInfo >>> 4) & 0xF;
            int type = stInfo & 0xF;
            boolean isExport = stShndx != 0 && (bind == 1 || bind == 2);
            out.add(new SymbolInfo(name, stValue, stSize, bind, type, isExport));
        }
    }

    private static List<DisasmLine> disassemble(
            byte[] data, ByteBuffer bb, int eMachine,
            long fileOff, long vaddr, long size, int maxInsns
    ) {
        List<DisasmLine> out = new ArrayList<>();
        if (fileOff < 0 || size <= 0 || fileOff >= data.length) return out;
        long end = Math.min(data.length, fileOff + size);

        if (eMachine == 183) { // AArch64 (ARM64)
            long cur = fileOff;
            for (int i = 0; i < maxInsns && cur + 4 <= end; i++, cur += 4) {
                long pc = vaddr + (cur - fileOff);
                int insn = bb.getInt((int) cur);
                String hex = String.format(Locale.US, "%08X", insn);
                out.add(decodeArm64(pc, insn, hex));
            }
        } else if (eMachine == 40) { // ARM32
            long cur = fileOff;
            for (int i = 0; i < maxInsns && cur + 4 <= end; i++, cur += 4) {
                long pc = vaddr + (cur - fileOff);
                int insn = bb.getInt((int) cur);
                String hex = String.format(Locale.US, "%08X", insn);
                out.add(decodeArm32(pc, insn, hex));
            }
        } else { // x86_64 / x86 / generic quick decode
            long cur = fileOff;
            for (int i = 0; i < maxInsns && cur < end; i++) {
                long pc = vaddr + (cur - fileOff);
                int b0 = data[(int) cur] & 0xFF;
                if (b0 == 0xC3) {
                    out.add(new DisasmLine(pc, "C3", "ret", "", false, false, true, -1));
                    cur += 1;
                } else if (b0 == 0x90) {
                    out.add(new DisasmLine(pc, "90", "nop", "", false, false, false, -1));
                    cur += 1;
                } else if (b0 == 0x55) {
                    out.add(new DisasmLine(pc, "55", "push", "rbp", false, false, false, -1));
                    cur += 1;
                } else if (b0 == 0x5D) {
                    out.add(new DisasmLine(pc, "5D", "pop", "rbp", false, false, false, -1));
                    cur += 1;
                } else if (b0 == 0xE8 && cur + 5 <= end) {
                    int rel = bb.getInt((int) (cur + 1));
                    long target = pc + 5 + rel;
                    out.add(new DisasmLine(pc, "E8..", "call", String.format(Locale.US, "0x%x", target), true, true, false, target));
                    cur += 5;
                } else if (b0 == 0xE9 && cur + 5 <= end) {
                    int rel = bb.getInt((int) (cur + 1));
                    long target = pc + 5 + rel;
                    out.add(new DisasmLine(pc, "E9..", "jmp", String.format(Locale.US, "0x%x", target), true, false, false, target));
                    cur += 5;
                } else {
                    int step = Math.min(4, (int) (end - cur));
                    StringBuilder hx = new StringBuilder();
                    for (int k = 0; k < step; k++) hx.append(String.format(Locale.US, "%02X", data[(int) (cur + k)] & 0xFF));
                    out.add(new DisasmLine(pc, hx.toString(), "op", String.format(Locale.US, "0x%02x", b0), false, false, false, -1));
                    cur += step;
                }
            }
        }
        return out;
    }

    private static DisasmLine decodeArm64(long pc, int insn, String hex) {
        if (insn == 0xD65F03C0) return new DisasmLine(pc, hex, "ret", "x30", false, false, true, -1);
        if (insn == 0xD503201F) return new DisasmLine(pc, hex, "nop", "", false, false, false, -1);
        int top6 = (insn >>> 26) & 0x3F;
        if (top6 == 0x25) { // BL
            int imm26 = (insn << 6) >> 6;
            long target = pc + (long) imm26 * 4L;
            return new DisasmLine(pc, hex, "bl", String.format(Locale.US, "0x%x", target), true, true, false, target);
        }
        if (top6 == 0x05) { // B
            int imm26 = (insn << 6) >> 6;
            long target = pc + (long) imm26 * 4L;
            return new DisasmLine(pc, hex, "b", String.format(Locale.US, "0x%x", target), true, false, false, target);
        }
        if ((insn & 0xFF000010) == 0x54000000) { // B.cond
            int imm19 = ((insn >>> 5) << 13) >> 13;
            long target = pc + (long) imm19 * 4L;
            String[] conds = {"eq","ne","cs","cc","mi","pl","vs","vc","hi","ls","ge","lt","gt","le","al","nv"};
            return new DisasmLine(pc, hex, "b." + conds[insn & 0xF], String.format(Locale.US, "0x%x", target), true, false, false, target);
        }
        if ((insn & 0x7E000000) == 0x34000000) { // CBZ/CBNZ
            boolean nz = (insn & 0x01000000) != 0;
            int rt = insn & 0x1F;
            int imm19 = ((insn >>> 5) << 13) >> 13;
            long target = pc + (long) imm19 * 4L;
            return new DisasmLine(pc, hex, nz ? "cbnz" : "cbz", String.format(Locale.US, "x%d, 0x%x", rt, target), true, false, false, target);
        }
        if ((insn & 0x9F000000) == 0x90000000) { // ADRP
            int rd = insn & 0x1F;
            long immLo = (insn >>> 29) & 0x3L;
            long immHi = ((insn >>> 5) << 13) >> 13;
            long imm = ((immHi << 2) | immLo) << 12;
            long page = (pc & ~0xFFFL) + imm;
            return new DisasmLine(pc, hex, "adrp", String.format(Locale.US, "x%d, 0x%x", rd, page), false, false, false, -1);
        }
        if ((insn & 0x7F800000) == 0x52800000) { // MOVZ
            int rd = insn & 0x1F;
            int imm16 = (insn >>> 5) & 0xFFFF;
            return new DisasmLine(pc, hex, "mov", String.format(Locale.US, "x%d, #0x%x", rd, imm16), false, false, false, -1);
        }
        if ((insn & 0x7F800000) == 0x11000000 || (insn & 0x7F800000) == 0x51000000) { // ADD/SUB imm
            boolean isSub = (insn & 0x40000000) != 0;
            int rd = insn & 0x1F;
            int rn = (insn >>> 5) & 0x1F;
            int imm12 = (insn >>> 10) & 0xFFF;
            return new DisasmLine(pc, hex, isSub ? "sub" : "add", String.format(Locale.US, "x%d, x%d, #0x%x", rd, rn, imm12), false, false, false, -1);
        }
        if ((insn & 0xFFC00000) == 0xA9000000 || (insn & 0xFFC00000) == 0xA9BF0000 || (insn & 0xFFC00000) == 0xA9800000) {
            return new DisasmLine(pc, hex, "stp", String.format(Locale.US, "x%d, x%d, [x%d, ..]", insn & 0x1F, (insn >>> 10) & 0x1F, (insn >>> 5) & 0x1F), false, false, false, -1);
        }
        if ((insn & 0xFFC00000) == 0xA9400000 || (insn & 0xFFC00000) == 0xA8C00000) {
            return new DisasmLine(pc, hex, "ldp", String.format(Locale.US, "x%d, x%d, [x%d, ..]", insn & 0x1F, (insn >>> 10) & 0x1F, (insn >>> 5) & 0x1F), false, false, false, -1);
        }
        if ((insn & 0xFFFFFC1F) == 0xD63F0000) {
            return new DisasmLine(pc, hex, "blr", "x" + ((insn >>> 5) & 0x1F), true, true, false, -1);
        }
        if ((insn & 0xFFFFFC1F) == 0xD61F0000) {
            return new DisasmLine(pc, hex, "br", "x" + ((insn >>> 5) & 0x1F), true, false, false, -1);
        }
        if ((insn & 0xFFE0FC00) == 0xF9400000) {
            int imm12 = ((insn >>> 10) & 0xFFF) * 8;
            return new DisasmLine(pc, hex, "ldr", String.format(Locale.US, "x%d, [x%d, #0x%x]", insn & 0x1F, (insn >>> 5) & 0x1F, imm12), false, false, false, -1);
        }
        if ((insn & 0xFFE0FC00) == 0xF9000000) {
            int imm12 = ((insn >>> 10) & 0xFFF) * 8;
            return new DisasmLine(pc, hex, "str", String.format(Locale.US, "x%d, [x%d, #0x%x]", insn & 0x1F, (insn >>> 5) & 0x1F, imm12), false, false, false, -1);
        }
        return new DisasmLine(pc, hex, "inst", "0x" + hex, false, false, false, -1);
    }

    private static DisasmLine decodeArm32(long pc, int insn, String hex) {
        if (insn == 0xE12FFF1E) return new DisasmLine(pc, hex, "bx", "lr", false, false, true, -1);
        if (insn == 0xE1A00000) return new DisasmLine(pc, hex, "nop", "", false, false, false, -1);
        int op = (insn >>> 24) & 0xF;
        if (op == 0xB || op == 0xA) {
            int imm24 = (insn << 8) >> 8;
            long target = pc + 8 + (long) imm24 * 4L;
            boolean isLink = op == 0xB;
            return new DisasmLine(pc, hex, isLink ? "bl" : "b", String.format(Locale.US, "0x%x", target), true, isLink, false, target);
        }
        if ((insn & 0x0FFF0000) == 0x092D0000) return new DisasmLine(pc, hex, "push", String.format(Locale.US, "{mask=0x%x}", insn & 0xFFFF), false, false, false, -1);
        if ((insn & 0x0FFF0000) == 0x08BD0000) return new DisasmLine(pc, hex, "pop", String.format(Locale.US, "{mask=0x%x}", insn & 0xFFFF), false, false, (insn & 0x8000) != 0, -1);
        return new DisasmLine(pc, hex, "arm", "0x" + hex, false, false, false, -1);
    }

    private static List<BasicBlock> buildCfg(List<DisasmLine> insns) {
        List<BasicBlock> blocks = new ArrayList<>();
        if (insns.isEmpty()) return blocks;
        Set<Long> leaders = new LinkedHashSet<>();
        leaders.add(insns.get(0).address);
        for (int i = 0; i < insns.size(); i++) {
            DisasmLine d = insns.get(i);
            if (d.isBranch || d.isReturn) {
                if (d.branchTarget > 0) leaders.add(d.branchTarget);
                if (i + 1 < insns.size()) leaders.add(insns.get(i + 1).address);
            }
        }
        int id = 0;
        int startIdx = 0;
        while (startIdx < insns.size() && blocks.size() < 80) {
            int endIdx = startIdx;
            List<Long> succ = new ArrayList<>();
            while (endIdx < insns.size()) {
                DisasmLine d = insns.get(endIdx);
                if (endIdx > startIdx && leaders.contains(d.address)) {
                    endIdx--;
                    break;
                }
                if (d.isBranch || d.isReturn) {
                    if (d.branchTarget > 0) succ.add(d.branchTarget);
                    if (d.isBranch && !d.mnemonic.equals("b") && !d.mnemonic.equals("jmp") && endIdx + 1 < insns.size()) {
                        succ.add(insns.get(endIdx + 1).address);
                    }
                    break;
                }
                endIdx++;
            }
            if (endIdx >= insns.size()) endIdx = insns.size() - 1;
            long sAddr = insns.get(startIdx).address;
            long eAddr = insns.get(endIdx).address;
            DisasmLine tail = insns.get(endIdx);
            String kind = tail.isReturn ? "return" : (tail.isCall ? "call" : (tail.isBranch ? "branch" : "fallthrough"));
            blocks.add(new BasicBlock(id++, sAddr, eAddr, (endIdx - startIdx + 1), succ, kind));
            startIdx = endIdx + 1;
        }
        return blocks;
    }

    private static String buildPseudocode(
            String name, String arch, boolean isFlutter,
            List<SymbolInfo> symbols, List<DisasmLine> insns, List<BasicBlock> blocks
    ) {
        Map<Long, String> symMap = new LinkedHashMap<>();
        for (SymbolInfo s : symbols) {
            if (s.value > 0 && !symMap.containsKey(s.value)) symMap.put(s.value, s.name);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("// Decompiled Pseudo-C (").append(arch).append(") — ").append(name).append('\n');
        if (isFlutter) {
            sb.append("// Detected Flutter/Dart AOT snapshot binary\n");
        }
        sb.append("int entry_func(void *x0, void *x1, void *x2) {\n");
        int lines = 0;
        for (BasicBlock bb : blocks) {
            if (lines > 140) {
                sb.append("    // ... additional blocks omitted\n");
                break;
            }
            sb.append(String.format(Locale.US, "  bb_%d_0x%x: // %d insn (%s)\n", bb.id, bb.startAddr, bb.insnCount, bb.summary));
            lines++;
            for (DisasmLine d : insns) {
                if (d.address < bb.startAddr || d.address > bb.endAddr) continue;
                if (d.isCall) {
                    String targetName = symMap.get(d.branchTarget);
                    String label = targetName != null ? targetName : (d.branchTarget > 0 ? String.format(Locale.US, "sub_%x", d.branchTarget) : d.operands);
                    sb.append("    ").append(label).append("(x0, x1);\n");
                    lines++;
                } else if (d.mnemonic.startsWith("b.") || d.mnemonic.equals("cbz") || d.mnemonic.equals("cbnz")) {
                    sb.append(String.format(Locale.US, "    if (%s) goto loc_%x;\n", d.mnemonic, d.branchTarget));
                    lines++;
                } else if (d.mnemonic.equals("b") || d.mnemonic.equals("jmp")) {
                    sb.append(String.format(Locale.US, "    goto loc_%x;\n", d.branchTarget));
                    lines++;
                } else if (d.mnemonic.equals("mov") || d.mnemonic.equals("adrp")) {
                    sb.append("    ").append(d.operands.replace(", ", " = ")).append(";\n");
                    lines++;
                } else if (d.mnemonic.equals("add") || d.mnemonic.equals("sub")) {
                    sb.append("    // ").append(d.mnemonic).append(' ').append(d.operands).append('\n');
                    lines++;
                } else if (d.isReturn) {
                    sb.append("    return (int)x0;\n");
                    lines++;
                }
            }
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static void extractStringItems(byte[] data, int start, int end, List<StringItem> out, int limit) {
        int i = Math.max(0, start);
        int max = Math.min(data.length, end);
        while (i < max && out.size() < limit) {
            int s = i;
            while (i < max && data[i] >= 0x20 && data[i] <= 0x7E) i++;
            int len = i - s;
            if (len >= 5 && len <= 220 && (i >= max || data[i] == 0)) {
                String val = new String(data, s, len, StandardCharsets.US_ASCII);
                boolean dart = val.startsWith("package:") || val.contains("dart:")
                        || val.contains("flutter") || val.contains("http://") || val.contains("https://");
                out.add(new StringItem(s, val, dart));
            }
            i++;
        }
    }

    private static List<String> scanStrings(byte[] data, int start, int end, int minLen, int limit, boolean any) {
        List<String> out = new ArrayList<>();
        int i = Math.max(0, start);
        int max = Math.min(data.length, end);
        while (i < max && out.size() < limit) {
            int s = i;
            while (i < max && data[i] >= 0x20 && data[i] <= 0x7E) i++;
            if (i - s >= minLen) {
                out.add(new String(data, s, i - s, StandardCharsets.US_ASCII));
            }
            i++;
        }
        return out;
    }

    private static String readCString(byte[] data, long start, long maxEnd) {
        if (start < 0 || start >= data.length) return "";
        int end = (int) Math.min(data.length, Math.max(start, maxEnd));
        int s = (int) start;
        int e = s;
        while (e < end && data[e] != 0 && (e - s) < 256) e++;
        return new String(data, s, e - s, StandardCharsets.UTF_8);
    }

    private static byte[] readUpTo(File f, int maxBytes) throws IOException {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream baos = new ByteArrayOutputStream(Math.min(maxBytes, 65536))) {
            byte[] buf = new byte[64 * 1024];
            int rem = maxBytes;
            while (rem > 0) {
                int n = fis.read(buf, 0, Math.min(buf.length, rem));
                if (n < 0) break;
                baos.write(buf, 0, n);
                rem -= n;
            }
            return baos.toByteArray();
        }
    }

    private static String mapMachine(int eMachine) {
        switch (eMachine) {
            case 183: return "ARM64 (AArch64)";
            case 40: return "ARM32 (armeabi-v7a)";
            case 62: return "x86_64";
            case 3: return "x86 (i386)";
            case 8: return "MIPS";
            case 243: return "RISC-V";
            default: return "ELF Machine #" + eMachine;
        }
    }

    private static ElfSummary invalid(String err) {
        return new ElfSummary(false, err, "Unknown", false, true, 0, 0, false,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), "", new ArrayList<>());
    }
}
