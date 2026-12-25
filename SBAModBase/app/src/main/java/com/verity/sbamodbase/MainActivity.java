package com.verity.sbamodbase;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public final class MainActivity extends Activity {
    private static final String TAG = "SBAModBase";
    private static final int FILE_PICKER = 7301;
    private static final String ARCHIVE_URL = "https://appassets.androidplatform.net/archive.zip";

    private WebView webView;
    private ValueCallback<Uri[]> pendingFiles;
    private File savedArchive;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        savedArchive = new File(getFilesDir(), "sba_models.zip");
        applyImmersiveMode();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(13, 23, 31));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (ARCHIVE_URL.equals(request.getUrl().toString())) {
                    try {
                        InputStream archiveStream;
                        if (savedArchive.isFile() && savedArchive.length() > 0) {
                            archiveStream = new FileInputStream(savedArchive);
                        } else {
                            // The map-bundled APK includes the user's original ZIP as an Android asset.
                            archiveStream = getAssets().open("map-pack.zip");
                        }
                        Map<String, String> headers = new HashMap<>();
                        headers.put("Access-Control-Allow-Origin", "*");
                        headers.put("Cache-Control", "no-store");
                        headers.put("Content-Length", String.valueOf(
                                savedArchive.isFile() && savedArchive.length() > 0
                                        ? savedArchive.length() : -1));
                        return new WebResourceResponse(
                                "application/zip", "UTF-8", 200, "OK", headers, archiveStream);
                    } catch (Exception e) {
                        Log.w(TAG, "No bundled or saved SBA map archive is available", e);
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // The JavaScript loader checks the bundled APK asset first and then
                // the app-private replacement archive, without requiring user action.
                view.evaluateJavascript(
                        "if(window.loadSavedArchive){window.loadSavedArchive();}", null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (pendingFiles != null) pendingFiles.onReceiveValue(null);
                pendingFiles = callback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                        "application/zip", "application/x-zip-compressed",
                        "model/gltf-binary", "application/octet-stream"
                });
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(intent, FILE_PICKER);
                    return true;
                } catch (Exception e) {
                    Log.e(TAG, "File picker could not be opened", e);
                    pendingFiles = null;
                    callback.onReceiveValue(null);
                    return false;
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                Log.d(TAG, "JS " + message.message() + " (" + message.sourceId() + ":"
                        + message.lineNumber() + ")");
                return true;
            }
        });

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_PICKER) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            if (results != null) {
                for (Uri uri : results) persistArchiveIfZip(uri);
            }
            if (pendingFiles != null) {
                pendingFiles.onReceiveValue(results);
                pendingFiles = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void persistArchiveIfZip(Uri uri) {
        String name = getDisplayName(uri);
        if (name == null || !name.toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) return;

        File temp = new File(getFilesDir(), "sba_models.zip.tmp");
        try (InputStream input = getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(temp)) {
            if (input == null) throw new IllegalStateException("File stream is empty");
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
            if (savedArchive.exists() && !savedArchive.delete()) {
                throw new IllegalStateException("Cannot replace previous archive");
            }
            if (!temp.renameTo(savedArchive)) {
                throw new IllegalStateException("Cannot save archive in app storage");
            }
            Log.i(TAG, "Model archive saved (" + savedArchive.length() + " bytes)");
        } catch (Exception e) {
            Log.e(TAG, "Could not save model archive", e);
            if (temp.exists()) temp.delete();
        }
    }

    private String getDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not read selected file name", e);
        }
        return uri.getLastPathSegment();
    }

    private void applyImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersiveMode();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        applyImmersiveMode();
    }

    @Override
    protected void onDestroy() {
        if (pendingFiles != null) {
            pendingFiles.onReceiveValue(null);
            pendingFiles = null;
        }
        if (webView != null) {
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
