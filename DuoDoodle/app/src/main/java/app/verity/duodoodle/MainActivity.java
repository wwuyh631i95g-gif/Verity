package app.verity.duodoodle;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );
        setContentView(new DuoDrawingView());
    }

    private final class DuoDrawingView extends View {
        private final int[] palette = {
                Color.rgb(32, 38, 42),
                Color.rgb(37, 145, 224),
                Color.rgb(235, 83, 145),
                Color.rgb(255, 166, 35)
        };
        private int selectedColor = 0;

        private final List<OwlStamp> owls = new ArrayList<>();
        private final List<FadingStroke> fadingStrokes = new ArrayList<>();
        private final Random random = new Random();

        private Path activePath;
        private RectF activeBounds = new RectF();
        private int activeStrokeColor = Color.BLACK;
        private boolean toolbarTouch;
        private boolean helpTouch;
        private float downX;
        private float downY;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF toolbarRect = new RectF();

        DuoDrawingView() {
            super(MainActivity.this);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            setFocusable(true);
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            final long now = SystemClock.uptimeMillis();
            final float w = getWidth();
            final float h = getHeight();

            canvas.drawColor(Color.WHITE);
            drawHeader(canvas, w);
            drawStamps(canvas, now);
            drawFadingStrokes(canvas, now);

            if (activePath != null) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(activeStrokeColor);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(4.5f));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                canvas.drawPath(activePath, p);
            }

            drawToolbar(canvas, w, h);
        }

        private void drawHeader(Canvas canvas, float w) {
            textPaint.setColor(Color.rgb(38, 48, 42));
            textPaint.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            textPaint.setTextSize(dp(22));
            canvas.drawText("ДУО-РИСОВАЛКА", dp(20), dp(37), textPaint);

            textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            textPaint.setColor(Color.rgb(115, 128, 119));
            textPaint.setTextSize(dp(12.5f));
            canvas.drawText("Рисуй что угодно. Отпусти — появится сова!", dp(21), dp(60), textPaint);

            RectF badge = new RectF(w - dp(92), dp(17), w - dp(16), dp(43));
            Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            badgePaint.setColor(Color.rgb(231, 249, 218));
            canvas.drawRoundRect(badge, dp(14), dp(14), badgePaint);

            textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            textPaint.setTextSize(dp(10));
            textPaint.setColor(Color.rgb(57, 132, 35));
            String label = "ДУО: " + owls.size();
            float labelWidth = textPaint.measureText(label);
            canvas.drawText(label, badge.centerX() - labelWidth / 2f, dp(34), textPaint);

            if (owls.isEmpty() && activePath == null) {
                textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                textPaint.setColor(Color.rgb(194, 205, 194));
                textPaint.setTextSize(dp(14));
                String tip = "Начни рисовать прямо здесь";
                float tw = textPaint.measureText(tip);
                canvas.drawText(tip, (w - tw) / 2f, getHeight() * 0.48f, textPaint);
            }
        }

        private void drawToolbar(Canvas canvas, float w, float h) {
            float left = dp(12);
            float top = h - dp(72);
            float right = w - dp(12);
            float bottom = h - dp(12);
            toolbarRect.set(left, top, right, bottom);

            Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadow.setColor(Color.WHITE);
            shadow.setShadowLayer(dp(5), 0, dp(2), 0x26000000);
            canvas.drawRoundRect(toolbarRect, dp(27), dp(27), shadow);

            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(dp(1));
            border.setColor(Color.rgb(235, 239, 235));
            canvas.drawRoundRect(toolbarRect, dp(27), dp(27), border);

            float cy = toolbarRect.centerY();
            float[] centers = {
                    left + dp(31),
                    left + dp(69),
                    left + dp(107),
                    left + dp(145)
            };

            for (int i = 0; i < centers.length; i++) {
                float cx = centers[i];
                if (selectedColor == i) {
                    Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                    ring.setStyle(Paint.Style.STROKE);
                    ring.setStrokeWidth(dp(2));
                    ring.setColor(Color.rgb(64, 83, 72));
                    canvas.drawCircle(cx, cy, dp(15), ring);
                }
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(palette[i]);
                canvas.drawCircle(cx, cy, dp(10.5f), dot);
                if (i == 3) {
                    Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
                    shine.setColor(0x66FFFFFF);
                    canvas.drawCircle(cx - dp(3), cy - dp(3), dp(3), shine);
                }
            }

            float undoX = left + dp(213);
            Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
            icon.setColor(Color.rgb(86, 103, 91));
            icon.setStyle(Paint.Style.STROKE);
            icon.setStrokeWidth(dp(2));
            icon.setStrokeCap(Paint.Cap.ROUND);
            icon.setStrokeJoin(Paint.Join.ROUND);

            Path undo = new Path();
            undo.moveTo(undoX + dp(8), cy - dp(5));
            undo.cubicTo(undoX - dp(2), cy - dp(13), undoX - dp(13), cy - dp(3), undoX - dp(7), cy + dp(7));
            canvas.drawPath(undo, icon);
            Path arrow = new Path();
            arrow.moveTo(undoX - dp(7), cy + dp(7));
            arrow.lineTo(undoX - dp(8), cy - dp(1));
            arrow.moveTo(undoX - dp(7), cy + dp(7));
            arrow.lineTo(undoX + dp(1), cy + dp(5));
            canvas.drawPath(arrow, icon);

            float clearX = right - dp(34);
            Paint trash = new Paint(Paint.ANTI_ALIAS_FLAG);
            trash.setColor(Color.rgb(217, 83, 83));
            trash.setStyle(Paint.Style.STROKE);
            trash.setStrokeWidth(dp(1.8f));
            trash.setStrokeCap(Paint.Cap.ROUND);
            RectF bin = new RectF(clearX - dp(7), cy - dp(5), clearX + dp(7), cy + dp(9));
            canvas.drawRoundRect(bin, dp(2), dp(2), trash);
            canvas.drawLine(clearX - dp(10), cy - dp(8), clearX + dp(10), cy - dp(8), trash);
            canvas.drawLine(clearX - dp(4), cy - dp(11), clearX + dp(4), cy - dp(11), trash);
            canvas.drawLine(clearX - dp(2), cy - dp(1), clearX - dp(2), cy + dp(5), trash);
            canvas.drawLine(clearX + dp(2), cy - dp(1), clearX + dp(2), cy + dp(5), trash);
        }

        private void drawStamps(Canvas canvas, long now) {
            boolean animating = false;
            for (OwlStamp owl : owls) {
                float p = Math.min(1f, (now - owl.createdAt) / 460f);
                if (p < 1f) animating = true;
                float eased = 1f - (float) Math.pow(1f - p, 3);
                float scale = 0.34f + 0.66f * eased + 0.08f * (float) Math.sin(p * Math.PI);
                int alpha = Math.min(255, Math.max(0, (int) (p * 255f)));
                canvas.save();
                canvas.translate(owl.x, owl.y);
                canvas.rotate(owl.rotation);
                canvas.scale((owl.size / 220f) * scale, (owl.size / 220f) * scale);
                drawOwl(canvas, owl.expression, owl.accentColor, alpha);
                canvas.restore();

                if (p < 0.75f) {
                    drawSparkles(canvas, owl.x, owl.y, owl.size, 1f - p / 0.75f);
                }
            }
            if (animating) postInvalidateDelayed(16);
        }

        private void drawFadingStrokes(Canvas canvas, long now) {
            Iterator<FadingStroke> iterator = fadingStrokes.iterator();
            boolean animating = false;
            while (iterator.hasNext()) {
                FadingStroke stroke = iterator.next();
                float p = (now - stroke.createdAt) / 290f;
                if (p >= 1f) {
                    iterator.remove();
                    continue;
                }
                animating = true;
                Paint pnt = new Paint(Paint.ANTI_ALIAS_FLAG);
                pnt.setColor(stroke.color);
                pnt.setAlpha((int) (255 * (1f - p)));
                pnt.setStyle(Paint.Style.STROKE);
                pnt.setStrokeWidth(dp(4.5f));
                pnt.setStrokeCap(Paint.Cap.ROUND);
                pnt.setStrokeJoin(Paint.Join.ROUND);
                canvas.drawPath(stroke.path, pnt);
            }
            if (animating) postInvalidateDelayed(16);
        }

        private void drawOwl(Canvas canvas, int expression, int accent, int alpha) {
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(5f);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeCap(Paint.Cap.ROUND);

            // Feet
            fill.setColor(withAlpha(Color.rgb(255, 164, 47), alpha));
            canvas.drawRoundRect(-42, 75, -8, 103, 11, 11, fill);
            canvas.drawRoundRect(8, 75, 42, 103, 11, 11, fill);
            stroke.setColor(withAlpha(Color.rgb(115, 76, 43), alpha));
            canvas.drawRoundRect(-42, 75, -8, 103, 11, 11, stroke);
            canvas.drawRoundRect(8, 75, 42, 103, 11, 11, stroke);

            // Wings behind the body
            Path leftWing = new Path();
            leftWing.moveTo(-58, -42);
            leftWing.cubicTo(-102, -28, -105, 38, -66, 66);
            leftWing.cubicTo(-53, 55, -47, 21, -48, -9);
            leftWing.close();
            fill.setColor(withAlpha(Color.rgb(67, 174, 14), alpha));
            canvas.drawPath(leftWing, fill);
            stroke.setColor(withAlpha(Color.rgb(42, 112, 28), alpha));
            canvas.drawPath(leftWing, stroke);

            Path rightWing = new Path();
            rightWing.moveTo(58, -42);
            rightWing.cubicTo(102, -28, 105, 38, 66, 66);
            rightWing.cubicTo(53, 55, 47, 21, 48, -9);
            rightWing.close();
            fill.setColor(withAlpha(Color.rgb(67, 174, 14), alpha));
            canvas.drawPath(rightWing, fill);
            canvas.drawPath(rightWing, stroke);

            // Main owl silhouette with two little ear tufts
            Path body = new Path();
            body.moveTo(-61, -50);
            body.cubicTo(-86, -115, -31, -116, 0, -89);
            body.cubicTo(31, -116, 86, -115, 61, -50);
            body.cubicTo(101, -10, 89, 61, 48, 83);
            body.cubicTo(28, 94, 12, 83, 0, 85);
            body.cubicTo(-12, 83, -28, 94, -48, 83);
            body.cubicTo(-89, 61, -101, -10, -61, -50);
            body.close();
            fill.setColor(withAlpha(Color.rgb(88, 204, 2), alpha));
            canvas.drawPath(body, fill);
            stroke.setColor(withAlpha(Color.rgb(43, 107, 30), alpha));
            stroke.setStrokeWidth(5.5f);
            canvas.drawPath(body, stroke);

            // Pale tummy
            fill.setColor(withAlpha(Color.rgb(239, 255, 221), alpha));
            canvas.drawOval(-48, 21, 48, 82, fill);
            stroke.setStrokeWidth(3.2f);
            stroke.setColor(withAlpha(Color.rgb(111, 171, 74), alpha));
            canvas.drawOval(-48, 21, 48, 82, stroke);

            // A tiny colored bowtie, matching the selected pencil
            Path bow = new Path();
            bow.moveTo(-15, 19);
            bow.lineTo(0, 27);
            bow.lineTo(-15, 35);
            bow.close();
            fill.setColor(withAlpha(accent, alpha));
            canvas.drawPath(bow, fill);
            bow.reset();
            bow.moveTo(15, 19);
            bow.lineTo(0, 27);
            bow.lineTo(15, 35);
            bow.close();
            canvas.drawPath(bow, fill);
            fill.setColor(withAlpha(Color.rgb(255, 255, 255), alpha));
            canvas.drawCircle(0, 27, 4, fill);

            // Eyes
            fill.setColor(withAlpha(Color.WHITE, alpha));
            canvas.drawOval(-57, -52, -7, 9, fill);
            canvas.drawOval(7, -52, 57, 9, fill);
            stroke.setStrokeWidth(4);
            stroke.setColor(withAlpha(Color.rgb(44, 96, 31), alpha));
            canvas.drawOval(-57, -52, -7, 9, stroke);
            canvas.drawOval(7, -52, 57, 9, stroke);

            float pupilY = expression == 1 ? -19 : -23;
            float pupilShift = expression == 2 ? 7 : 0;
            fill.setColor(withAlpha(Color.rgb(42, 114, 35), alpha));
            canvas.drawOval(-40 + pupilShift, pupilY - 16, -22 + pupilShift, pupilY + 13, fill);
            canvas.drawOval(22 + pupilShift, pupilY - 16, 40 + pupilShift, pupilY + 13, fill);
            fill.setColor(withAlpha(Color.rgb(24, 43, 31), alpha));
            canvas.drawOval(-35 + pupilShift, pupilY - 12, -25 + pupilShift, pupilY + 10, fill);
            canvas.drawOval(27 + pupilShift, pupilY - 12, 37 + pupilShift, pupilY + 10, fill);
            fill.setColor(withAlpha(Color.WHITE, alpha));
            canvas.drawCircle(-31 + pupilShift, pupilY - 7, 4, fill);
            canvas.drawCircle(31 + pupilShift, pupilY - 7, 4, fill);

            // Eyebrows and expressions
            stroke.setStrokeWidth(5);
            stroke.setColor(withAlpha(Color.rgb(44, 96, 31), alpha));
            if (expression == 3) {
                canvas.drawLine(-55, -56, -15, -48, stroke);
                canvas.drawLine(15, -48, 55, -56, stroke);
            } else if (expression == 2) {
                canvas.drawArc(-55, -47, -8, -22, 185, 170, false, stroke);
                canvas.drawArc(8, -47, 55, -22, 185, 170, false, stroke);
            } else {
                canvas.drawArc(-55, -62, -8, -37, 190, 145, false, stroke);
                canvas.drawArc(8, -62, 55, -37, 205, 145, false, stroke);
            }

            // Beak and little mouth
            Path beak = new Path();
            beak.moveTo(-15, 11);
            beak.quadTo(0, 3, 15, 11);
            beak.quadTo(5, 33, 0, 34);
            beak.quadTo(-5, 33, -15, 11);
            beak.close();
            fill.setColor(withAlpha(Color.rgb(255, 174, 43), alpha));
            canvas.drawPath(beak, fill);
            stroke.setStrokeWidth(3);
            stroke.setColor(withAlpha(Color.rgb(130, 82, 34), alpha));
            canvas.drawPath(beak, stroke);

            if (expression == 1) {
                fill.setColor(withAlpha(Color.rgb(70, 40, 35), alpha));
                canvas.drawOval(-10, 40, 10, 56, fill);
                fill.setColor(withAlpha(Color.rgb(255, 133, 153), alpha));
                canvas.drawOval(-5, 49, 5, 55, fill);
            } else {
                stroke.setStrokeWidth(3.5f);
                stroke.setColor(withAlpha(Color.rgb(57, 85, 44), alpha));
                Path smile = new Path();
                smile.moveTo(-13, 45);
                smile.quadTo(0, 58, 13, 45);
                canvas.drawPath(smile, stroke);
            }

            // Cheek dots
            fill.setColor(withAlpha(Color.rgb(255, 145, 153), alpha));
            canvas.drawOval(-63, 10, -47, 20, fill);
            canvas.drawOval(47, 10, 63, 20, fill);
        }

        private void drawSparkles(Canvas canvas, float x, float y, float size, float opacity) {
            Paint sparkle = new Paint(Paint.ANTI_ALIAS_FLAG);
            sparkle.setColor(Color.rgb(255, 190, 52));
            sparkle.setAlpha((int) (210 * opacity));
            float r = size * 0.48f;
            drawStar(canvas, x - r, y - r * 0.55f, dp(6), sparkle);
            drawStar(canvas, x + r, y - r * 0.15f, dp(5), sparkle);
            drawStar(canvas, x + r * 0.68f, y + r * 0.75f, dp(4), sparkle);
        }

        private void drawStar(Canvas canvas, float x, float y, float radius, Paint p) {
            Path star = new Path();
            star.moveTo(x, y - radius);
            star.lineTo(x + radius * 0.25f, y - radius * 0.25f);
            star.lineTo(x + radius, y);
            star.lineTo(x + radius * 0.25f, y + radius * 0.25f);
            star.lineTo(x, y + radius);
            star.lineTo(x - radius * 0.25f, y + radius * 0.25f);
            star.lineTo(x - radius, y);
            star.lineTo(x - radius * 0.25f, y - radius * 0.25f);
            star.close();
            canvas.drawPath(star, p);
        }

        private int withAlpha(int color, int alpha) {
            return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = x;
                    downY = y;
                    toolbarTouch = y >= getHeight() - dp(84);
                    helpTouch = !toolbarTouch && y < dp(76) && x > getWidth() - dp(110);
                    if (toolbarTouch || helpTouch) {
                        activePath = null;
                        invalidate();
                        return true;
                    }
                    activeStrokeColor = palette[selectedColor];
                    activePath = new Path();
                    activePath.moveTo(x, y);
                    activeBounds.set(x, y, x, y);
                    invalidate();
                    return true;

                case MotionEvent.ACTION_MOVE:
                    if (activePath != null && !toolbarTouch && !helpTouch) {
                        for (int i = 0; i < event.getHistorySize(); i++) {
                            activePath.lineTo(event.getHistoricalX(i), event.getHistoricalY(i));
                        }
                        activePath.lineTo(x, y);
                        activePath.computeBounds(activeBounds, true);
                        invalidate();
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                    if (toolbarTouch) {
                        handleToolbarTap(x, y);
                    } else if (helpTouch) {
                        Toast.makeText(MainActivity.this,
                                "Рисуй пальцем и отпусти: каждый штрих превращается в новую сову Дуо!",
                                Toast.LENGTH_LONG).show();
                    } else if (activePath != null) {
                        activePath.lineTo(x, y);
                        activePath.computeBounds(activeBounds, true);
                        convertStrokeToOwl();
                    }
                    toolbarTouch = false;
                    helpTouch = false;
                    activePath = null;
                    invalidate();
                    return true;

                case MotionEvent.ACTION_CANCEL:
                    activePath = null;
                    toolbarTouch = false;
                    helpTouch = false;
                    invalidate();
                    return true;
            }
            return true;
        }

        private void convertStrokeToOwl() {
            if (activePath == null) return;

            Path savedPath = new Path(activePath);
            fadingStrokes.add(new FadingStroke(savedPath, activeStrokeColor, SystemClock.uptimeMillis()));

            activePath.computeBounds(activeBounds, true);
            float extent = Math.max(activeBounds.width(), activeBounds.height());
            float size = Math.max(dp(82), Math.min(dp(190), extent * 1.18f));
            float x = activeBounds.centerX();
            float y = activeBounds.centerY();

            x = Math.max(dp(65), Math.min(getWidth() - dp(65), x));
            y = Math.max(dp(145), Math.min(getHeight() - dp(125), y));

            OwlStamp stamp = new OwlStamp(
                    x,
                    y,
                    size,
                    random.nextInt(19) - 9,
                    random.nextInt(4),
                    palette[selectedColor],
                    SystemClock.uptimeMillis()
            );
            owls.add(stamp);
            if (owls.size() > 80) owls.remove(0);
        }

        private void handleToolbarTap(float x, float y) {
            float left = dp(12);
            float right = getWidth() - dp(12);
            float cy = getHeight() - dp(42);

            float[] centers = {
                    left + dp(31),
                    left + dp(69),
                    left + dp(107),
                    left + dp(145)
            };
            for (int i = 0; i < centers.length; i++) {
                if (Math.abs(x - centers[i]) < dp(19) && Math.abs(y - cy) < dp(22)) {
                    selectedColor = i;
                    return;
                }
            }

            float undoX = left + dp(213);
            if (Math.abs(x - undoX) < dp(24)) {
                if (!owls.isEmpty()) owls.remove(owls.size() - 1);
                return;
            }

            float clearX = right - dp(34);
            if (Math.abs(x - clearX) < dp(24)) {
                owls.clear();
                fadingStrokes.clear();
            }
        }
    }

    private static final class OwlStamp {
        final float x;
        final float y;
        final float size;
        final float rotation;
        final int expression;
        final int accentColor;
        final long createdAt;

        OwlStamp(float x, float y, float size, float rotation,
                 int expression, int accentColor, long createdAt) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.rotation = rotation;
            this.expression = expression;
            this.accentColor = accentColor;
            this.createdAt = createdAt;
        }
    }

    private static final class FadingStroke {
        final Path path;
        final int color;
        final long createdAt;

        FadingStroke(Path path, int color, long createdAt) {
            this.path = path;
            this.color = color;
            this.createdAt = createdAt;
        }
    }
}
