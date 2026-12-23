package com.verity.aethernet;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import com.google.android.gms.nearby.Nearby;
import com.google.android.gms.nearby.connection.AdvertisingOptions;
import com.google.android.gms.nearby.connection.ConnectionInfo;
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback;
import com.google.android.gms.nearby.connection.ConnectionResolution;
import com.google.android.gms.nearby.connection.ConnectionsClient;
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo;
import com.google.android.gms.nearby.connection.DiscoveryOptions;
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback;
import com.google.android.gms.nearby.connection.Payload;
import com.google.android.gms.nearby.connection.PayloadCallback;
import com.google.android.gms.nearby.connection.PayloadTransferUpdate;
import com.google.android.gms.nearby.connection.Strategy;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nearby peer layer for AetherNet. It moves only user-published files and page metadata,
 * not another device's internet traffic.
 */
public final class AetherMeshManager {
    public interface Listener {
        void onStatus(String message);
        void onPeerFound(String endpointId, String name);
        void onPeerLost(String endpointId);
        void onConnectionRequest(String endpointId, String name, String authenticationDigits);
        void onConnected(String endpointId, String name);
        void onDisconnected(String endpointId);
        void onMessage(String endpointId, String message);
        void onFileReceived(File file);
    }

    private static final String SERVICE_ID = "com.verity.aethernet.mesh";
    private final Context context;
    private final ConnectionsClient client;
    private final Listener listener;
    private final File storageDir;
    private final Map<String, String> discovered = new ConcurrentHashMap<>();
    private final Map<String, String> connected = new ConcurrentHashMap<>();
    private final Map<Long, Payload> incomingFiles = new ConcurrentHashMap<>();
    private final Map<String, String> expectedFileNames = new ConcurrentHashMap<>();
    private volatile boolean advertising;
    private volatile boolean discovering;

    private final PayloadCallback payloadCallback = new PayloadCallback() {
        @Override public void onPayloadReceived(String endpointId, Payload payload) {
            if (payload.getType() == Payload.Type.BYTES) {
                byte[] bytes = payload.asBytes();
                if (bytes != null) {
                    listener.onMessage(endpointId, new String(bytes, StandardCharsets.UTF_8));
                }
            } else if (payload.getType() == Payload.Type.FILE) {
                incomingFiles.put(payload.getId(), payload);
            }
        }

        @Override public void onPayloadTransferUpdate(String endpointId, PayloadTransferUpdate update) {
            if (update.getStatus() == PayloadTransferUpdate.Status.SUCCESS) {
                Payload payload = incomingFiles.remove(update.getPayloadId());
                if (payload != null && payload.getType() == Payload.Type.FILE) {
                    receiveFile(endpointId, payload);
                }
            } else if (update.getStatus() == PayloadTransferUpdate.Status.FAILURE
                    || update.getStatus() == PayloadTransferUpdate.Status.CANCELED) {
                Payload payload = incomingFiles.remove(update.getPayloadId());
                if (payload != null) payload.close();
                listener.onStatus("Передача файла не завершилась.");
            }
        }
    };

    private final ConnectionLifecycleCallback lifecycleCallback = new ConnectionLifecycleCallback() {
        @Override public void onConnectionInitiated(String endpointId, ConnectionInfo info) {
            listener.onConnectionRequest(endpointId, info.getEndpointName(), info.getAuthenticationDigits());
        }

        @Override public void onConnectionResult(String endpointId, ConnectionResolution result) {
            if (result.getStatus().isSuccess()) {
                String name = discovered.get(endpointId);
                if (name == null) name = "Узел AetherNet";
                connected.put(endpointId, name);
                listener.onConnected(endpointId, name);
            } else {
                listener.onStatus("Соединение с узлом отклонено или прервано.");
            }
        }

        @Override public void onDisconnected(String endpointId) {
            connected.remove(endpointId);
            listener.onDisconnected(endpointId);
        }
    };

    private final EndpointDiscoveryCallback discoveryCallback = new EndpointDiscoveryCallback() {
        @Override public void onEndpointFound(String endpointId, DiscoveredEndpointInfo info) {
            discovered.put(endpointId, info.getEndpointName());
            listener.onPeerFound(endpointId, info.getEndpointName());
        }

        @Override public void onEndpointLost(String endpointId) {
            discovered.remove(endpointId);
            listener.onPeerLost(endpointId);
        }
    };

    public AetherMeshManager(Context context, File storageDir, Listener listener) {
        this.context = context.getApplicationContext();
        this.storageDir = storageDir;
        this.listener = listener;
        this.client = Nearby.getConnectionsClient(this.context);
    }

