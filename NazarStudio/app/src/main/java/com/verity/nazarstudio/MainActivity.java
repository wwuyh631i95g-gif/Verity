package com.verity.nazarstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PlayerView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;
import androidx.media3.ui.AspectRatioFrameLayout;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;

@UnstableApi
public class MainActivity extends Activity {
    private static final int REQUEST_IMAGE = 1101;
    private static final int REQUEST_VIDEO = 1102;

    private FrameLayout previewFrame;
    private ImageView imagePreview;
    private androidx.media3.ui.PlayerView videoPreview;
    private TextView placeholder;
    private TextView statusText;
    private StickerCanvasView stickerView;

    private Uri selectedUri;
    private boolean selectedVideo = false;
    private int videoWidth = 1280;
    private int videoHeight = 720;

    private ExoPlayer player;
    private Transformer transformer;
    private File exportFile;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(7, 11, 25));
        getWindow().setNavigationBarColor(Color.rgb(7, 11, 25));
        buildScreen();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(10));
        root.setBackgroundColor(Color.rgb(7, 11, 25));

        TextView title = new TextView(this);
        title.setText("NAZAR STUDIO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setLetterSpacing(0.08f);
        root.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(36)));

        TextView subtitle = new TextView(this);
        subtitle.setText("Добавляй обереги на фото и видео");
        subtitle.setTextColor(Color.rgb(159, 178, 212));
        subtitle.setTextSize(13);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(25));
        subLp.bottomMargin = dp(8);
        root.addView(subtitle, subLp);

        LinearLayout sourceRow = new LinearLayout(this);
        sourceRow.setOrientation(LinearLayout.HORIZONTAL);
        sourceRow.addView(button("＋  Фото", Color.rgb(32, 75, 156), () -> pickMedia(false)),
                weightedButtonParams());
        sourceRow.addView(button("▶  Видео", Color.rgb(32, 75, 156), () -> pickMedia(true)),
                weightedButtonParams());
        LinearLayout.LayoutParams sourceLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        sourceLp.bottomMargin = dp(10);
        root.addView(sourceRow, sourceLp);

        previewFrame = new FrameLayout(this);
        GradientDrawable previewBg = new GradientDrawable();
        previewBg.setColor(Color.rgb(17, 26, 48));
        previewBg.setCornerRadius(dp(22));
        previewBg.setStroke(dp(1), Color.rgb(43, 62, 98));
        previewFrame.setBackground(previewBg);
        previewFrame.setClipToPadding(true);
        previewFrame.setClipChildren(true);

        imagePreview = new ImageView(this);
        imagePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imagePreview.setVisibility(View.GONE);
        previewFrame.addView(imagePreview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        videoPreview = new androidx.media3.ui.PlayerView(this);
        videoPreview.setUseController(true);
        videoPreview.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        videoPreview.setVisibility(View.GONE);
        previewFrame.addView(videoPreview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        placeholder = new TextView(this);
        placeholder.setText("ТВОЁ ФОТО ИЛИ ВИДЕО\n\nВыбери файл сверху, затем добавь синие значки-обереги");
        placeholder.setTextColor(Color.rgb(151, 170, 206));
        placeholder.setTextSize(15);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setLineSpacing(dp(5), 1f);
        previewFrame.addView(placeholder, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        stickerView = new StickerCanvasView(this);
        stickerView.setMediaAspectRatio(1f);
        previewFrame.addView(stickerView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        previewLp.bottomMargin = dp(9);
        root.addView(previewFrame, previewLp);

        statusText = new TextView(this);
        statusText.setText("Перетащи значок пальцем. Два пальца — размер и поворот.");
        statusText.setTextColor(Color.rgb(144, 164, 200));
        statusText.setTextSize(12);
        statusText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(27));
        root.addView(statusText, statusLp);

        LinearLayout editRow = new LinearLayout(this);
        editRow.setOrientation(LinearLayout.HORIZONTAL);
        editRow.addView(button("ЗНАЧКИ", Color.rgb(22, 111, 190), this::showStickerPicker),
                weightedButtonParams());
        editRow.addView(button("УДАЛИТЬ", Color.rgb(50, 62, 88), () -> {
            if (stickerView.removeSelected()) {
                statusText.setText("Значок удалён");
            } else {
                statusText.setText("Сначала выбери значок на экране");
            }
        }), weightedButtonParams());
        editRow.addView(button("СОХРАНИТЬ", Color.rgb(0, 142, 131), this::saveResult),
                weightedButtonParams());
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        editLp.topMargin = dp(3);
        root.addView(editRow, editLp);

        setContentView(root);
    }

    private LinearLayout.LayoutParams weightedButtonParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        p.setMargins(dp(4), 0, dp(4), 0);
        return p;
    }

    private TextView button(String text, int color, Runnable action) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(Color.WHITE);
        v.setTextSize(13);
        v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(15));
        v.setBackground(bg);
        v.setOnClickListener(view -> action.run());
        return v;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void pickMedia(boolean video) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(video ? "video/*" : "image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, video ? REQUEST_VIDEO : REQUEST_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // Some document providers grant a temporary URI permission only.
        }

        if (requestCode == REQUEST_IMAGE) {
            openImage(uri);
        } else if (requestCode == REQUEST_VIDEO) {
            openVideo(uri);
        }
    }

    private void openImage(Uri uri) {
        releasePlayer();
        try {
            Bitmap bitmap = decodePreview(uri);
            if (bitmap == null) throw new IllegalStateException("Не удалось открыть изображение");
            selectedUri = uri;
            selectedVideo = false;
            imagePreview.setImageBitmap(bitmap);
            imagePreview.setVisibility(View.VISIBLE);
            videoPreview.setVisibility(View.GONE);
            placeholder.setVisibility(View.GONE);
            stickerView.setMediaAspectRatio(bitmap.getWidth() / (float) bitmap.getHeight());
            stickerView.clearStickers();
            statusText.setText("Фото загружено. Нажми «ЗНАЧКИ», чтобы добавить оберег.");
        } catch (Exception e) {
            toast("Не удалось открыть фото: " + e.getMessage());
        }
    }

    private Bitmap decodePreview(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }
        int sample = 1;
        while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > 1800) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(input, null, options);
        }
    }

    private void openVideo(Uri uri) {
        releasePlayer();
        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            retriever.setDataSource(this, uri);
            String w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            String h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            String r = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            videoWidth = parsePositive(w, 1280);
            videoHeight = parsePositive(h, 720);
            int rotation = parsePositive(r, 0);
            retriever.release();
            if (rotation == 90 || rotation == 270) {
                int swap = videoWidth;
                videoWidth = videoHeight;
                videoHeight = swap;
            }

            selectedUri = uri;
            selectedVideo = true;
            imagePreview.setVisibility(View.GONE);
            placeholder.setVisibility(View.GONE);
            videoPreview.setVisibility(View.VISIBLE);
            stickerView.setMediaAspectRatio(videoWidth / (float) videoHeight);
            stickerView.clearStickers();

            player = new ExoPlayer.Builder(this).build();
            videoPreview.setPlayer(player);
            player.setMediaItem(MediaItem.fromUri(uri));
            player.prepare();
            player.setPlayWhenReady(false);

            statusText.setText("Видео загружено. Добавь обереги и сохрани новый MP4.");
        } catch (Exception e) {
            toast("Не удалось открыть видео: " + e.getMessage());
            videoPreview.setVisibility(View.GONE);
            placeholder.setVisibility(View.VISIBLE);
        }
    }

    private int parsePositive(String value, int fallback) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private void releasePlayer() {
        if (player != null) {
            player.release();
            player = null;
        }
        if (videoPreview != null) videoPreview.setPlayer(null);
    }

    private void showStickerPicker() {
        if (selectedUri == null) {
            toast("Сначала выбери фото или видео");
            return;
        }

        String[] names = {
                "Классический", "Тёмно-синий", "Бирюзовый",
                "С золотом", "Двойной", "Мини-оберег"
        };
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), dp(4), dp(12), dp(4));

        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 3; col++) {
                final int type = row * 3 + col;
                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(7), dp(8), dp(7), dp(8));

                ImageView icon = new ImageView(this);
                icon.setImageBitmap(StickerCanvasView.makeStickerPreview(type, dp(62)));
                tile.addView(icon, new LinearLayout.LayoutParams(dp(66), dp(66)));

                TextView label = new TextView(this);
                label.setText(names[type]);
                label.setTextColor(Color.WHITE);
                label.setTextSize(11);
                label.setGravity(Gravity.CENTER);
                tile.addView(label, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(28)));

                tile.setOnClickListener(v -> {
                    stickerView.addSticker(type);
                    statusText.setText("Оберег добавлен. Перемещай и меняй его двумя пальцами.");
                    dialogHolder[0].dismiss();
                });
                line.addView(tile, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            grid.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        AlertDialog[] dialogHolder = new AlertDialog[1];
        dialogHolder[0] = new AlertDialog.Builder(this)
                .setTitle("Выбери оберег")
                .setView(grid)
                .setNegativeButton("Закрыть", null)
                .create();
        dialogHolder[0].show();
    }

    private void saveResult() {
        if (selectedUri == null) {
            toast("Сначала выбери фото или видео");
            return;
        }
        if (stickerView.getStickerCount() == 0) {
            toast("Сначала добавь хотя бы один значок");
            return;
        }
        if (selectedVideo) exportVideo();
        else exportImage();
    }

    private void exportImage() {
        statusText.setText("Сохраняю фото…");
        new Thread(() -> {
            try {
                Bitmap bitmap = decodeFullImage(selectedUri);
                if (bitmap == null) throw new IllegalStateException("Не удалось прочитать фото");
                Canvas canvas = new Canvas(bitmap);
                stickerView.drawStickersOnCanvas(canvas, bitmap.getWidth(), bitmap.getHeight());

                String name = "Nazar_" + System.currentTimeMillis() + ".jpg";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                    values.put(MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/Nazar Studio");
                    values.put(MediaStore.Images.Media.IS_PENDING, 1);
                    Uri out = getContentResolver().insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                    if (out == null) throw new IllegalStateException("Не удалось создать файл в галерее");
                    try (OutputStream stream = getContentResolver().openOutputStream(out)) {
                        if (stream == null) throw new IllegalStateException("Не удалось открыть файл");
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream);
                    }
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(out, values, null, null);
                } else {
                    File dir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                            "Nazar Studio");
                    if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Нет папки для сохранения");
                    File out = new File(dir, name);
                    try (FileOutputStream stream = new FileOutputStream(out)) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream);
                    }
                }
                bitmap.recycle();
                runOnUiThread(() -> {
                    statusText.setText("Готово! Фото сохранено в Pictures/Nazar Studio.");
                    toast("Фото сохранено в галерею");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    statusText.setText("Не получилось сохранить фото");
                    toast("Ошибка сохранения: " + e.getMessage());
                });
            }
        }).start();
    }

    private Bitmap decodeFullImage(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }
        int sample = 1;
        while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > 4096) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inMutable = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(input, null, options);
        }
    }

    private void exportVideo() {
        statusText.setText("Подготавливаю видео…");
        try {
            Bitmap overlayBitmap = Bitmap.createBitmap(
                    Math.max(2, videoWidth), Math.max(2, videoHeight), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(overlayBitmap);
            stickerView.drawStickersOnCanvas(canvas, videoWidth, videoHeight);

            OverlayEffect overlayEffect = new OverlayEffect(Collections.singletonList(
                    BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)));
            Effects effects = new Effects(Collections.emptyList(),
                    Collections.singletonList(overlayEffect));
            EditedMediaItem edited = new EditedMediaItem.Builder(MediaItem.fromUri(selectedUri))
                    .setEffects(effects)
                    .build();

            exportFile = new File(getCacheDir(), "nazar-export-" + System.currentTimeMillis() + ".mp4");
            transformer = new Transformer.Builder(this)
                    .addListener(new Transformer.Listener() {
                        @Override
                        public void onCompleted(Composition composition, ExportResult exportResult) {
                            statusText.setText("Видео обработано. Переношу его в галерею…");
                            saveExportedVideoToGallery(exportFile);
                        }

                        @Override
                        public void onError(Composition composition, ExportResult exportResult,
                                            ExportException exportException) {
                            statusText.setText("Не получилось обработать видео");
                            toast("Ошибка видео: " + exportException.getMessage());
                            if (exportFile != null) exportFile.delete();
                        }
                    })
                    .build();

            transformer.start(edited, exportFile.getAbsolutePath());
            toast("Начался экспорт видео. Не закрывай приложение до завершения.");
        } catch (Exception e) {
            statusText.setText("Не удалось начать экспорт");
            toast("Ошибка: " + e.getMessage());
        }
    }

    private void saveExportedVideoToGallery(File source) {
        new Thread(() -> {
            try {
                String name = "Nazar_" + System.currentTimeMillis() + ".mp4";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Video.Media.DISPLAY_NAME, name);
                    values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                    values.put(MediaStore.Video.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_MOVIES + "/Nazar Studio");
                    values.put(MediaStore.Video.Media.IS_PENDING, 1);
                    Uri out = getContentResolver().insert(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
                    if (out == null) throw new IllegalStateException("Не удалось создать видео в галерее");
                    try (InputStream input = new FileInputStream(source);
                         OutputStream output = getContentResolver().openOutputStream(out)) {
                        if (output == null) throw new IllegalStateException("Не удалось открыть файл");
                        byte[] buffer = new byte[1024 * 128];
                        int read;
                        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                    }
                    values.clear();
                    values.put(MediaStore.Video.Media.IS_PENDING, 0);
                    getContentResolver().update(out, values, null, null);
                } else {
                    File dir = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                            "Nazar Studio");
                    if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Нет папки для видео");
                    File out = new File(dir, name);
                    try (InputStream input = new FileInputStream(source);
                         OutputStream output = new FileOutputStream(out)) {
                        byte[] buffer = new byte[1024 * 128];
                        int read;
                        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                    }
                }
                source.delete();
                runOnUiThread(() -> {
                    statusText.setText("Готово! Видео сохранено в Movies/Nazar Studio.");
                    toast("Видео сохранено в галерею");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    statusText.setText("Видео готово, но не удалось перенести его в галерею");
                    toast("Ошибка сохранения видео: " + e.getMessage());
                });
            }
        }).start();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }
}
