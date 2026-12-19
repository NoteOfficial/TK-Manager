package com.example.core;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java / Android Canvas utility to convert Android VectorDrawable XML (<vector>)
 * into real SVG text, preview Bitmap, or exported PNG file.
 */
public final class VectorDrawableTool {

    public static final class VectorModel {
        public final boolean valid;
        public final String error;
        public final float viewportWidth;
        public final float viewportHeight;
        public final int widthPx;
        public final int heightPx;
        public final List<VectorPathItem> paths;

        public VectorModel(boolean valid, String error, float viewportWidth, float viewportHeight,
                           int widthPx, int heightPx, List<VectorPathItem> paths) {
            this.valid = valid;
            this.error = error;
            this.viewportWidth = viewportWidth;
            this.viewportHeight = viewportHeight;
            this.widthPx = widthPx;
            this.heightPx = heightPx;
            this.paths = paths;
        }
    }

    public static final class VectorPathItem {
        public final String pathData;
        public final String fillColor;
        public final String strokeColor;
        public final float strokeWidth;
        public final float fillAlpha;

        public VectorPathItem(String pathData, String fillColor, String strokeColor,
                              float strokeWidth, float fillAlpha) {
            this.pathData = pathData;
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            this.strokeWidth = strokeWidth;
            this.fillAlpha = fillAlpha;
        }
    }

    private VectorDrawableTool() {}

    public static VectorModel parseVectorXml(String xml) {
        if (xml == null || !xml.contains("<vector")) {
            return new VectorModel(false, "Not a VectorDrawable (<vector>) XML resource.", 24f, 24f, 24, 24, new ArrayList<>());
        }
        try {
            float vpW = parseFloatAttr(xml, "viewportWidth", 24f);
            float vpH = parseFloatAttr(xml, "viewportHeight", 24f);
            int wPx = Math.max(24, Math.min(2048, (int) parseFloatAttr(xml, "width", vpW)));
            int hPx = Math.max(24, Math.min(2048, (int) parseFloatAttr(xml, "height", vpH)));

            List<VectorPathItem> paths = new ArrayList<>();
            Matcher m = Pattern.compile("<path\\b[^>]*?>", Pattern.DOTALL).matcher(xml);
            while (m.find()) {
                String tag = m.group();
                String d = parseStringAttr(tag, "pathData");
                if (d == null || d.trim().isEmpty()) continue;
                String fill = parseStringAttr(tag, "fillColor");
                String stroke = parseStringAttr(tag, "strokeColor");
                float sw = parseFloatAttr(tag, "strokeWidth", 0f);
                float alpha = parseFloatAttr(tag, "fillAlpha", 1f);
                paths.add(new VectorPathItem(d.trim(), fill, stroke, sw, alpha));
            }
            if (paths.isEmpty()) {
                return new VectorModel(false, "Vector XML contains no <path> data elements.", vpW, vpH, wPx, hPx, paths);
            }
            return new VectorModel(true, "", vpW, vpH, wPx, hPx, paths);
        } catch (Exception e) {
            return new VectorModel(false, "Vector parse error: " + e.getMessage(), 24f, 24f, 24, 24, new ArrayList<>());
        }
    }

