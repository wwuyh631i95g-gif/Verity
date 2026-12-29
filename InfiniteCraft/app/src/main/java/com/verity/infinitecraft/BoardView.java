package com.verity.infinitecraft;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

public class BoardView extends View {
    private final MainActivity host;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean worldMode = false;
    private long selectedId = -1;
    private CraftNode dragging;
    private float downX, downY, offsetX, offsetY;
    private boolean moved = false;
    private final float density;

    public BoardView(Context context, MainActivity host) {
        super(context);
        this.host = host;
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setWorldMode(boolean enabled) {
        worldMode = enabled;
        invalidate();
    }

    public void setSelected(long id) {
        selectedId = id;
        invalidate();
    }

    private float dp(float value) { return value * density; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.rgb(17, 26, 37), Color.rgb(13, 19, 30), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        paint.setColor(Color.argb(24, 136, 176, 211));
        paint.setStrokeWidth(dp(1));
        float step = dp(34);
        for (float x = 0; x < w; x += step) canvas.drawLine(x, 0, x, h, paint);
        for (float y = 0; y < h; y += step) canvas.drawLine(0, y, w, y, paint);

        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(dp(10));
        paint.setColor(Color.argb(145, 169, 190, 211));
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(worldMode ? "ЖИВОЙ МИР · 2D" : "ПОЛЕ СОЕДИНЕНИЙ",
                dp(14), dp(20), paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(Color.argb(105, 169, 190, 211));
        canvas.drawText(worldMode ? "ПЕРЕТАСКИВАЙ ОБЪЕКТЫ" : "СОЕДИНИ ДВА СЛОВА",
                w - dp(14), dp(20), paint);
        paint.setTextAlign(Paint.Align.LEFT);

        for (CraftNode node : host.nodes) {
            CraftItem item = host.inventory.get(node.itemName);
            if (item == null) continue;
            float cx = node.x * w;
            float cy = node.y * h;
            boolean selected = node.id == selectedId;
            if (worldMode) drawWorldNode(canvas, item, cx, cy, selected);
            else drawWordNode(canvas, item, cx, cy, selected);
        }
    }

    private void drawWordNode(Canvas canvas, CraftItem item, float cx, float cy, boolean selected) {
        float width = dp(120);
        float height = dp(64);
        RectF rect = new RectF(cx - width / 2, cy - height / 2,
                cx + width / 2, cy + height / 2);
        paint.setColor(Color.argb(90, 2, 8, 15));
        canvas.drawRoundRect(new RectF(rect.left + dp(2), rect.top + dp(4),
                rect.right + dp(2), rect.bottom + dp(4)), dp(17), dp(17), paint);
        paint.setColor(Color.argb(236, 28, 41, 56));
        canvas.drawRoundRect(rect, dp(17), dp(17), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(selected ? 2.5f : 1.2f));
        paint.setColor(selected ? Color.WHITE : item.color);
        canvas.drawRoundRect(rect, dp(17), dp(17), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(item.color);
        canvas.drawCircle(cx - width / 2 + dp(15), cy, dp(4), paint);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        paint.setTextSize(dp(14));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.rgb(239, 245, 251));
        String title = item.name;
        if (title.length() > 15) title = title.substring(0, 14) + "…";
        canvas.drawText(title, cx + dp(5), cy + dp(5), paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawWorldNode(Canvas canvas, CraftItem item, float cx, float cy, boolean selected) {
        float size = dp(86);
        paint.setColor(Color.argb(40, Color.red(item.color), Color.green(item.color), Color.blue(item.color)));
        canvas.drawCircle(cx, cy, size * 0.58f, paint);
        if (BuildConfig.VISUAL_MODE.equals("glyph")) {
            drawGlyphArt(canvas, item, cx, cy - dp(7), size);
        } else {
            drawVectorArt(canvas, item, cx, cy - dp(8), size);
        }

        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        paint.setTextSize(dp(12));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.argb(235, 238, 245, 252));
        paint.setShadowLayer(dp(4), 0, dp(2), Color.BLACK);
        String label = item.name.length() > 18 ? item.name.substring(0, 17) + "…" : item.name;
        canvas.drawText(label, cx, cy + dp(54), paint);
        paint.clearShadowLayer();
        if (selected) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(Color.WHITE);
            canvas.drawCircle(cx, cy, dp(57), paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawGlyphArt(Canvas canvas, CraftItem item, float cx, float cy, float size) {
        if (item.glyphFrames.isEmpty()) return;
        int frameIndex = BuildConfig.MOTION_ENABLED
                ? (int) ((System.currentTimeMillis() / 360L) % item.glyphFrames.size()) : 0;
        String art = item.glyphFrames.get(frameIndex);
        String[] lines = art.split("\\n", -1);
        int max = 1;
        for (String line : lines) max = Math.max(max, line.length());
        float cell = Math.min(dp(10), size / Math.max(8, max + 1));
        paint.setTypeface(Typeface.create("monospace", Typeface.BOLD));
        paint.setTextSize(cell * 0.92f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(item.color);
        float lineHeight = cell * 1.08f;
        float startY = cy - ((lines.length - 1) * lineHeight) / 2f + cell * 0.34f;
        for (int i = 0; i < lines.length; i++) {
            canvas.drawText(lines[i], cx, startY + i * lineHeight, paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawVectorArt(Canvas canvas, CraftItem item, float cx, float cy, float size) {
        if (!item.vectorFrames.isEmpty()) {
            int frame = BuildConfig.MOTION_ENABLED
                    ? (int) ((System.currentTimeMillis() / 360L) % item.vectorFrames.size()) : 0;
            drawVectorCommands(canvas, item.vectorFrames.get(frame), cx, cy, size);
        } else {
            drawFallbackVector(canvas, item.name, cx, cy, size,
                    BuildConfig.MOTION_ENABLED ? (int) (System.currentTimeMillis() / 360L) : 0);
        }
    }

    private void drawVectorCommands(Canvas canvas, JSONArray commands, float cx, float cy, float size) {
        if (commands == null) return;
        canvas.save();
        canvas.translate(cx - size / 2f, cy - size / 2f);
        canvas.scale(size / 100f, size / 100f);
        for (int i = 0; i < commands.length() && i < 80; i++) {
            JSONObject command = commands.optJSONObject(i);
            if (command == null) continue;
            String type = command.optString("type", "");
            int color;
            try { color = Color.parseColor(command.optString("color", "#7DBBD7")); }
            catch (Exception ignored) { color = Color.rgb(125, 187, 215); }
            paint.setColor(color);
            paint.setStrokeWidth((float) command.optDouble("strokeWidth", 3.2));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle("line".equals(type) ? Paint.Style.STROKE : Paint.Style.FILL);

            if ("circle".equals(type)) {
                canvas.drawCircle((float) command.optDouble("x", 50),
                        (float) command.optDouble("y", 50),
                        (float) command.optDouble("r", 10), paint);
            } else if ("ellipse".equals(type)) {
                float x = (float) command.optDouble("x", 25);
                float y = (float) command.optDouble("y", 25);
                float ww = (float) command.optDouble("w", 50);
                float hh = (float) command.optDouble("h", 50);
                canvas.drawOval(x, y, x + ww, y + hh, paint);
            } else if ("rect".equals(type)) {
                float x = (float) command.optDouble("x", 25);
                float y = (float) command.optDouble("y", 25);
                float ww = (float) command.optDouble("w", 50);
                float hh = (float) command.optDouble("h", 50);
                canvas.drawRoundRect(x, y, x + ww, y + hh, 5, 5, paint);
            } else if ("line".equals(type)) {
                canvas.drawLine((float) command.optDouble("x1", 10),
                        (float) command.optDouble("y1", 10),
                        (float) command.optDouble("x2", 90),
                        (float) command.optDouble("y2", 90), paint);
            } else if ("polygon".equals(type)) {
                JSONArray points = command.optJSONArray("points");
                if (points != null && points.length() >= 3) {
                    Path path = new Path();
                    for (int p = 0; p < points.length(); p++) {
                        JSONArray point = points.optJSONArray(p);
                        if (point == null || point.length() < 2) continue;
                        float x = (float) point.optDouble(0, 0);
                        float y = (float) point.optDouble(1, 0);
                        if (p == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                    path.close();
                    canvas.drawPath(path, paint);
                }
            }
        }
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    private void drawFallbackVector(Canvas canvas, String name, float cx, float cy, float size, int frame) {
        String n = name == null ? "" : name.toLowerCase();
        canvas.save();
        canvas.translate(cx - size / 2f, cy - size / 2f);
        canvas.scale(size / 100f, size / 100f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        if (n.contains("вода") || n.contains("море") || n.contains("океан")) {
            p.setColor(Color.rgb(50, 165, 217));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7);
            for (int k = 0; k < 3; k++) {
                float y = 38 + k * 18 + ((frame % 2) * 2);
                Path wave = new Path();
                wave.moveTo(8, y); wave.cubicTo(25, y - 10, 35, y + 10, 52, y);
                wave.cubicTo(68, y - 10, 80, y + 10, 94, y);
                canvas.drawPath(wave, p);
            }
        } else if (n.contains("огонь") || n.contains("плам") || n.contains("лава")) {
            Path flame = new Path();
            flame.moveTo(50, 7); flame.cubicTo(58, 25, 82, 30, 78, 57);
            flame.cubicTo(75, 86, 56, 95, 37, 87); flame.cubicTo(8, 75, 24, 45, 37, 34);
            flame.cubicTo(37, 52, 48, 57, 48, 57); flame.cubicTo(53, 38, 42, 26, 50, 7);
            p.setColor(n.contains("лава") ? Color.rgb(242, 89, 46) : Color.rgb(255, 139, 54));
            p.setStyle(Paint.Style.FILL); canvas.drawPath(flame, p);
            Path inner = new Path(); inner.moveTo(53, 43); inner.cubicTo(70, 61, 61, 84, 48, 84);
            inner.cubicTo(35, 83, 34, 69, 43, 58); inner.cubicTo(46, 54, 51, 49, 53, 43);
            p.setColor(Color.rgb(255, 218, 112)); canvas.drawPath(inner, p);
        } else if (n.contains("вулкан")) {
            p.setColor(Color.rgb(104, 88, 82)); p.setStyle(Paint.Style.FILL);
            Path mountain = new Path(); mountain.moveTo(7, 91); mountain.lineTo(39, 20);
            mountain.lineTo(60, 20); mountain.lineTo(93, 91); mountain.close();
            canvas.drawPath(mountain, p);
            p.setColor(Color.rgb(239, 84, 45)); canvas.drawOval(38, 18, 62, 29, p);
            p.setColor(Color.rgb(255, 157, 64)); canvas.drawCircle(49, 6 + (frame % 2) * 3, 10, p);
            canvas.drawCircle(64, 2 + (frame % 2) * 3, 7, p);
            p.setColor(Color.rgb(255, 202, 92)); canvas.drawLine(52, 33, 63, 68, p);
        } else if (n.contains("рыб")) {
            p.setColor(Color.rgb(86, 183, 197)); p.setStyle(Paint.Style.FILL);
            canvas.drawOval(18, 30, 79, 73, p);
            Path tail = new Path(); tail.moveTo(75, 51); tail.lineTo(97, 34); tail.lineTo(97, 69); tail.close();
            canvas.drawPath(tail, p);
            p.setColor(Color.WHITE); canvas.drawCircle(31, 44, 5, p);
            p.setColor(Color.rgb(20, 36, 48)); canvas.drawCircle(32, 44, 2.4f, p);
            p.setColor(Color.argb(150, 255, 255, 255)); p.setStrokeWidth(2);
            canvas.drawLine(40, 35, 58, 50, p);
        } else if (n.contains("водопад")) {
            p.setColor(Color.rgb(103, 113, 126)); p.setStyle(Paint.Style.FILL);
            canvas.drawRect(5, 5, 30, 93, p); canvas.drawRect(70, 5, 95, 93, p);
            p.setColor(Color.rgb(78, 185, 225));
            canvas.drawRoundRect(31, 15, 69, 91, 13, 13, p);
            p.setColor(Color.rgb(178, 232, 247)); p.setStrokeWidth(4); p.setStyle(Paint.Style.STROKE);
            for (int x = 40; x <= 62; x += 11) {
                canvas.drawLine(x, 20 + frame % 2 * 4, x, 80, p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(Color.rgb(60, 145, 186));
            canvas.drawOval(19, 78, 82, 98, p);
        } else if (n.contains("дерев") || n.contains("растен") || n.contains("лист")) {
            p.setColor(Color.rgb(117, 80, 52)); p.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(43, 52, 58, 96, 5, 5, p);
            p.setColor(Color.rgb(75, 170, 104));
            canvas.drawCircle(50, 32, 25, p); canvas.drawCircle(31, 45, 17, p); canvas.drawCircle(69, 45, 17, p);
            p.setColor(Color.rgb(145, 214, 126)); canvas.drawCircle(42, 23, 8, p);
        } else if (n.contains("кам") || n.contains("скал") || n.contains("гальк")) {
            p.setColor(Color.rgb(137, 151, 164)); p.setStyle(Paint.Style.FILL);
            Path rock = new Path(); rock.moveTo(10, 81); rock.lineTo(20, 38); rock.lineTo(47, 19);
            rock.lineTo(76, 33); rock.lineTo(91, 76); rock.lineTo(72, 91); rock.close();
            canvas.drawPath(rock, p);
            p.setColor(Color.rgb(190, 202, 211)); p.setStrokeWidth(4); p.setStyle(Paint.Style.STROKE);
            canvas.drawLine(23, 43, 46, 26, p);
        } else if (n.contains("облак") || n.contains("туман") || n.contains("пар")) {
            p.setColor(Color.rgb(173, 202, 216)); p.setStyle(Paint.Style.FILL);
            canvas.drawCircle(32, 52, 19, p); canvas.drawCircle(51, 38, 25, p);
            canvas.drawCircle(73, 52, 18, p); canvas.drawRoundRect(20, 48, 84, 72, 12, 12, p);
            p.setColor(Color.argb(100, 255, 255, 255)); canvas.drawCircle(43, 35, 7, p);
        } else if (n.contains("дожд")) {
            p.setColor(Color.rgb(163, 193, 212)); p.setStyle(Paint.Style.FILL);
            canvas.drawCircle(35, 32, 18, p); canvas.drawCircle(55, 24, 22, p); canvas.drawCircle(74, 36, 17, p);
            canvas.drawRoundRect(22, 32, 87, 52, 10, 10, p);
            p.setColor(Color.rgb(74, 169, 224)); p.setStrokeWidth(5); p.setStyle(Paint.Style.STROKE);
            for (int x = 32; x <= 70; x += 19) canvas.drawLine(x, 60, x - 5, 77, p);
        } else {
            p.setColor(Color.argb(225, Color.red(host.itemColor(name)), Color.green(host.itemColor(name)),
                    Color.blue(host.itemColor(name))));
            p.setStyle(Paint.Style.FILL);
            canvas.drawCircle(50, 50, 31, p);
            p.setColor(Color.argb(180, 255, 255, 255));
            canvas.drawCircle(39, 39, 9, p);
            p.setColor(Color.argb(130, 255, 255, 255));
            canvas.drawCircle(62, 62, 5, p);
        }
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                dragging = findNode(downX, downY);
                moved = false;
                if (dragging != null) {
                    offsetX = downX - dragging.x * w;
                    offsetY = downY - dragging.y * h;
                    selectedId = dragging.id;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging != null) {
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (Math.abs(dx) + Math.abs(dy) > dp(9)) moved = true;
                    if (moved) {
                        dragging.x = clamp((event.getX() - offsetX) / w);
                        dragging.y = clamp((event.getY() - offsetY) / h);
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging != null) {
                    CraftNode finished = dragging;
                    dragging = null;
                    if (moved) {
                        CraftNode overlap = findOverlapping(finished);
                        if (overlap != null) host.combineNodes(finished, overlap);
                        else host.onNodeMoved();
                    } else {
                        host.onNodeTapped(finished);
                    }
                } else {
                    host.onEmptyBoardTap(clamp(event.getX() / w), clamp(event.getY() / h));
                }
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = null;
                moved = false;
                return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private CraftNode findNode(float x, float y) {
        float radius = dp(worldMode ? 58 : 70);
        for (int i = host.nodes.size() - 1; i >= 0; i--) {
            CraftNode node = host.nodes.get(i);
            float dx = x - node.x * getWidth();
            float dy = y - node.y * getHeight();
            if (dx * dx + dy * dy <= radius * radius) return node;
        }
        return null;
    }

    private CraftNode findOverlapping(CraftNode source) {
        float radius = dp(worldMode ? 105 : 120);
        for (int i = host.nodes.size() - 1; i >= 0; i--) {
            CraftNode node = host.nodes.get(i);
            if (node.id == source.id) continue;
            float dx = (source.x - node.x) * getWidth();
            float dy = (source.y - node.y) * getHeight();
            if (dx * dx + dy * dy < radius * radius) return node;
        }
        return null;
    }

    private float clamp(float value) { return Math.max(0.08f, Math.min(0.92f, value)); }
}