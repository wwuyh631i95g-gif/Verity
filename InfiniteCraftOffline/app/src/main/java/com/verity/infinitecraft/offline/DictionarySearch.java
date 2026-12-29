package com.verity.infinitecraft.offline;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;

public final class DictionarySearch {
    public interface Callback {
        void onResult(List<String> words, String message);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile File wordFile;
    private static volatile Map<String,Long> prefixOffsets;

    private DictionarySearch() { }

    public static void search(Context context, String input, Callback callback) {
        final String query = input == null ? "" : input.trim().toLowerCase(java.util.Locale.ROOT);
        IO.execute(() -> {
            ArrayList<String> found = new ArrayList<>();
            String message = "";
            try {
                ensureReady(context.getApplicationContext());
                if (query.isEmpty()) {
                    message = "Начни вводить слово.";
                } else {
                    String indexKey = query.substring(0, Math.min(2, query.length()));
                    Long offset = prefixOffsets.get(indexKey);
                    if (offset == null) {
                        message = "Совпадений нет.";
                    } else {
                        try (RandomAccessFile file = new RandomAccessFile(wordFile, "r")) {
                            file.seek(offset);
                            String line;
                            while ((line = file.readLine()) != null && found.size() < 90) {
                                String word = new String(line.getBytes(StandardCharsets.ISO_8859_1),
                                        StandardCharsets.UTF_8).trim();
                                if (word.isEmpty()) continue;
                                if (word.startsWith(query)) found.add(word);
                                else if (word.compareTo(query) > 0 && !found.isEmpty()) break;
                                else if (!word.startsWith(query) && word.length() >= query.length()
                                        && word.compareTo(query) > 0) break;
                            }
                        }
                    }
                    for (String special : RecipeEngine.specialWords().split("\\n")) {
                        String value = RecipeEngine.norm(special);
                        if (value.startsWith(query) && !found.contains(value) && found.size() < 100) {
                            found.add(value);
                        }
                    }
                    if (found.isEmpty()) message = "Совпадений нет. Можно создать своё слово вручную.";
                }
            } catch (Exception ex) {
                message = "Словарь не подготовлен: " + ex.getMessage();
            }
            final String resultMessage = message;
            MAIN.post(() -> callback.onResult(found, resultMessage));
        });
    }

    private static synchronized void ensureReady(Context context) throws Exception {
        if (wordFile != null && wordFile.exists() && prefixOffsets != null) return;
        File words = new File(context.getFilesDir(), "russian_words.txt");
        File index = new File(context.getFilesDir(), "word_prefixes.json");

        if (!words.exists() || words.length() < 1000000L) {
            File temp = new File(context.getFilesDir(), "russian_words.tmp");
            try (InputStream asset = new GZIPInputStream(context.getAssets().open("russian_words.txt.gz"));
                 FileOutputStream output = new FileOutputStream(temp)) {
                byte[] buffer = new byte[64 * 1024];
                int read;
                while ((read = asset.read(buffer)) != -1) output.write(buffer, 0, read);
            }
            if (!temp.renameTo(words)) {
                try (InputStream in = new FileInputStream(temp);
                     FileOutputStream out = new FileOutputStream(words)) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                }
                temp.delete();
            }
        }

        if (prefixOffsets == null) {
            String json;
            try (InputStream in = context.getAssets().open("word_prefixes.json");
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder builder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) builder.append(line);
                json = builder.toString();
            }
            JSONObject object = new JSONObject(json);
            LinkedHashMap<String,Long> map = new LinkedHashMap<>();
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                map.put(key, object.optLong(key, 0));
            }
            prefixOffsets = map;
        }
        wordFile = words;
    }
}