    public static String convertVectorXmlToSvg(String xml) {
        VectorModel model = parseVectorXml(xml);
        if (!model.valid) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %.2f %.2f\">\n",
                model.widthPx, model.heightPx, model.viewportWidth, model.viewportHeight));
        for (VectorPathItem p : model.paths) {
            sb.append("  <path d=\"").append(escapeAttr(p.pathData)).append("\"");
            if (p.fillColor != null && !p.fillColor.isEmpty() && !p.fillColor.startsWith("@")) {
                sb.append(" fill=\"").append(toSvgColor(p.fillColor)).append("\"");
                String op = toSvgOpacity(p.fillColor, p.fillAlpha);
                if (op != null) sb.append(" fill-opacity=\"").append(op).append("\"");
            } else if (p.fillColor == null || p.fillColor.isEmpty()) {
                sb.append(" fill=\"none\"");
            } else {
                sb.append(" fill=\"#808080\"");
            }
            if (p.strokeColor != null && !p.strokeColor.isEmpty() && !p.strokeColor.startsWith("@")) {
                sb.append(" stroke=\"").append(toSvgColor(p.strokeColor)).append("\"");
                if (p.strokeWidth > 0f) {
                    sb.append(String.format(Locale.US, " stroke-width=\"%.2f\"", p.strokeWidth));
                }
            }
            sb.append(" />\n");
        }
        sb.append("</svg>\n");
        return sb.toString();
    }

    public static Bitmap renderVectorToBitmap(String xml, int outputSizePx) {
        VectorModel model = parseVectorXml(xml);
        if (!model.valid) return null;
        int sz = Math.max(64, Math.min(1024, outputSizePx));
        Bitmap bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        float scaleX = sz / Math.max(1f, model.viewportWidth);
        float scaleY = sz / Math.max(1f, model.viewportHeight);
        float scale = Math.min(scaleX, scaleY);
        float dx = (sz - model.viewportWidth * scale) / 2f;
        float dy = (sz - model.viewportHeight * scale) / 2f;
        canvas.translate(dx, dy);
        canvas.scale(scale, scale);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (VectorPathItem item : model.paths) {
            Path path = parseSvgPath(item.pathData);
            if (path == null) continue;
            if (item.fillColor != null && !item.fillColor.isEmpty()) {
                int c = parseAndroidColor(item.fillColor, Color.parseColor("#888888"));
                int a = (int) (Color.alpha(c) * Math.max(0f, Math.min(1f, item.fillAlpha)));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((a << 24) | (c & 0x00FFFFFF));
                canvas.drawPath(path, paint);
            }
            if (item.strokeColor != null && !item.strokeColor.isEmpty() && item.strokeWidth > 0f) {
                int sc = parseAndroidColor(item.strokeColor, Color.parseColor("#888888"));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(item.strokeWidth);
                paint.setColor(sc);
                canvas.drawPath(path, paint);
            }
        }
        return bmp;
    }

    public static WorkspaceStorageEngine.OperationResult exportVectorToPng(String xml, String outPngPath, int sizePx) {
        Bitmap bmp = renderVectorToBitmap(xml, sizePx);
        if (bmp == null) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Not a valid VectorDrawable XML.", 0, 0L);
        }
        try {
            File out = new File(outPngPath);
            if (out.getParentFile() != null) out.getParentFile().mkdirs();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos);
            byte[] data = baos.toByteArray();
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(data);
            }
            bmp.recycle();
            return new WorkspaceStorageEngine.OperationResult(true, out.getAbsolutePath(),
                    "Exported PNG (" + sizePx + "x" + sizePx + ")", 1, data.length);
        } catch (Exception e) {
            bmp.recycle();
            return new WorkspaceStorageEngine.OperationResult(false, "", "PNG export failed: " + e.getMessage(), 0, 0L);
        }
    }

    public static WorkspaceStorageEngine.OperationResult exportVectorToSvg(String xml, String outSvgPath) {
        String svg = convertVectorXmlToSvg(xml);
        if (svg.isEmpty()) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "Not a valid VectorDrawable XML.", 0, 0L);
        }
        try {
            File out = new File(outSvgPath);
            if (out.getParentFile() != null) out.getParentFile().mkdirs();
            byte[] data = svg.getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(data);
            }
            return new WorkspaceStorageEngine.OperationResult(true, out.getAbsolutePath(),
                    "Exported SVG (" + data.length + " B)", 1, data.length);
        } catch (Exception e) {
            return new WorkspaceStorageEngine.OperationResult(false, "", "SVG export failed: " + e.getMessage(), 0, 0L);
        }
    }

    private static Path parseSvgPath(String d) {
        try {
            Path path = new Path();
            List<String> tokens = tokenizePath(d);
            int i = 0;
            char cmd = 0;
            float cx = 0f, cy = 0f, sx = 0f, sy = 0f, lastCtrlX = 0f, lastCtrlY = 0f;
            char lastCmd = 0;

            while (i < tokens.size()) {
                String tok = tokens.get(i);
                if (tok.length() == 1 && Character.isLetter(tok.charAt(0))) {
                    cmd = tok.charAt(0);
                    i++;
                }
                if (cmd == 0) break;

                switch (cmd) {
                    case 'M': case 'm': {
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 'm') { cx += x; cy += y; } else { cx = x; cy = y; }
                        path.moveTo(cx, cy);
                        sx = cx; sy = cy;
                        cmd = (cmd == 'm') ? 'l' : 'L';
                        break;
                    }
                    case 'L': case 'l': {
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 'l') { cx += x; cy += y; } else { cx = x; cy = y; }
                        path.lineTo(cx, cy);
                        break;
                    }
                    case 'H': case 'h': {
                        float x = Float.parseFloat(tokens.get(i++));
                        cx = (cmd == 'h') ? cx + x : x;
                        path.lineTo(cx, cy);
                        break;
                    }
                    case 'V': case 'v': {
                        float y = Float.parseFloat(tokens.get(i++));
                        cy = (cmd == 'v') ? cy + y : y;
                        path.lineTo(cx, cy);
                        break;
                    }
                    case 'C': case 'c': {
                        float x1 = Float.parseFloat(tokens.get(i++));
                        float y1 = Float.parseFloat(tokens.get(i++));
                        float x2 = Float.parseFloat(tokens.get(i++));
                        float y2 = Float.parseFloat(tokens.get(i++));
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 'c') {
                            x1 += cx; y1 += cy; x2 += cx; y2 += cy; x += cx; y += cy;
                        }
                        path.cubicTo(x1, y1, x2, y2, x, y);
                        lastCtrlX = x2; lastCtrlY = y2;
                        cx = x; cy = y;
                        break;
                    }
                    case 'S': case 's': {
                        float x1 = (lastCmd == 'C' || lastCmd == 'c' || lastCmd == 'S' || lastCmd == 's')
                                ? 2 * cx - lastCtrlX : cx;
                        float y1 = (lastCmd == 'C' || lastCmd == 'c' || lastCmd == 'S' || lastCmd == 's')
                                ? 2 * cy - lastCtrlY : cy;
                        float x2 = Float.parseFloat(tokens.get(i++));
                        float y2 = Float.parseFloat(tokens.get(i++));
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 's') { x2 += cx; y2 += cy; x += cx; y += cy; }
                        path.cubicTo(x1, y1, x2, y2, x, y);
                        lastCtrlX = x2; lastCtrlY = y2;
                        cx = x; cy = y;
                        break;
                    }
                    case 'Q': case 'q': {
                        float x1 = Float.parseFloat(tokens.get(i++));
                        float y1 = Float.parseFloat(tokens.get(i++));
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 'q') { x1 += cx; y1 += cy; x += cx; y += cy; }
                        path.quadTo(x1, y1, x, y);
                        lastCtrlX = x1; lastCtrlY = y1;
                        cx = x; cy = y;
                        break;
                    }
                    case 'A': case 'a': {
                        float rx = Float.parseFloat(tokens.get(i++));
                        float ry = Float.parseFloat(tokens.get(i++));
                        float rot = Float.parseFloat(tokens.get(i++));
                        float la = Float.parseFloat(tokens.get(i++));
                        float sw = Float.parseFloat(tokens.get(i++));
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 'a') { x += cx; y += cy; }
                        // Approximate small/simple arc smoothly with line or oval fallback
                        float mx = (cx + x) / 2f;
                        float my = (cy + y) / 2f;
                        RectF oval = new RectF(mx - rx, my - ry, mx + rx, my + ry);
                        if (Math.abs(rx) > 0.01f && Math.abs(ry) > 0.01f && la == 0f && rot == 0f) {
                            double a1 = Math.toDegrees(Math.atan2(cy - my, cx - mx));
                            double a2 = Math.toDegrees(Math.atan2(y - my, x - mx));
                            double sweep = a2 - a1;
                            if (sw > 0f && sweep < 0) sweep += 360;
                            if (sw == 0f && sweep > 0) sweep -= 360;
                            path.arcTo(oval, (float) a1, (float) sweep);
                        } else {
                            path.lineTo(x, y);
                        }
                        cx = x; cy = y;
                        break;
                    }
                    case 'Z': case 'z': {
                        path.close();
                        cx = sx; cy = sy;
                        cmd = 0;
                        break;
                    }
                    default:
                        return path;
                }
                lastCmd = cmd;
            }
            return path;
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<String> tokenizePath(String d) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("[AaCcHhLlMmQqSsTtVvZz]|[-+]?(?:\\d*\\.\\d+|\\d+)(?:[eE][-+]?\\d+)?").matcher(d);
        while (m.find()) out.add(m.group());
        return out;
    }

    private static String parseStringAttr(String xml, String attrName) {
        Matcher m = Pattern.compile("(?:android:)?" + Pattern.quote(attrName) + "\\s*=\\s*\"([^\"]*)\"").matcher(xml);
        return m.find() ? m.group(1) : null;
    }

    private static float parseFloatAttr(String xml, String attrName, float def) {
        String raw = parseStringAttr(xml, attrName);
        if (raw == null) return def;
        String num = raw.replaceAll("[^0-9.+-]", "");
        try {
            return num.isEmpty() ? def : Float.parseFloat(num);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int parseAndroidColor(String raw, int fallback) {
        try {
            if (raw.startsWith("#")) return Color.parseColor(raw);
            return fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String toSvgColor(String androidColor) {
        if (!androidColor.startsWith("#")) return androidColor;
        if (androidColor.length() == 9) { // #AARRGGBB -> #RRGGBB
            return "#" + androidColor.substring(3);
        }
        return androidColor;
    }

    private static String toSvgOpacity(String androidColor, float fillAlpha) {
        float a = fillAlpha;
        if (androidColor.startsWith("#") && androidColor.length() == 9) {
            int alphaByte = Integer.parseInt(androidColor.substring(1, 3), 16);
            a *= (alphaByte / 255f);
        }
        if (a >= 0.999f) return null;
        return String.format(Locale.US, "%.3f", Math.max(0f, Math.min(1f, a)));
    }

    private static String escapeAttr(String s) {
        return s.replace("&", "&amp;").replace("\"", "&quot;");
    }
}
