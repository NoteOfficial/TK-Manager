package com.example.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Code formatter and minifier supporting strict mode (default, reporting exact line/col errors)
 * and permissive mode (best-effort formatting/minifying for recoverable syntax errors).
 */
public final class CodeFormatEngine {
    public static final class FormatResult {
        public final boolean success;
        public final String output;
        public final String language;
        public final boolean strictMode;
        public final int errorLine;
        public final int errorCol;
        public final String errorMessage;
        public final boolean recoverable;

        public FormatResult(
                boolean success,
                String output,
                String language,
                boolean strictMode,
                int errorLine,
                int errorCol,
                String errorMessage,
                boolean recoverable
        ) {
            this.success = success;
            this.output = output;
            this.language = language;
            this.strictMode = strictMode;
            this.errorLine = errorLine;
            this.errorCol = errorCol;
            this.errorMessage = errorMessage;
            this.recoverable = recoverable;
        }
    }

    private CodeFormatEngine() {}

    public static FormatResult format(String code, String fileName, boolean strictMode) {
        String lang = detectLanguage(fileName, code);
        String source = code == null ? "" : code;
        switch (lang) {
            case "json":
                return processJson(source, false, strictMode);
            case "xml":
            case "html":
                return processMarkup(source, lang, false, strictMode);
            case "css":
                return processBraceLanguage(source, "css", false, strictMode);
            case "js":
                return processBraceLanguage(source, "js", false, strictMode);
            case "lua":
                return processLua(source, false, strictMode);
            default:
                return processGeneric(source, lang, false, strictMode);
        }
    }

    public static FormatResult minify(String code, String fileName, boolean strictMode) {
        String lang = detectLanguage(fileName, code);
        String source = code == null ? "" : code;
        switch (lang) {
            case "json":
                return processJson(source, true, strictMode);
            case "xml":
            case "html":
                return processMarkup(source, lang, true, strictMode);
            case "css":
                return processBraceLanguage(source, "css", true, strictMode);
            case "js":
                return processBraceLanguage(source, "js", true, strictMode);
            case "lua":
                return processLua(source, true, strictMode);
            default:
                return processGeneric(source, lang, true, strictMode);
        }
    }

    public static String detectLanguage(String fileName, String content) {
        if (fileName != null) {
            String lower = fileName.toLowerCase(Locale.US);
            if (lower.endsWith(".json")) return "json";
            if (lower.endsWith(".xml") || lower.endsWith(".axml") || lower.endsWith(".svg")) return "xml";
            if (lower.endsWith(".html") || lower.endsWith(".htm")) return "html";
            if (lower.endsWith(".css")) return "css";
            if (lower.endsWith(".js") || lower.endsWith(".mjs") || lower.endsWith(".ts")) return "js";
            if (lower.endsWith(".lua") || lower.endsWith(".aly")) return "lua";
            if (lower.endsWith(".smali")) return "smali";
        }
        String trim = content == null ? "" : content.trim();
        if (trim.startsWith("{") || trim.startsWith("[")) return "json";
        if (trim.startsWith("<!DOCTYPE html") || trim.startsWith("<html")) return "html";
        if (trim.startsWith("<")) return "xml";
        if (trim.startsWith("require ") || trim.startsWith("import \"") || trim.contains("loadlayout(")
                || trim.contains("function ") && trim.contains("end")) return "lua";
        return "text";
    }

