package com.verity.fishfriend;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class LanFishTransfer {
    interface Listener {
        int getOwnedFishToken();
        int getFishSpecies();
        void onOffer(Offer offer);
        void onFishSent(int token);
        void onStatus(String message);
    }

    static final class Offer {
        final String deviceName;
        final InetAddress host;
        final int port;
        final int token;
        final int species;
        Offer(String name, InetAddress host, int port, int token, int species) {
            this.deviceName=name; this.host=host; this.port=port; this.token=token; this.species=species;
        }
    }

    private static final String SERVICE_TYPE = "_fishfriend._tcp.";
    private static final int TIMEOUT_MS = 1400;

    private final Context context;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newCachedThreadPool();
    private final Set<String> seen = new HashSet<>();

    private NsdManager nsd;
    private NsdManager.RegistrationListener registrationListener;
    private NsdManager.DiscoveryListener discoveryListener;
    private WifiManager.MulticastLock multicastLock;
    private ServerSocket serverSocket;
    private Thread serverThread;
    private String deviceId;
    private String serviceName;
    private boolean started = false;
    private boolean resolving = false;

    LanFishTransfer(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    synchronized void start() {
        if (started) return;
        started = true;
        try {
            deviceId = context.getSharedPreferences("fishfriend", Context.MODE_PRIVATE)
                    .getString("device_id", null);
            if (deviceId == null) {
                deviceId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
                context.getSharedPreferences("fishfriend", Context.MODE_PRIVATE)
                        .edit().putString("device_id", deviceId).apply();
            }
            serviceName = "FishFriend-" + deviceId;
            nsd = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
            if (nsd == null) {
                status("На этом телефоне недоступно обнаружение устройств по Wi-Fi.");
                return;
            }

            try {
                WifiManager wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wifi != null) {
                    multicastLock = wifi.createMulticastLock("FishFriendNsd");
                    multicastLock.setReferenceCounted(false);
                    multicastLock.acquire();
                }
            } catch (Exception ignored) { }

            serverSocket = new ServerSocket(0);
            serverSocket.setReuseAddress(true);
            startServer();

            NsdServiceInfo info = new NsdServiceInfo();
            info.setServiceName(serviceName);
            info.setServiceType(SERVICE_TYPE);
            info.setPort(serverSocket.getLocalPort());

            registrationListener = new NsdManager.RegistrationListener() {
                @Override public void onRegistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
                    status("Wi-Fi-передача недоступна (код " + errorCode + ").");
                }
                @Override public void onUnregistrationFailed(NsdServiceInfo serviceInfo, int errorCode) { }
                @Override public void onServiceRegistered(NsdServiceInfo serviceInfo) {
                    serviceName = serviceInfo.getServiceName();
                    status("Автопоиск рыбок в той же Wi-Fi-сети включён.");
                }
                @Override public void onServiceUnregistered(NsdServiceInfo serviceInfo) { }
            };
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, registrationListener);

            discoveryListener = new NsdManager.DiscoveryListener() {
                @Override public void onStartDiscoveryFailed(String serviceType, int errorCode) {
                    status("Не удалось начать поиск по Wi-Fi (код " + errorCode + ").");
                    try { nsd.stopServiceDiscovery(this); } catch (Exception ignored) { }
                }
                @Override public void onStopDiscoveryFailed(String serviceType, int errorCode) { }
                @Override public void onDiscoveryStarted(String serviceType) {
                    status("Ищем другой Fish Friend в этой Wi-Fi-сети…");
                }
                @Override public void onDiscoveryStopped(String serviceType) { }
                @Override public void onServiceFound(NsdServiceInfo serviceInfo) {
                    if (serviceInfo.getServiceName() != null
                            && serviceInfo.getServiceName().equals(serviceName)) return;
                    resolve(serviceInfo);
                }
                @Override public void onServiceLost(NsdServiceInfo serviceInfo) {
                    synchronized (seen) { seen.remove(serviceInfo.getServiceName()); }
                }
            };
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener);
        } catch (Exception e) {
            status("Автопередача по общей Wi-Fi-сети не запустилась: " + e.getMessage());
        }
    }

    private void resolve(NsdServiceInfo serviceInfo) {
        if (nsd == null || resolving) return;
        synchronized (seen) {
            if (serviceInfo.getServiceName() != null && seen.contains(serviceInfo.getServiceName())) return;
        }
        resolving = true;
        try {
            nsd.resolveService(serviceInfo, new NsdManager.ResolveListener() {
                @Override public void onResolveFailed(NsdServiceInfo serviceInfo, int errorCode) {
                    resolving = false;
                }
                @Override public void onServiceResolved(NsdServiceInfo resolved) {
                    resolving = false;
                    final String name = resolved.getServiceName();
                    if (name == null || name.equals(serviceName) || resolved.getHost() == null) return;
                    synchronized (seen) {
                        if (seen.contains(name)) return;
                        seen.add(name);
                    }
                    queryRemote(name, resolved.getHost(), resolved.getPort());
                }
            });
        } catch (Exception e) {
            resolving = false;
        }
    }

    private void queryRemote(String name, InetAddress host, int port) {
        io.execute(() -> {
            try (Socket socket = new Socket(host, port)) {
                socket.connect(new java.net.InetSocketAddress(host, port), TIMEOUT_MS);
                socket.setSoTimeout(TIMEOUT_MS);
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out.write("HELLO|" + deviceId + "\n");
                out.flush();
                String response = in.readLine();
                if (response == null || !response.startsWith("OFFER|")) return;
                String[] parts = response.split("\\|");
                if (parts.length < 3) return;
                int token = Integer.parseInt(parts[1]);
                int species = Integer.parseInt(parts[2]);
                if (token == 0 || token == listener.getOwnedFishToken()) return;
                Offer offer = new Offer(name, host, port, token, species);
                main.post(() -> listener.onOffer(offer));
            } catch (Exception ignored) { }
        });
    }

    void accept(Offer offer, java.util.function.Consumer<Boolean> result) {
        io.execute(() -> {
            boolean ok = false;
            try (Socket socket = new Socket()) {
                socket.connect(new java.net.InetSocketAddress(offer.host, offer.port), TIMEOUT_MS);
                socket.setSoTimeout(TIMEOUT_MS);
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out.write("ACCEPT|" + offer.token + "\n");
                out.flush();
                ok = "OK".equals(in.readLine());
            } catch (Exception ignored) { }
            boolean accepted = ok;
            main.post(() -> result.accept(accepted));
        });
    }

    private void startServer() {
        serverThread = new Thread(() -> {
            while (started && serverSocket != null && !serverSocket.isClosed()) {
                try {
                    Socket socket = serverSocket.accept();
                    socket.setSoTimeout(TIMEOUT_MS);
                    io.execute(() -> handleClient(socket));
                } catch (Exception e) {
                    if (started) status("Wi-Fi-соединение прервано.");
                    break;
                }
            }
        }, "FishFriend-LAN-Server");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    private void handleClient(Socket socket) {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
            String request = in.readLine();
            if (request == null) return;
            if (request.startsWith("HELLO|")) {
                int token = listener.getOwnedFishToken();
                if (token == 0) out.write("EMPTY\n");
                else out.write("OFFER|" + token + "|" + listener.getFishSpecies() + "\n");
                out.flush();
            } else if (request.startsWith("ACCEPT|")) {
                int token = Integer.parseInt(request.substring("ACCEPT|".length()).trim());
                boolean removed = listener.getOwnedFishToken() == token;
                if (removed) {
                    main.post(() -> listener.onFishSent(token));
                    out.write("OK\n");
                } else {
                    out.write("STALE\n");
                }
                out.flush();
            }
        } catch (Exception ignored) { }
    }

    private void status(String message) {
        main.post(() -> listener.onStatus(message));
    }

    synchronized void stop() {
        if (!started) return;
        started = false;
        try { if (nsd != null && discoveryListener != null) nsd.stopServiceDiscovery(discoveryListener); } catch (Exception ignored) { }
        try { if (nsd != null && registrationListener != null) nsd.unregisterService(registrationListener); } catch (Exception ignored) { }
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) { }
        try {
            if (multicastLock != null && multicastLock.isHeld()) multicastLock.release();
        } catch (Exception ignored) { }
        io.shutdownNow();
        synchronized (seen) { seen.clear(); }
    }
}
