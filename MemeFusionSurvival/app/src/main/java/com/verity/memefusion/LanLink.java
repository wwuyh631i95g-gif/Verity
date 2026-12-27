package com.verity.memefusion;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Enumeration;

/** Small same-Wi-Fi co-op link. The room code is HOST_IP:PORT. */
public final class LanLink {
    private static final int PORT = 43777;
    private volatile Socket socket;
    private volatile ServerSocket server;
    private volatile float peerX = 250, peerY = 430;
    private volatile int peerHp = 5;
    private volatile boolean connected;
    private BufferedWriter writer;

    public String startHost() throws Exception {
        server = new ServerSocket(PORT);
        Thread t = new Thread(() -> {
            try {
                Socket s = server.accept();
                attach(s);
            } catch (Exception ignored) { }
        }, "meme-lan-host");
        t.setDaemon(true); t.start();
        return localIp() + ":" + PORT;
    }

    public void join(String roomCode) throws Exception {
        String[] parts = roomCode.trim().split(":");
        if (parts.length != 2) throw new IllegalArgumentException("Формат кода: IP:PORT");
        String host = parts[0].trim(); int port = Integer.parseInt(parts[1].trim());
        Socket s = new Socket(); s.connect(new java.net.InetSocketAddress(host, port), 7000);
        attach(s);
    }

    private void attach(Socket s) throws Exception {
        socket = s; connected = true;
        writer = new BufferedWriter(new OutputStreamWriter(s.getOutputStream()));
        Thread reader = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()))) {
                String line;
                while ((line = in.readLine()) != null) {
                    String[] a = line.split(",");
                    if (a.length >= 3) {
                        peerX = Float.parseFloat(a[0]);
                        peerY = Float.parseFloat(a[1]);
                        peerHp = Integer.parseInt(a[2]);
                    }
                }
            } catch (Exception ignored) { }
            connected = false;
        }, "meme-lan-reader");
        reader.setDaemon(true); reader.start();
    }

    public synchronized void send(float x, float y, int hp) {
        try {
            if (connected && writer != null) { writer.write(x + "," + y + "," + hp + "\n"); writer.flush(); }
        } catch (Exception ignored) { connected = false; }
    }

    public boolean isConnected() { return connected; }
    public float getPeerX() { return peerX; }
    public float getPeerY() { return peerY; }
    public int getPeerHp() { return peerHp; }

    public void close() {
        connected = false;
        try { if (socket != null) socket.close(); } catch (Exception ignored) { }
        try { if (server != null) server.close(); } catch (Exception ignored) { }
    }

    private String localIp() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress a = addresses.nextElement();
                    String ip = a.getHostAddress();
                    if (!a.isLoopbackAddress() && ip.indexOf(':') < 0 && ip.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) return ip;
                }
            }
        } catch (Exception ignored) { }
        return "0.0.0.0";
    }
}