    public synchronized void start() {
        if (!storageDir.exists()) storageDir.mkdirs();
        AdvertisingOptions advertisingOptions = new AdvertisingOptions.Builder()
                .setStrategy(Strategy.P2P_CLUSTER).build();
        DiscoveryOptions discoveryOptions = new DiscoveryOptions.Builder()
                .setStrategy(Strategy.P2P_CLUSTER).build();

        client.startAdvertising(android.os.Build.MODEL == null ? "AetherNet" : android.os.Build.MODEL,
                SERVICE_ID, lifecycleCallback, advertisingOptions)
                .addOnSuccessListener(v -> {
                    advertising = true;
                    listener.onStatus("Узел виден другим участникам AetherNet.");
                })
                .addOnFailureListener(e -> listener.onStatus("Не удалось включить обнаружение: " + safeError(e)));

        client.startDiscovery(SERVICE_ID, discoveryCallback, discoveryOptions)
                .addOnSuccessListener(v -> {
                    discovering = true;
                    listener.onStatus("Поиск ближайших узлов AetherNet выполняется.");
                })
                .addOnFailureListener(e -> listener.onStatus("Поиск не запустился: " + safeError(e)));
    }

    public synchronized void stopDiscoveryAndAdvertising() {
        if (discovering) client.stopDiscovery();
        if (advertising) client.stopAdvertising();
        discovering = false;
        advertising = false;
        listener.onStatus("Поиск и публикация узла остановлены. Активные соединения сохранены.");
    }

    public void requestConnection(String endpointId) {
        client.requestConnection("AetherNet", endpointId, lifecycleCallback)
                .addOnFailureListener(e -> listener.onStatus("Не удалось запросить соединение: " + safeError(e)));
    }

    public void acceptConnection(String endpointId) {
        client.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener(e -> listener.onStatus("Не удалось принять соединение: " + safeError(e)));
    }

    public void rejectConnection(String endpointId) {
        client.rejectConnection(endpointId);
    }

    public void sendMessage(String endpointId, String message) {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 30000) {
            listener.onStatus("Сообщение слишком большое для сетевого объявления.");
            return;
        }
        client.sendPayload(endpointId, Payload.fromBytes(bytes))
                .addOnFailureListener(e -> listener.onStatus("Не удалось отправить сообщение: " + safeError(e)));
    }

    public void sendFile(String endpointId, File file) {
        if (file == null || !file.isFile()) {
            listener.onStatus("Файл больше недоступен.");
            return;
        }
        try {
            client.sendPayload(endpointId, Payload.fromFile(file))
                    .addOnFailureListener(e -> listener.onStatus("Передача не запустилась: " + safeError(e)));
        } catch (Exception e) {
            listener.onStatus("Не удалось подготовить файл: " + safeError(e));
        }
    }

    public void expectIncomingFile(String endpointId, String fileName) {
        expectedFileNames.put(endpointId, safeFileName(fileName));
    }

    public ArrayList<Map.Entry<String, String>> getDiscoveredPeers() {
        ArrayList<Map.Entry<String, String>> result = new ArrayList<>(discovered.entrySet());
        Collections.sort(result, (a, b) -> a.getValue().compareToIgnoreCase(b.getValue()));
        return result;
    }

    public ArrayList<Map.Entry<String, String>> getConnectedPeers() {
        return new ArrayList<>(connected.entrySet());
    }

    public boolean hasConnectedPeers() {
        return !connected.isEmpty();
    }

    public void disconnectAll() {
        client.stopAllEndpoints();
        connected.clear();
        listener.onStatus("Все соединения AetherNet закрыты.");
    }

    private void receiveFile(String endpointId, Payload payload) {
        String name = expectedFileNames.remove(endpointId);
        if (name == null || name.trim().isEmpty()) name = "aether_mesh_" + System.currentTimeMillis() + ".bin";
        try {
            Uri uri = payload.asFile().asUri();
            if (uri == null) throw new IllegalStateException("Нет URI принятого файла");
            ContentResolver resolver = context.getContentResolver();
            File target = uniqueFile(storageDir, safeFileName(name));
            try (InputStream in = resolver.openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(target)) {
                if (in == null) throw new IllegalStateException("Файл не открылся");
                byte[] buffer = new byte[16384];
                int n;
                long total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > 100L * 1024L * 1024L) throw new IllegalArgumentException("Лимит файла — 100 МБ");
                    out.write(buffer, 0, n);
                }
            }
            listener.onFileReceived(target);
            listener.onStatus("Файл добавлен в AetherNet: " + target.getName());
        } catch (Exception e) {
            listener.onStatus("Не удалось сохранить полученный файл: " + safeError(e));
        } finally {
            payload.close();
        }
    }

    private File uniqueFile(File dir, String name) {
        File target = new File(dir, name);
        if (!target.exists()) return target;
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
        int i = 2;
        while (target.exists()) target = new File(dir, base + "_" + i++ + ext);
        return target;
    }

    private String safeFileName(String value) {
        String safe = value == null ? "aether_mesh_file.bin"
                : value.replaceAll("[^a-zA-Z0-9а-яА-Я._ -]", "_");
        safe = safe.replace("..", "_").replace("/", "_").replace("\\", "_").trim();
        if (safe.isEmpty()) safe = "aether_mesh_file.bin";
        if (safe.length() > 90) safe = safe.substring(0, 90);
        return safe;
    }

    private String safeError(Exception e) {
        String message = e == null ? null : e.getMessage();
        return message == null || message.trim().isEmpty() ? "ошибка соединения" : message;
    }
}
