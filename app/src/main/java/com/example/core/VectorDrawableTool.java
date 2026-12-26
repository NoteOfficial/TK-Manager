package com.example.core;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java / Android Canvas utility to convert Android VectorDrawable XML (<vector>)
 * into accurate SVG text, preview Bitmap, or exported PNG file.
 * Supports nested <group> transforms, exact SVG elliptical arc endpoint-to-center math,
 * fillType (nonZero/evenOdd), strokeLineCap, strokeLineJoin, and alpha attributes.
 */
public final class VectorDrawableTool {

    public static final class GroupTransform {
        public final float rotation;
        public final float pivotX;
        public final float pivotY;
        public final float scaleX;
        public final float scaleY;
        public final float translateX;
        public final float translateY;

        public GroupTransform(float rotation, float pivotX, float pivotY,
                              float scaleX, float scaleY, float translateX, float translateY) {
            this.rotation = rotation;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.translateX = translateX;
            this.translateY = translateY;
        }

        public Matrix toMatrix() {
            Matrix m = new Matrix();
            m.preTranslate(translateX + pivotX, translateY + pivotY);
            m.preRotate(rotation);
            m.preScale(scaleX, scaleY);
            m.preTranslate(-pivotX, -pivotY);
            return m;
        }

        public String toSvgTransform() {
            StringBuilder sb = new StringBuilder();
            if (translateX != 0f || translateY != 0f) {
                sb.append(String.format(Locale.US, "translate(%.3f %.3f) ", translateX, translateY));
            }
            if (pivotX != 0f || pivotY != 0f) {
                sb.append(String.format(Locale.US, "translate(%.3f %.3f) ", pivotX, pivotY));
            }
            if (rotation != 0f) {
                sb.append(String.format(Locale.US, "rotate(%.3f) ", rotation));
            }
            if (scaleX != 1f || scaleY != 1f) {
                sb.append(String.format(Locale.US, "scale(%.3f %.3f) ", scaleX, scaleY));
            }
            if (pivotX != 0f || pivotY != 0f) {
                sb.append(String.format(Locale.US, "translate(%.3f %.3f)", -pivotX, -pivotY));
            }
            return sb.toString().trim();
        }
    }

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
        public final float strokeAlpha;
        public final String fillType;
        public final String strokeLineCap;
        public final String strokeLineJoin;
        public final List<GroupTransform> groupChain;

