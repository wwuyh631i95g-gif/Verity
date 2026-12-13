package app.verity.snowfall;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Lightweight transparent physics canvas. It never consumes touch events. */
final class SnowOverlayView extends View {
    private static final int CAP_BINS = 17;
    private static final int MAX_CAPS = 260;
    private final SharedPreferences preferences;
    private final Paint flakePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint capPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final ArrayList<Flake> flakes = new ArrayList<>();
    private final HashMap<String, SnowCap> caps = new HashMap<>();

    private float density;
    private long lastFrame;
    private long lastSettingsRead;
    private long lastSave;
    private float elapsed;
    private int intensity = 1;
    private boolean enabled = true;
    private boolean drifts = true;
    private boolean garland = true;
    private boolean plow;
    private boolean snowman = true;

    SnowOverlayView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        preferences = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        flakePaint.setColor(Color.WHITE);
        capPaint.setColor(0xfff5fbff);
        capPaint.setStyle(Paint.Style.FILL);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        detailPaint.setStyle(Paint.Style.FILL);
        loadCaps();
        readSettings();
        lastFrame = SystemClock.uptimeMillis();
    }

    void refreshSettings() {
        readSettings();
        ensureFlakeCount();
        invalidate();
    }

    void clearCaps() {
        caps.clear();
        preferences.edit().putString("caps_state", "[]").apply();
        invalidate();
    }

    private void readSettings() {
        enabled = preferences.getBoolean("enabled", true);
        intensity = preferences.getInt("intensity", 1);
        drifts = preferences.getBoolean("drifts", true);
        garland = preferences.getBoolean("garland", true);
        plow = preferences.getBoolean("plow", false);
        snowman = preferences.getBoolean("snowman", true);
        lastSettingsRead = SystemClock.uptimeMillis();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        ensureFlakeCount();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = SystemClock.uptimeMillis();
        if (now - lastSettingsRead > 900L) readSettings();
        float dt = Math.max(0.001f, Math.min(0.045f, (now - lastFrame) / 1000f));
        lastFrame = now;
        elapsed += dt;

        if (!enabled || getWidth() <= 0 || getHeight() <= 0) return;

        ensureFlakeCount();
        List<SnowTargetRegistry.Target> targets = SnowTargetRegistry.snapshot();
        float windBase = (float) Math.sin(elapsed * 0.43f) * dp(10f)
                + (float) Math.sin(elapsed * 0.91f) * dp(4f);
        if (intensity == 2) windBase *= 2.2f;
        else if (intensity == 0) windBase *= 0.55f;

        for (Flake flake : flakes) {
            float oldY = flake.y;
            float flutter = (float) Math.sin(elapsed * flake.flutterRate + flake.phase)
                    * dp(flake.flutter);
            flake.vx += ((windBase + flutter - flake.vx) * dt * 0.42f);
            flake.vy += dp(flake.gravity) * dt;
            flake.x += flake.vx * dt;
            flake.y += flake.vy * dt;

            boolean landed = false;
            if (drifts && flake.vy > 0f && !targets.isEmpty()) {
                for (SnowTargetRegistry.Target target : targets) {
                    Rect bounds = target.bounds;
                    if (flake.x < bounds.left - flake.radius
                            || flake.x > bounds.right + flake.radius
                            || oldY > bounds.top + dp(1f)
                            || flake.y + flake.radius < bounds.top - dp(8f)) {
                        continue;
                    }
                    SnowCap cap = capFor(target);
                    float local = (flake.x - bounds.left) / Math.max(1f, bounds.width());
                    float surfaceY = bounds.top - dp(cap.heightAt(local));
                    if (oldY + flake.radius <= surfaceY && flake.y + flake.radius >= surfaceY) {
                        cap.deposit(local, 0.35f + flake.radius / Math.max(1f, density) * 0.14f);
                        landed = true;
                        break;
                    }
                }
            }

            if (landed) {
                resetFlake(flake, true);
            } else {
                if (flake.x < -dp(12f)) flake.x = getWidth() + dp(8f);
                if (flake.x > getWidth() + dp(12f)) flake.x = -dp(8f);
                if (flake.y > getHeight() + dp(6f)) resetFlake(flake, false);
                else drawFlake(canvas, flake);
            }
        }

        if (drifts) drawCaps(canvas, targets);
        if (garland) drawGarland(canvas);
        if (plow) drawSnowPlow(canvas, dt);
        if (snowman) drawSnowman(canvas);

        if (now - lastSave > 25000L) {
            saveCaps();
            lastSave = now;
        }
        postInvalidateDelayed(16L);
    }

    private void ensureFlakeCount() {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        int base = intensity == 0 ? 58 : (intensity == 2 ? 245 : 135);
        int desired = Math.min(280, Math.max(40,
                (int) (base * Math.max(0.75f, getWidth() / dp(390f)))));
        while (flakes.size() < desired) {
            Flake f = new Flake();
            resetFlake(f, false);
            flakes.add(f);
        }
        while (flakes.size() > desired) flakes.remove(flakes.size() - 1);
    }

    private void resetFlake(Flake f, boolean fromTop) {
        f.x = random.nextFloat() * Math.max(1, getWidth());
        f.y = fromTop ? -random.nextFloat() * dp(35f) : random.nextFloat() * Math.max(1, getHeight());
        f.radius = dp(0.7f + random.nextFloat() * (intensity == 2 ? 2.0f : 1.5f));
        f.vx = (random.nextFloat() - 0.5f) * dp(12f);
        f.vy = dp(12f + random.nextFloat() * (intensity == 2 ? 33f : 23f));
        f.gravity = 3.5f + random.nextFloat() * 6.0f;
        f.flutter = 3f + random.nextFloat() * 9f;
        f.flutterRate = 0.5f + random.nextFloat() * 1.8f;
        f.phase = random.nextFloat() * 6.28f;
        f.alpha = 145 + random.nextInt(111);
    }

    private void drawFlake(Canvas canvas, Flake f) {
        flakePaint.setAlpha(f.alpha);
        canvas.drawCircle(f.x, f.y, f.radius, flakePaint);
        if (f.radius > dp(1.7f)) {
            linePaint.setColor(0xddefffff);
            linePaint.setStrokeWidth(dp(0.55f));
            linePaint.setAlpha(Math.min(210, f.alpha));
            float r = f.radius * 1.7f;
            canvas.drawLine(f.x - r, f.y, f.x + r, f.y, linePaint);
            canvas.drawLine(f.x, f.y - r, f.x, f.y + r, linePaint);
        }
    }

    private SnowCap capFor(SnowTargetRegistry.Target target) {
        SnowCap cap = caps.get(target.key);
        if (cap == null) {
            cap = new SnowCap();
            caps.put(target.key, cap);
            if (caps.size() > MAX_CAPS) {
                Iterator<Map.Entry<String, SnowCap>> it = caps.entrySet().iterator();
                if (it.hasNext()) { it.next(); it.remove(); }
            }
        }
        cap.lastSeen = elapsed;
        return cap;
    }

    private void drawCaps(Canvas canvas, List<SnowTargetRegistry.Target> targets) {
        for (SnowTargetRegistry.Target target : targets) {
            SnowCap cap = caps.get(target.key);
            if (cap == null || cap.maxHeight() < 0.12f) continue;
            Rect r = target.bounds;
            if (r.width() <= 0 || r.height() <= 0) continue;

            Path path = new Path();
            float left = r.left;
            float right = r.right;
            path.moveTo(left, r.top);
            for (int i = 0; i < CAP_BINS; i++) {
                float x = left + (right - left) * i / (CAP_BINS - 1f);
                float y = r.top - dp(cap.heights[i]);
                path.lineTo(x, y);
            }
            path.lineTo(right, r.top + dp(1.0f));
            path.lineTo(left, r.top + dp(1.0f));
            path.close();
            capPaint.setColor(0xfff4f9ff);
            canvas.drawPath(path, capPaint);

            linePaint.setColor(0xffd9ebf7);
            linePaint.setStrokeWidth(dp(0.8f));
            linePaint.setAlpha(220);
            Path ridge = new Path();
            for (int i = 0; i < CAP_BINS; i++) {
                float x = left + (right - left) * i / (CAP_BINS - 1f);
                float y = r.top - dp(cap.heights[i]);
                if (i == 0) ridge.moveTo(x, y);
                else ridge.lineTo(x, y);
            }
            canvas.drawPath(ridge, linePaint);
            detailPaint.setColor(0xffffffff);
            for (int i = 2; i < CAP_BINS - 1; i += 5) {
                if (cap.heights[i] > 1.3f) {
                    float x = left + (right - left) * i / (CAP_BINS - 1f);
                    canvas.drawCircle(x, r.top - dp(cap.heights[i]) + dp(0.7f),
                            dp(0.7f), detailPaint);
                }
            }
        }
    }

    private void drawGarland(Canvas canvas) {
        float width = getWidth();
        float y = dp(24f);
        Path wire = new Path();
        wire.moveTo(0f, y);
        wire.quadTo(width * 0.5f, y + dp(14f), width, y);
        linePaint.setColor(0x887d879e);
        linePaint.setStrokeWidth(dp(1.1f));
        canvas.drawPath(wire, linePaint);

        int[] colors = new int[] {
                0xffff5964, 0xffffd166, 0xff62e6a7, 0xff63b9ff, 0xffd79cff
        };
        int count = Math.max(8, (int) (width / dp(30f)));
        for (int i = 0; i < count; i++) {
            float x = width * i / Math.max(1f, count - 1f);
            float curve = (float) Math.sin(Math.PI * i / Math.max(1f, count - 1f));
            float bulbY = y + dp(14f) * curve;
            float pulse = 0.68f + 0.32f * (float) Math.sin(elapsed * 2.3f + i * 0.8f);
            detailPaint.setColor(colors[i % colors.length]);
            detailPaint.setAlpha((int) (210 * pulse));
            canvas.drawCircle(x, bulbY, dp(2.2f), detailPaint);
            detailPaint.setColor(0x99ffffff);
            detailPaint.setAlpha((int) (100 * pulse));
            canvas.drawCircle(x - dp(0.6f), bulbY - dp(0.6f), dp(0.65f), detailPaint);
        }
    }

    private void drawSnowPlow(Canvas canvas, float dt) {
        float cycle = (elapsed % 24f) / 24f;
        float x = cycle * (getWidth() + dp(110f)) - dp(55f);
        float y = getHeight() - dp(72f);
        bodyPaint.setColor(0xff24354b);
        RectF body = new RectF(x, y, x + dp(44f), y + dp(19f));
        canvas.drawRoundRect(body, dp(5f), dp(5f), bodyPaint);
        bodyPaint.setColor(0xff8fd1ee);
        canvas.drawRoundRect(new RectF(x + dp(24f), y - dp(8f), x + dp(39f), y + dp(6f)),
                dp(3f), dp(3f), bodyPaint);
        bodyPaint.setColor(0xffdcecf4);
        Path blade = new Path();
        blade.moveTo(x + dp(42f), y + dp(8f));
        blade.lineTo(x + dp(57f), y + dp(17f));
        blade.lineTo(x + dp(42f), y + dp(17f));
        blade.close();
        canvas.drawPath(blade, bodyPaint);
        bodyPaint.setColor(0xff111827);
        canvas.drawCircle(x + dp(10f), y + dp(19f), dp(4f), bodyPaint);
        canvas.drawCircle(x + dp(34f), y + dp(19f), dp(4f), bodyPaint);
        bodyPaint.setColor(0xffffe08a);
        canvas.drawCircle(x + dp(4f), y + dp(6f), dp(2f), bodyPaint);

        for (SnowTargetRegistry.Target target : SnowTargetRegistry.snapshot()) {
            if (target.bounds.bottom < getHeight() * 0.70f) continue;
            float center = target.bounds.exactCenterX();
            if (Math.abs(center - (x + dp(28f))) < dp(30f)) {
                SnowCap cap = caps.get(target.key);
                if (cap != null) cap.sweep(dt * 6f);
            }
        }
    }

    private void drawSnowman(Canvas canvas) {
        float x = getWidth() - dp(35f);
        float baseY = getHeight() - dp(86f);
        bodyPaint.setColor(0xfff3f8fc);
        canvas.drawCircle(x, baseY, dp(12f), bodyPaint);
        canvas.drawCircle(x, baseY - dp(18f), dp(9f), bodyPaint);
        canvas.drawCircle(x, baseY - dp(31f), dp(6.7f), bodyPaint);
        bodyPaint.setColor(0xff283344);
        canvas.drawCircle(x - dp(2.2f), baseY - dp(32f), dp(0.9f), bodyPaint);
        canvas.drawCircle(x + dp(2.2f), baseY - dp(32f), dp(0.9f), bodyPaint);
        bodyPaint.setColor(0xffffa447);
        Path nose = new Path();
        nose.moveTo(x, baseY - dp(30f));
        nose.lineTo(x + dp(7f), baseY - dp(28f));
        nose.lineTo(x, baseY - dp(27f));
        nose.close();
        canvas.drawPath(nose, bodyPaint);
        bodyPaint.setColor(0xff29384c);
        canvas.drawRoundRect(new RectF(x - dp(8f), baseY - dp(41f),
                x + dp(8f), baseY - dp(39f)), dp(1f), dp(1f), bodyPaint);
        canvas.drawRect(x - dp(5f), baseY - dp(49f), x + dp(5f), baseY - dp(40f), bodyPaint);
        bodyPaint.setColor(0xffd76d68);
        canvas.drawRoundRect(new RectF(x - dp(8f), baseY - dp(23f),
                x + dp(8f), baseY - dp(20f)), dp(2f), dp(2f), bodyPaint);
        bodyPaint.setColor(0xff39485c);
        canvas.drawCircle(x, baseY - dp(17f), dp(1f), bodyPaint);
        canvas.drawCircle(x, baseY - dp(11f), dp(1f), bodyPaint);
    }

    void saveCaps() {
        JSONArray array = new JSONArray();
        try {
            int written = 0;
            for (Map.Entry<String, SnowCap> entry : caps.entrySet()) {
                if (written++ >= MAX_CAPS) break;
                JSONObject object = new JSONObject();
                object.put("key", entry.getKey());
                JSONArray heights = new JSONArray();
                for (float height : entry.getValue().heights) heights.put(height);
                object.put("heights", heights);
                array.put(object);
            }
            preferences.edit().putString("caps_state", array.toString()).apply();
        } catch (JSONException ignored) { }
    }

    private void loadCaps() {
        String stored = preferences.getString("caps_state", "[]");
        try {
            JSONArray array = new JSONArray(stored);
            for (int i = 0; i < array.length() && caps.size() < MAX_CAPS; i++) {
                JSONObject object = array.getJSONObject(i);
                String key = object.optString("key", "");
                JSONArray heights = object.optJSONArray("heights");
                if (key.isEmpty() || heights == null) continue;
                SnowCap cap = new SnowCap();
                for (int j = 0; j < Math.min(CAP_BINS, heights.length()); j++) {
                    cap.heights[j] = Math.max(0f, Math.min(14f, (float) heights.optDouble(j, 0)));
                }
                caps.put(key, cap);
            }
        } catch (JSONException ignored) {
            caps.clear();
        }
    }

    private float dp(float value) {
        return value * density;
    }

    private static final class Flake {
        float x, y, vx, vy, radius, gravity, flutter, flutterRate, phase;
        int alpha;
    }

    private static final class SnowCap {
        final float[] heights = new float[CAP_BINS];
        float lastSeen;

        void deposit(float fraction, float amount) {
            int center = Math.max(0, Math.min(CAP_BINS - 1,
                    Math.round(fraction * (CAP_BINS - 1))));
            for (int i = 0; i < CAP_BINS; i++) {
                int distance = Math.abs(i - center);
                if (distance == 0) heights[i] += amount;
                else if (distance == 1) heights[i] += amount * 0.48f;
                else if (distance == 2) heights[i] += amount * 0.18f;
                heights[i] = Math.min(14f, heights[i]);
            }
        }

        float heightAt(float fraction) {
            float position = Math.max(0f, Math.min(1f, fraction)) * (CAP_BINS - 1);
            int index = (int) position;
            int next = Math.min(CAP_BINS - 1, index + 1);
            float blend = position - index;
            return heights[index] * (1f - blend) + heights[next] * blend;
        }

        float maxHeight() {
            float max = 0f;
            for (float h : heights) max = Math.max(max, h);
            return max;
        }

        void sweep(float amount) {
            for (int i = 0; i < heights.length; i++) heights[i] = Math.max(0f, heights[i] - amount);
        }
    }
}