    private static FormatResult processJson(String src, boolean minify, boolean strictMode) {
        if (strictMode) {
            int[] err = validateDelimiters(src, true);
            if (err != null) {
                return new FormatResult(false, src, "json", true, err[0], err[1], errMessage(err[2]), true);
            }
            // Reject trailing commas in strict JSON mode
            for (int i = 0; i < src.length(); i++) {
                if (src.charAt(i) == '"') {
                    i = skipString(src, i);
                    continue;
                }
                if (src.charAt(i) == ',') {
                    int j = i + 1;
                    while (j < src.length() && Character.isWhitespace(src.charAt(j))) j++;
                    if (j < src.length() && (src.charAt(j) == '}' || src.charAt(j) == ']')) {
                        int[] lc = lineColAt(src, i);
                        return new FormatResult(false, src, "json", true, lc[0], lc[1],
                                "Trailing comma before '" + src.charAt(j) + "'", true);
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder(src.length() + 64);
        boolean inStr = false;
        boolean esc = false;
        int indent = 0;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (inStr) {
                out.append(c);
                if (esc) {
                    esc = false;
                } else if (c == '\\') {
                    esc = true;
                } else if (c == '"') {
                    inStr = false;
                }
                continue;
            }
            if (Character.isWhitespace(c)) continue;
            if (c == '"') {
                inStr = true;
                out.append(c);
            } else if (c == '{' || c == '[') {
                out.append(c);
                if (!minify) {
                    indent++;
                    int next = nextNonWs(src, i + 1);
                    if (next != -1 && src.charAt(next) != '}' && src.charAt(next) != ']') {
                        out.append('\n');
                        appendIndent(out, indent);
                    }
                }
            } else if (c == '}' || c == ']') {
                if (!minify) {
                    indent = Math.max(0, indent - 1);
                    char prev = lastNonSpaceChar(out);
                    if (prev != '{' && prev != '[') {
                        out.append('\n');
                        appendIndent(out, indent);
                    }
                }
                out.append(c);
            } else if (c == ',') {
                out.append(',');
                if (!minify) {
                    out.append('\n');
                    appendIndent(out, indent);
                }
            } else if (c == ':') {
                out.append(minify ? ":" : ": ");
            } else {
                out.append(c);
            }
        }
        return new FormatResult(true, out.toString(), "json", strictMode, -1, -1, null, false);
    }

    private static FormatResult processMarkup(String src, String lang, boolean minify, boolean strictMode) {
        if (strictMode) {
            int lt = 0;
            for (int i = 0; i < src.length(); i++) {
                char c = src.charAt(i);
                if (c == '<') lt++;
                else if (c == '>') lt--;
                if (lt < 0 || lt > 1) {
                    int[] lc = lineColAt(src, i);
                    return new FormatResult(false, src, lang, true, lc[0], lc[1],
                            lt < 0 ? "Unexpected closing '>'" : "Unclosed '<' tag", true);
                }
            }
            if (lt != 0) {
                int[] lc = lineColAt(src, Math.max(0, src.length() - 1));
                return new FormatResult(false, src, lang, true, lc[0], lc[1], "Unclosed tag at end of file", true);
            }
        }
        if (minify) {
            String compact = src.replaceAll(">\\s+<", "><").replaceAll("\\s{2,}", " ").trim();
            return new FormatResult(true, compact, lang, strictMode, -1, -1, null, false);
        }
        String normalized = src.replaceAll(">\\s*<", ">\n<");
        String[] lines = normalized.split("\\r?\\n");
        StringBuilder out = new StringBuilder(src.length() + 64);
        int indent = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("</")) indent = Math.max(0, indent - 1);
            appendIndent(out, indent);
            out.append(line).append('\n');
            boolean selfClosing = line.endsWith("/>") || line.startsWith("<?") || line.startsWith("<!")
                    || (lang.equals("html") && line.matches("(?i)^<(meta|link|br|hr|img|input)\\b.*"));
            if (line.startsWith("<") && !line.startsWith("</") && !selfClosing && !line.contains("</")) {
                indent++;
            }
        }
        return new FormatResult(true, out.toString().trim(), lang, strictMode, -1, -1, null, false);
    }

    private static FormatResult processBraceLanguage(String src, String lang, boolean minify, boolean strictMode) {
        if (strictMode) {
            int[] err = validateDelimiters(src, false);
            if (err != null) {
                return new FormatResult(false, src, lang, true, err[0], err[1], errMessage(err[2]), true);
            }
        }
        if (minify) {
            String min = src.replaceAll("/\\*[\\s\\S]*?\\*/", "")
                    .replaceAll("\\s+", " ")
                    .replaceAll("\\s*([{};:,])\\s*", "$1")
                    .trim();
            return new FormatResult(true, min, lang, strictMode, -1, -1, null, false);
        }
        StringBuilder out = new StringBuilder(src.length() + 128);
        boolean inStr = false;
        char quote = 0;
        boolean esc = false;
        int indent = 0;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (inStr) {
                out.append(c);
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == quote) inStr = false;
                continue;
            }
            if (c == '"' || c == '\'') {
                inStr = true;
                quote = c;
                out.append(c);
            } else if (c == '{') {
                out.append(" {\n");
                indent++;
                appendIndent(out, indent);
            } else if (c == '}') {
                indent = Math.max(0, indent - 1);
                out.append('\n');
                appendIndent(out, indent);
                out.append("}\n");
                appendIndent(out, indent);
            } else if (c == ';') {
                out.append(";\n");
                appendIndent(out, indent);
            } else if (c == '\r') {
                // skip
            } else if (c == '\n') {
                // collapse blank lines inside braces
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                    out.append('\n');
                    appendIndent(out, indent);
                }
            } else {
                out.append(c);
            }
        }
        return new FormatResult(true, out.toString().replaceAll("[ \\t]+\\n", "\n").trim(), lang, strictMode, -1, -1, null, false);
    }

    private static FormatResult processLua(String src, boolean minify, boolean strictMode) {
        if (strictMode) {
            int[] err = validateDelimiters(src.replaceAll("--\\[\\[[\\s\\S]*?\\]\\]", "")
                    .replaceAll("--[^\\n]*", ""), false);
            if (err != null) {
                return new FormatResult(false, src, "lua", true, err[0], err[1], errMessage(err[2]), true);
            }
        }
        if (minify) {
            String stripped = src.replaceAll("--\\[\\[[\\s\\S]*?\\]\\]", "")
                    .replaceAll("--[^\\n]*", "")
                    .replaceAll("[ \\t]+", " ")
                    .replaceAll("\\n{2,}", "\n")
                    .trim();
            return new FormatResult(true, stripped, "lua", strictMode, -1, -1, null, false);
        }
        String[] lines = src.split("\\r?\\n");
        StringBuilder out = new StringBuilder(src.length() + 128);
        int indent = 0;
        boolean inBlockComment = false;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                out.append('\n');
                continue;
            }
            if (inBlockComment) {
                appendIndent(out, indent);
                out.append(line).append('\n');
                if (line.contains("]]")) inBlockComment = false;
                continue;
            }
            if (line.startsWith("--[[")) {
                appendIndent(out, indent);
                out.append(line).append('\n');
                if (!line.contains("]]")) inBlockComment = true;
                continue;
            }
            // Strip trailing line comment only for keyword detection
            String codePart = line;
            int commentIdx = codePart.indexOf("--");
            if (commentIdx >= 0) codePart = codePart.substring(0, commentIdx).trim();
            String lower = codePart.toLowerCase(Locale.US);

            boolean dedentBefore = lower.startsWith("end")
                    || lower.startsWith("else")
                    || lower.startsWith("elseif")
                    || lower.startsWith("until")
                    || lower.startsWith("}")
                    || lower.startsWith("case ")
                    || lower.startsWith("default")
                    || lower.startsWith("when ");
            if (dedentBefore) {
                indent = Math.max(0, indent - 1);
            }

            appendIndent(out, indent);
            out.append(line).append('\n');

            // AndroLua / FusionApp 2 block openers & table layout braces
            boolean closesSameLine = (lower.contains(" end") || lower.endsWith(" end"))
                    && (lower.startsWith("if ") || lower.startsWith("for ") || lower.startsWith("while ")
                    || lower.startsWith("function") || lower.contains("function("));
            boolean openKeyword = !closesSameLine && (
                    lower.matches(".*\\b(then|do|repeat|else|elseif)\\b\\s*$")
                    || lower.matches("^(local\\s+)?function\\b.*")
                    || lower.matches(".*=\\s*function\\s*\\(.*")
                    || lower.matches("^switch\\b.*")
                    || lower.matches("^case\\b.*")
                    || lower.matches("^default\\b.*")
                    || lower.matches("^when\\b.*")
            );
            int braceDelta = 0;
            boolean inStr = false;
            char q = 0;
            boolean esc = false;
            for (int i = 0; i < codePart.length(); i++) {
                char c = codePart.charAt(i);
                if (inStr) {
                    if (esc) esc = false;
                    else if (c == '\\') esc = true;
                    else if (c == q) inStr = false;
                } else {
                    if (c == '"' || c == '\'') { inStr = true; q = c; }
                    else if (c == '{') braceDelta++;
                    else if (c == '}') braceDelta--;
                }
            }
            if (openKeyword) indent++;
            if (braceDelta > 0) indent += braceDelta;
            else if (braceDelta < 0 && !lower.startsWith("}")) indent = Math.max(0, indent + braceDelta);
        }
        return new FormatResult(true, out.toString().trim(), "lua", strictMode, -1, -1, null, false);
    }

    private static FormatResult processGeneric(String src, String lang, boolean minify, boolean strictMode) {
        if (minify) {
            String min = src.replaceAll("[ \\t]+", " ").replaceAll("\\n{2,}", "\n").trim();
            return new FormatResult(true, min, lang, strictMode, -1, -1, null, false);
        }
        String[] lines = src.split("\\r?\\n");
        StringBuilder out = new StringBuilder(src.length());
        for (String line : lines) {
            out.append(line.replaceAll("\\s+$", "")).append('\n');
        }
        return new FormatResult(true, out.toString().trim(), lang, strictMode, -1, -1, null, false);
    }

    private static int[] validateDelimiters(String src, boolean jsonOnly) {
        Deque<Character> stack = new ArrayDeque<>();
        Deque<Integer> posStack = new ArrayDeque<>();
        boolean inStr = false;
        char quote = 0;
        boolean esc = false;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (inStr) {
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == quote) inStr = false;
                else if (c == '\n' && jsonOnly) {
                    int[] lc = lineColAt(src, i);
                    return new int[]{lc[0], lc[1], 1};
                }
                continue;
            }
            if (c == '"' || (!jsonOnly && c == '\'')) {
                inStr = true;
                quote = c;
            } else if (c == '{' || c == '[' || (!jsonOnly && c == '(')) {
                stack.push(c);
                posStack.push(i);
            } else if (c == '}' || c == ']' || (!jsonOnly && c == ')')) {
                if (stack.isEmpty()) {
                    int[] lc = lineColAt(src, i);
                    return new int[]{lc[0], lc[1], 2};
                }
                char open = stack.pop();
                posStack.pop();
                if (!matches(open, c)) {
                    int[] lc = lineColAt(src, i);
                    return new int[]{lc[0], lc[1], 3};
                }
            }
        }
        if (inStr) {
            int[] lc = lineColAt(src, Math.max(0, src.length() - 1));
            return new int[]{lc[0], lc[1], 1};
        }
        if (!stack.isEmpty()) {
            int pos = posStack.peek() != null ? posStack.peek() : 0;
            int[] lc = lineColAt(src, pos);
            return new int[]{lc[0], lc[1], 4};
        }
        return null;
    }

    private static String errMessage(int code) {
        switch (code) {
            case 1: return "Unterminated string literal";
            case 2: return "Unexpected closing delimiter";
            case 3: return "Mismatched closing delimiter";
            case 4: return "Unclosed opening delimiter";
            default: return "Syntax error";
        }
    }

    private static boolean matches(char open, char close) {
        return (open == '{' && close == '}')
                || (open == '[' && close == ']')
                || (open == '(' && close == ')');
    }

    private static int skipString(String s, int start) {
        boolean esc = false;
        for (int i = start + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) esc = false;
            else if (c == '\\') esc = true;
            else if (c == '"') return i;
        }
        return s.length() - 1;
    }

    private static int nextNonWs(String s, int start) {
        for (int i = start; i < s.length(); i++) {
            if (!Character.isWhitespace(s.charAt(i))) return i;
        }
        return -1;
    }

    private static char lastNonSpaceChar(StringBuilder sb) {
        for (int i = sb.length() - 1; i >= 0; i--) {
            char c = sb.charAt(i);
            if (!Character.isWhitespace(c)) return c;
        }
        return '\0';
    }

    private static void appendIndent(StringBuilder sb, int level) {
        for (int i = 0; i < level; i++) sb.append("  ");
    }

    private static int[] lineColAt(String src, int index) {
        int line = 1;
        int col = 1;
        int lim = Math.min(index, src.length());
        for (int i = 0; i < lim; i++) {
            if (src.charAt(i) == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
        }
        return new int[]{line, col};
    }
}