        public VectorPathItem(String pathData, String fillColor, String strokeColor,
                              float strokeWidth, float fillAlpha, float strokeAlpha,
                              String fillType, String strokeLineCap, String strokeLineJoin,
                              List<GroupTransform> groupChain) {
            this.pathData = pathData;
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            this.strokeWidth = strokeWidth;
            this.fillAlpha = fillAlpha;
            this.strokeAlpha = strokeAlpha;
            this.fillType = fillType;
            this.strokeLineCap = strokeLineCap;
            this.strokeLineJoin = strokeLineJoin;
            this.groupChain = groupChain;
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
            Deque<GroupTransform> groupStack = new ArrayDeque<>();
            Matcher m = Pattern.compile("<(group|path|/group)\\b[^>]*?>", Pattern.DOTALL).matcher(xml);
            while (m.find()) {
                String tag = m.group();
                String kind = m.group(1);
                if ("group".equals(kind)) {
                    GroupTransform gt = new GroupTransform(
                            parseFloatAttr(tag, "rotation", 0f),
                            parseFloatAttr(tag, "pivotX", 0f),
                            parseFloatAttr(tag, "pivotY", 0f),
                            parseFloatAttr(tag, "scaleX", 1f),
                            parseFloatAttr(tag, "scaleY", 1f),
                            parseFloatAttr(tag, "translateX", 0f),
                            parseFloatAttr(tag, "translateY", 0f)
                    );
                    if (!tag.trim().endsWith("/>")) {
                        groupStack.addLast(gt);
                    }
                } else if ("/group".equals(kind)) {
                    if (!groupStack.isEmpty()) groupStack.removeLast();
                } else if ("path".equals(kind)) {
                    String d = parseStringAttr(tag, "pathData");
                    if (d == null || d.trim().isEmpty()) continue;
                    String fill = parseStringAttr(tag, "fillColor");
                    String stroke = parseStringAttr(tag, "strokeColor");
                    float sw = parseFloatAttr(tag, "strokeWidth", 0f);
                    float alpha = parseFloatAttr(tag, "fillAlpha", 1f);
                    float sAlpha = parseFloatAttr(tag, "strokeAlpha", 1f);
                    String fillType = parseStringAttr(tag, "fillType");
                    String cap = parseStringAttr(tag, "strokeLineCap");
                    String join = parseStringAttr(tag, "strokeLineJoin");
                    paths.add(new VectorPathItem(
                            d.trim(), fill, stroke, sw, alpha, sAlpha,
                            fillType, cap, join, new ArrayList<>(groupStack)
                    ));
                }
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
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %.3f %.3f\">\n",
                model.widthPx, model.heightPx, model.viewportWidth, model.viewportHeight));
        for (VectorPathItem p : model.paths) {
            int openGroups = 0;
            for (GroupTransform gt : p.groupChain) {
                String tf = gt.toSvgTransform();
                if (!tf.isEmpty()) {
                    sb.append("  <g transform=\"").append(tf).append("\">\n");
                    openGroups++;
                }
            }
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
            if (p.fillType != null && p.fillType.equalsIgnoreCase("evenOdd")) {
                sb.append(" fill-rule=\"evenodd\"");
            }
            if (p.strokeColor != null && !p.strokeColor.isEmpty() && !p.strokeColor.startsWith("@")) {
                sb.append(" stroke=\"").append(toSvgColor(p.strokeColor)).append("\"");
                String sop = toSvgOpacity(p.strokeColor, p.strokeAlpha);
                if (sop != null) sb.append(" stroke-opacity=\"").append(sop).append("\"");
                if (p.strokeWidth > 0f) {
                    sb.append(String.format(Locale.US, " stroke-width=\"%.3f\"", p.strokeWidth));
                }
                if (p.strokeLineCap != null && !p.strokeLineCap.isEmpty()) {
                    sb.append(" stroke-linecap=\"").append(escapeAttr(p.strokeLineCap.toLowerCase(Locale.US))).append("\"");
                }
                if (p.strokeLineJoin != null && !p.strokeLineJoin.isEmpty()) {
                    sb.append(" stroke-linejoin=\"").append(escapeAttr(p.strokeLineJoin.toLowerCase(Locale.US))).append("\"");
                }
            }
            sb.append(" />\n");
            for (int i = 0; i < openGroups; i++) {
                sb.append("  </g>\n");
            }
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
            if (item.fillType != null && item.fillType.equalsIgnoreCase("evenOdd")) {
                path.setFillType(Path.FillType.EVEN_ODD);
            }
            canvas.save();
            for (GroupTransform gt : item.groupChain) {
                canvas.concat(gt.toMatrix());
            }
            if (item.fillColor != null && !item.fillColor.isEmpty()) {
                int c = parseAndroidColor(item.fillColor, Color.parseColor("#888888"));
                int a = (int) (Color.alpha(c) * Math.max(0f, Math.min(1f, item.fillAlpha)));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((a << 24) | (c & 0x00FFFFFF));
                canvas.drawPath(path, paint);
            }
            if (item.strokeColor != null && !item.strokeColor.isEmpty() && item.strokeWidth > 0f) {
                int sc = parseAndroidColor(item.strokeColor, Color.parseColor("#888888"));
                int sa = (int) (Color.alpha(sc) * Math.max(0f, Math.min(1f, item.strokeAlpha)));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(item.strokeWidth);
                paint.setStrokeCap(parseCap(item.strokeLineCap));
                paint.setStrokeJoin(parseJoin(item.strokeLineJoin));
                paint.setColor((sa << 24) | (sc & 0x00FFFFFF));
                canvas.drawPath(path, paint);
            }
            canvas.restore();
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
                    case 'T': case 't': {
                        float x1 = (lastCmd == 'Q' || lastCmd == 'q' || lastCmd == 'T' || lastCmd == 't')
                                ? 2 * cx - lastCtrlX : cx;
                        float y1 = (lastCmd == 'Q' || lastCmd == 'q' || lastCmd == 'T' || lastCmd == 't')
                                ? 2 * cy - lastCtrlY : cy;
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 't') { x += cx; y += cy; }
                        path.quadTo(x1, y1, x, y);
                        lastCtrlX = x1; lastCtrlY = y1;
                        cx = x; cy = y;
                        break;
                    }
                    case 'A': case 'a': {
                        float rx = Float.parseFloat(tokens.get(i++));
                        float ry = Float.parseFloat(tokens.get(i++));
                        float xAxisRot = Float.parseFloat(tokens.get(i++));
                        boolean largeArc = Float.parseFloat(tokens.get(i++)) != 0f;
                        boolean sweep = Float.parseFloat(tokens.get(i++)) != 0f;
                        float x = Float.parseFloat(tokens.get(i++));
                        float y = Float.parseFloat(tokens.get(i++));
                        if (cmd == 'a') { x += cx; y += cy; }
                        drawSvgArc(path, cx, cy, x, y, Math.abs(rx), Math.abs(ry), xAxisRot, largeArc, sweep);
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

    /**
     * Proper SVG elliptical arc endpoint-to-center parameterization (W3C SVG 1.1 Appendix F.6)
     * approximated with exact cubic Bezier segments so rotated/large arcs align precisely.
     */
    private static void drawSvgArc(Path p, double x0, double y0, double x1, double y1,
                                   double a, double b, double thetaDeg, boolean isMoreThanHalf, boolean isPositiveArc) {
        double thetaD = Math.toRadians(thetaDeg);
        double cosTheta = Math.cos(thetaD);
        double sinTheta = Math.sin(thetaD);
        double x0p = (x0 * cosTheta + y0 * sinTheta) / Math.max(a, 1e-6);
        double y0p = (-x0 * sinTheta + y0 * cosTheta) / Math.max(b, 1e-6);
        double x1p = (x1 * cosTheta + y1 * sinTheta) / Math.max(a, 1e-6);
        double y1p = (-x1 * sinTheta + y1 * cosTheta) / Math.max(b, 1e-6);

        double dx = x0p - x1p;
        double dy = y0p - y1p;
        double xm = (x0p + x1p) / 2.0;
        double ym = (y0p + y1p) / 2.0;
        double dsq = dx * dx + dy * dy;
        if (dsq == 0.0 || a == 0.0 || b == 0.0) {
            p.lineTo((float) x1, (float) y1);
            return;
        }
        double disc = 1.0 / dsq - 1.0 / 4.0;
        if (disc < 0.0) {
            float adjust = (float) (Math.sqrt(dsq) / 1.99999);
            drawSvgArc(p, x0, y0, x1, y1, a * adjust, b * adjust, thetaDeg, isMoreThanHalf, isPositiveArc);
            return;
        }
        double s = Math.sqrt(disc);
        double sdx = s * dx;
        double sdy = s * dy;
        double cx, cy;
        if (isMoreThanHalf == isPositiveArc) {
            cx = xm - sdy;
            cy = ym + sdx;
        } else {
            cx = xm + sdy;
            cy = ym - sdx;
        }
        double eta0 = Math.atan2(y0p - cy, x0p - cx);
        double eta1 = Math.atan2(y1p - cy, x1p - cx);
        double sweep = eta1 - eta0;
        if (isPositiveArc != (sweep >= 0)) {
            if (sweep > 0) sweep -= Math.PI * 2;
            else sweep += Math.PI * 2;
        }
        cx *= a;
        cy *= b;
        double tcx = cx;
        cx = cx * cosTheta - cy * sinTheta;
        cy = tcx * sinTheta + cy * cosTheta;

        int numSegments = Math.max(1, (int) Math.ceil(Math.abs(sweep * 4.0 / Math.PI)));
        double angleIncrement = sweep / numSegments;
        double eta = eta0;
        double curX = x0;
        double curY = y0;
        double cosT = Math.cos(thetaD);
        double sinT = Math.sin(thetaD);
        double aCosTheta = a * cosT;
        double aSinTheta = a * sinT;
        double bSinTheta = -b * sinT;
        double bCosTheta = b * cosT;
        double dotX = -a * Math.sin(eta);
        double dotY = b * Math.cos(eta);
        double dx1 = aCosTheta * dotX + bSinTheta * dotY;
        double dy1 = aSinTheta * dotX + bCosTheta * dotY;

        for (int i = 0; i < numSegments; i++) {
            double eta2 = eta + angleIncrement;
            double sinEta2 = Math.sin(eta2);
            double cosEta2 = Math.cos(eta2);
            double e2x = cx + aCosTheta * cosEta2 + bSinTheta * sinEta2;
            double e2y = cy + aSinTheta * cosEta2 + bCosTheta * sinEta2;
            double ep2x = -aCosTheta * sinEta2 + bSinTheta * cosEta2;
            double ep2y = -aSinTheta * sinEta2 + bCosTheta * cosEta2;
            double tanDiff2 = Math.tan((eta2 - eta) / 2.0);
            double alpha = Math.sin(eta2 - eta) * (Math.sqrt(4.0 + 3.0 * tanDiff2 * tanDiff2) - 1.0) / 3.0;
            double q1x = curX + alpha * dx1;
            double q1y = curY + alpha * dy1;
            double q2x = e2x - alpha * ep2x;
            double q2y = e2y - alpha * ep2y;
            p.cubicTo((float) q1x, (float) q1y, (float) q2x, (float) q2y, (float) e2x, (float) e2y);
            eta = eta2;
            curX = e2x;
            curY = e2y;
            dx1 = ep2x;
            dy1 = ep2y;
        }
    }

    private static Paint.Cap parseCap(String cap) {
        if ("round".equalsIgnoreCase(cap)) return Paint.Cap.ROUND;
        if ("square".equalsIgnoreCase(cap)) return Paint.Cap.SQUARE;
        return Paint.Cap.BUTT;
    }

    private static Paint.Join parseJoin(String join) {
        if ("round".equalsIgnoreCase(join)) return Paint.Join.ROUND;
        if ("bevel".equalsIgnoreCase(join)) return Paint.Join.BEVEL;
        return Paint.Join.MITER;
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
        if (androidColor.length() == 9) {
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
