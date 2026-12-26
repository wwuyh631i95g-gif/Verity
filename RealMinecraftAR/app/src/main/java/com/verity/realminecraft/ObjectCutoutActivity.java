package com.verity.realminecraft;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Locale;

public class ObjectCutoutActivity extends Activity {
    private Bitmap photo;
    private EditorView editor;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xff101913);
        getWindow().setNavigationBarColor(0xff101913);

        String path = getIntent().getStringExtra("capture_path");
        if (path == null) {
            Toast.makeText(this, "Снимок не найден", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 3000 || bounds.outHeight / sample > 3000) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            photo = BitmapFactory.decodeFile(path, options);

            if (photo != null && photo.getWidth() > photo.getHeight()) {
                Matrix rotate = new Matrix();
                rotate.postRotate(90f);
                Bitmap upright = Bitmap.createBitmap(photo, 0, 0, photo.getWidth(), photo.getHeight(), rotate, true);
                if (upright != photo) photo.recycle();
                photo = upright;
            }
        } catch (Exception ignored) {
            photo = null;
        }

        if (photo == null) {
            Toast.makeText(this, "Не удалось открыть снимок", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        editor = new EditorView();
        setContentView(editor);
    }

    private void askNameAndSave() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Например: игрушка, чашка, кот");
        input.setText("Предмет");
        new AlertDialog.Builder(this)
                .setTitle("Название предмета")
                .setMessage("Вырезка попадёт в инвентарь игры.")
                .setView(input)
                .setNegativeButton("Назад", null)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = "Предмет";
                    saveSelection(name);
                })
                .show();
    }

    private void saveSelection(String name) {
        if (photo == null || editor == null || editor.points.size() < 3) {
            Toast.makeText(this, "Сначала обведи предмет пальцем", Toast.LENGTH_SHORT).show();
            return;
        }

        RectF imageRect = editor.getImageRect();
        if (imageRect.width() < 2 || imageRect.height() < 2) return;

        float scaleX = photo.getWidth() / imageRect.width();
        float scaleY = photo.getHeight() / imageRect.height();
        ArrayList<PointF> sourcePoints = new ArrayList<>();
        float minX = photo.getWidth(), minY = photo.getHeight();
        float maxX = 0, maxY = 0;

        for (PointF point : editor.points) {
            float bx = clamp((point.x - imageRect.left) * scaleX, 0, photo.getWidth() - 1);
            float by = clamp((point.y - imageRect.top) * scaleY, 0, photo.getHeight() - 1);
            sourcePoints.add(new PointF(bx, by));
            minX = Math.min(minX, bx);
            minY = Math.min(minY, by);
            maxX = Math.max(maxX, bx);
            maxY = Math.max(maxY, by);
        }

        int pad = 5;
        int left = Math.max(0, (int)Math.floor(minX) - pad);
        int top = Math.max(0, (int)Math.floor(minY) - pad);
        int right = Math.min(photo.getWidth(), (int)Math.ceil(maxX) + pad + 1);
        int bottom = Math.min(photo.getHeight(), (int)Math.ceil(maxY) + pad + 1);
        int outWidth = right - left;
        int outHeight = bottom - top;
        if (outWidth < 8 || outHeight < 8) {
            Toast.makeText(this, "Контур слишком маленький — обведи предмет целиком", Toast.LENGTH_LONG).show();
            return;
        }

        Bitmap cutout = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(cutout);
        Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(photo, new Rect(left, top, right, bottom),
                new RectF(0, 0, outWidth, outHeight), bitmapPaint);

        Path mask = new Path();
        for (int i = 0; i < sourcePoints.size(); i++) {
            PointF point = sourcePoints.get(i);
            float x = point.x - left;
            float y = point.y - top;
            if (i == 0) mask.moveTo(x, y);
            else mask.lineTo(x, y);
        }
        mask.close();

        Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        maskPaint.setColor(Color.WHITE);
        maskPaint.setStyle(Paint.Style.FILL);
        maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        canvas.drawPath(mask, maskPaint);
        maskPaint.setXfermode(null);

        int maxDimension = Math.max(cutout.getWidth(), cutout.getHeight());
        if (maxDimension > 1400) {
            float ratio = 1400f / maxDimension;
            Bitmap smaller = Bitmap.createScaledBitmap(cutout,
                    Math.max(1, Math.round(cutout.getWidth() * ratio)),
                    Math.max(1, Math.round(cutout.getHeight() * ratio)), true);
            cutout.recycle();
            cutout = smaller;
        }

        File folder = new File(getFilesDir(), "cutouts");
        if (!folder.exists() && !folder.mkdirs()) {
            cutout.recycle();
            Toast.makeText(this, "Не удалось создать папку вырезок", Toast.LENGTH_LONG).show();
            return;
        }

        String fileName = "object_" + System.currentTimeMillis() + ".png";
        File target = new File(folder, fileName);
        try (FileOutputStream stream = new FileOutputStream(target)) {
            cutout.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.flush();
        } catch (Exception error) {
            cutout.recycle();
            Toast.makeText(this, "Не удалось сохранить вырезку", Toast.LENGTH_LONG).show();
            return;
        }
        cutout.recycle();

        try {
            SharedPreferences prefs = getSharedPreferences("blockworld_v3_world", MODE_PRIVATE);
            JSONArray objects;
            try {
                objects = new JSONArray(prefs.getString("cutouts", "[]"));
            } catch (Exception ignored) {
                objects = new JSONArray();
            }
            JSONObject item = new JSONObject();
            item.put("name", name);
            item.put("file", fileName);
            objects.put(item);
            prefs.edit().putString("cutouts", objects.toString()).apply();
        } catch (Exception error) {
            target.delete();
            Toast.makeText(this, "Не удалось добавить предмет в инвентарь", Toast.LENGTH_LONG).show();
            return;
        }

        Intent result = new Intent();
        result.putExtra("object_name", name);
        setResult(RESULT_OK, result);
        Toast.makeText(this, "Готово: " + name, Toast.LENGTH_SHORT).show();
        finish();
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private final class EditorView extends View {
        final ArrayList<PointF> points = new ArrayList<>();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean tracing = false;
        boolean complete = false;
        float density = getResources().getDisplayMetrics().density;

        EditorView() {
            super(ObjectCutoutActivity.this);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        RectF getImageRect() {
            float w = getWidth();
            float h = getHeight();
            float maxW = Math.max(1, w - 24 * density);
            float topLimit = 102 * density;
            float bottomLimit = h - 126 * density;
            float maxH = Math.max(1, bottomLimit - topLimit);
            float ratio = Math.min(maxW / photo.getWidth(), maxH / photo.getHeight());
            float drawW = photo.getWidth() * ratio;
            float drawH = photo.getHeight() * ratio;
            float left = (w - drawW) * 0.5f;
            float top = topLimit + (maxH - drawH) * 0.5f;
            return new RectF(left, top, left + drawW, top + drawH);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            canvas.drawColor(0xff111a15);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffe6f4e9);
            paint.setTextSize(17 * density);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            canvas.drawText("Вырезание предмета", 16 * density, 34 * density, paint);

            paint.setTextSize(10 * density);
            paint.setColor(0xffa7c7b2);
            canvas.drawText("Обведи пальцем любой объект по краю", 16 * density, 58 * density, paint);
            canvas.drawText("Замкни контур — фон за его пределами исчезнет", 16 * density, 76 * density, paint);

            RectF rect = getImageRect();
            paint.setColor(0xff24342b);
            canvas.drawRoundRect(rect, 9 * density, 9 * density, paint);
            paint.setFilterBitmap(true);
            canvas.drawBitmap(photo, null, rect, paint);

            if (!points.isEmpty()) {
                Path path = new Path();
                for (int i = 0; i < points.size(); i++) {
                    PointF point = points.get(i);
                    if (i == 0) path.moveTo(point.x, point.y);
                    else path.lineTo(point.x, point.y);
                }
                if (complete) {
                    path.close();
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0x5530d99a);
                    canvas.drawPath(path, paint);
                }

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3.2f * density);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(0xff55ffd0);
                canvas.drawPath(path, paint);
                if (complete) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0xffd9fff0);
                    PointF first = points.get(0);
                    canvas.drawCircle(first.x, first.y, 4.5f * density, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            }

            float barTop = h - 93 * density;
            paint.setColor(0xff1d2b23);
            canvas.drawRoundRect(9 * density, barTop, w - 9 * density, h - 8 * density,
                    13 * density, 13 * density, paint);
            float gap = 7 * density;
            float left = 16 * density;
            float buttonW = (w - 32 * density - 2 * gap) / 3f;
            String[] labels = {"ОТМЕНА", "СБРОС", "СОХРАНИТЬ"};
            int[] colors = {0xff633b35, 0xff34463a, 0xff176b55};
            for (int i = 0; i < 3; i++) {
                float x = left + i * (buttonW + gap);
                paint.setColor(colors[i]);
                canvas.drawRoundRect(x, barTop + 10 * density, x + buttonW,
                        h - 19 * density, 8 * density, 8 * density, paint);
                paint.setColor(Color.WHITE);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(9.5f * density);
                canvas.drawText(labels[i], x + buttonW * 0.5f, barTop + 42 * density, paint);
            }
            paint.setTextAlign(Paint.Align.LEFT);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            float h = getHeight();
            float barTop = h - 93 * density;

            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                if (y >= barTop) {
                    float third = getWidth() / 3f;
                    if (x < third) {
                        setResult(RESULT_CANCELED);
                        finish();
                    } else if (x < third * 2f) {
                        points.clear();
                        complete = false;
                        tracing = false;
                        invalidate();
                    } else {
                        if (complete && points.size() >= 3) askNameAndSave();
                        else Toast.makeText(ObjectCutoutActivity.this,
                                "Сначала обведи предмет пальцем", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }

                RectF rect = getImageRect();
                if (rect.contains(x, y)) {
                    if (complete) {
                        points.clear();
                        complete = false;
                    }
                    tracing = true;
                    points.clear();
                    points.add(new PointF(x, y));
                    invalidate();
                }
                return true;
            }

            if (event.getAction() == MotionEvent.ACTION_MOVE && tracing) {
                RectF rect = getImageRect();
                float px = clamp(x, rect.left, rect.right);
                float py = clamp(y, rect.top, rect.bottom);
                PointF last = points.get(points.size() - 1);
                float dx = px - last.x;
                float dy = py - last.y;
                if (dx * dx + dy * dy >= 9 * density * density && points.size() < 5000) {
                    points.add(new PointF(px, py));
                    invalidate();
                }
                return true;
            }

            if (event.getAction() == MotionEvent.ACTION_UP && tracing) {
                tracing = false;
                if (points.size() >= 3) {
                    complete = true;
                } else {
                    points.clear();
                    complete = false;
                }
                invalidate();
                return true;
            }
            return true;
        }
    }

    @Override protected void onDestroy() {
        if (photo != null && !photo.isRecycled()) photo.recycle();
        photo = null;
        super.onDestroy();
    }
}
