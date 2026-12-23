package com.verity.aethernet;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.Enumeration;

public final class AetherNodeServer {
    private static final int PORT = 8787;
    private static final long MAX_UPLOAD = 50L * 1024L * 1024L;
    private final File storageDir;
    private final String token;
    private volatile boolean running = false;
    private volatile ServerSocket serverSocket;
    private Thread worker;

    public AetherNodeServer(File storageDir) {
        this.storageDir = storageDir;
        byte[] random = new byte[12];
        new SecureRandom().nextBytes(random);
        this.token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    public synchronized boolean start() {
        if (running) return true;
        if (!storageDir.exists() && !storageDir.mkdirs()) return false;
        running = true;
        worker = new Thread(this::serveLoop, "AetherNet-Local-Node");
        worker.setDaemon(true);
        worker.start();
        return true;
    }

    public synchronized void stop() {
        running = false;
        ServerSocket current = serverSocket;
        serverSocket = null;
        if (current != null) {
            try { current.close(); } catch (Exception ignored) {}
        }
    }

    public boolean isRunning() {
        return running && serverSocket != null && !serverSocket.isClosed();
    }

    public File getStorageDir() {
        if (!storageDir.exists()) storageDir.mkdirs();
        return storageDir;
    }

    public String getLanUrl() {
        String ip = findLanIp();
        if (ip == null) return null;
        return "http://" + ip + ":" + PORT + "/a/" + token + "/";
    }

    public String getLoopbackUrl() {
        return "http://127.0.0.1:" + PORT + "/a/" + token + "/";
    }

    private void serveLoop() {
        try {
            ServerSocket server = new ServerSocket();
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(PORT));
            serverSocket = server;
            while (running) {
                try {
                    Socket client = server.accept();
                    client.setSoTimeout(12000);
                    Thread handler = new Thread(() -> handle(client), "AetherNet-Client");
                    handler.setDaemon(true);
                    handler.start();
                } catch (Exception e) {
                    if (running) { /* allow the accept loop to retry */ }
                }
            }
        } catch (Exception e) {
            running = false;
        } finally {
            ServerSocket current = serverSocket;
            serverSocket = null;
            if (current != null) try { current.close(); } catch (Exception ignored) {}
        }
    }

    private void handle(Socket socket) {
        try (Socket client = socket) {
            if (!isLocalClient(client.getInetAddress())) {
                sendText(client.getOutputStream(), 403, "Forbidden", "Доступ разрешён только из локальной сети.");
                return;
            }
            BufferedInputStream in = new BufferedInputStream(client.getInputStream());
            ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
            int state = 0;
            while (headerBytes.size() < 16384) {
                int b = in.read();
                if (b < 0) return;
                headerBytes.write(b);
                if ((state == 0 || state == 2) && b == '\r') state++;
                else if ((state == 1 || state == 3) && b == '\n') state++;
                else state = (b == '\r') ? 1 : 0;
                if (state == 4) break;
            }
            String header = new String(headerBytes.toByteArray(), StandardCharsets.ISO_8859_1);
            String[] lines = header.split("\\r\\n");
            if (lines.length == 0) return;
            String[] first = lines[0].split(" ");
            if (first.length < 2) {
                sendText(client.getOutputStream(), 400, "Bad Request", "Некорректный запрос.");
                return;
            }
            String method = first[0].toUpperCase();
            String path = first[1];
            int contentLength = 0;
            for (String line : lines) {
                if (line.toLowerCase().startsWith("content-length:")) {
                    try { contentLength = Integer.parseInt(line.substring(line.indexOf(':') + 1).trim()); }
                    catch (Exception ignored) {}
                }
            }
            if (contentLength < 0 || contentLength > MAX_UPLOAD) {
                sendText(client.getOutputStream(), 413, "Payload Too Large", "Файл превышает лимит 50 МБ.");
                return;
            }
            String prefix = "/a/" + token + "/";
            if (!path.startsWith(prefix)) {
                sendText(client.getOutputStream(), 404, "Not Found", "Узел AetherNet не найден.");
                return;
            }
            String route = path.substring(prefix.length());
            if ("GET".equals(method) && (route.isEmpty() || route.equals("health"))) {
                if (route.equals("health")) sendText(client.getOutputStream(), 200, "OK", "AetherNet node online");
                else sendText(client.getOutputStream(), 200, "OK", indexHtml());
                return;
            }
            if ("GET".equals(method) && route.startsWith("files/")) {
                String name = safeName(decode(route.substring(6)));
                File file = new File(storageDir, name);
                if (!file.isFile()) {
                    sendText(client.getOutputStream(), 404, "Not Found", "Файл не найден.");
                    return;
                }
                sendFile(client.getOutputStream(), file);
                return;
            }
            if (("PUT".equals(method) || "POST".equals(method)) && route.startsWith("upload/")) {
                String name = safeName(decode(route.substring(7)));
                if (name.isEmpty() || name.equals(".") || name.equals("..")) {
                    sendText(client.getOutputStream(), 400, "Bad Request", "Некорректное имя файла.");
                    return;
                }
                if (!storageDir.exists()) storageDir.mkdirs();
                File destination = uniqueFile(storageDir, name);
                try (FileOutputStream out = new FileOutputStream(destination)) {
                    byte[] buffer = new byte[8192];
                    int remaining = contentLength;
                    while (remaining > 0) {
                        int n = in.read(buffer, 0, Math.min(buffer.length, remaining));
                        if (n < 0) throw new IllegalStateException("Соединение прервано");
                        out.write(buffer, 0, n);
                        remaining -= n;
                    }
                }
                sendText(client.getOutputStream(), 201, "Created", "Файл добавлен в AetherNet: " + escape(destination.getName()));
                return;
            }
            sendText(client.getOutputStream(), 404, "Not Found", "Неизвестный адрес AetherNet.");
        } catch (Exception ignored) {
            // Client disconnects and malformed requests are isolated per connection.
        }
    }

    private String indexHtml() {
        File[] files = storageDir.listFiles();
        StringBuilder rows = new StringBuilder();
        if (files != null) {
            for (File file : files) {
                if (!file.isFile()) continue;
                String name = file.getName();
                rows.append("<a class='file' href='files/").append(escape(urlEncode(name))).append("'>")
                    .append("<span>").append(escape(name)).append("</span><small>")
                    .append(file.length() / 1024).append(" KB · скачать</small></a>");
            }
        }
        if (rows.length() == 0) rows.append("<p class='muted'>Пока нет опубликованных файлов. Добавь их в приложении AetherNet.</p>");
        return "<!doctype html><html lang='ru'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<title>AetherNet</title><style>*{box-sizing:border-box}body{margin:0;padding:24px;background:#071321;color:#eef8fa;font:16px sans-serif}"
            + "main{max-width:760px;margin:20px auto;padding:24px;border:1px solid #477f89;border-radius:22px;background:#122a3c}"
            + "h1{color:#57e1d2}p{line-height:1.55}.muted{color:#a1b9c6}.file{display:flex;justify-content:space-between;gap:12px;padding:14px;margin:8px 0;border-radius:12px;background:#203d52;color:#eafafa;text-decoration:none;overflow-wrap:anywhere}"
            + "small{color:#71dfd2;white-space:nowrap}button{background:#57e1d2;color:#09202b;border:0;padding:12px 16px;border-radius:12px;font-weight:bold}input{color:white;max-width:100%}</style></head>"
            + "<body><main><p style='letter-spacing:.18em;color:#57e1d2'>VERITY / DISTRIBUTED WEB</p><h1>AetherNet</h1>"
            + "<p>Локальный узел активен. Эти материалы размещены на устройстве владельца и доступны участникам той же локальной сети.</p>"
            + "<h2>Библиотека</h2>" + rows
            + "<h2>Загрузить файл на этот узел</h2><input id='f' type='file'><button onclick='send()'>Загрузить</button><p id='s' class='muted'></p>"
            + "<script>async function send(){let f=document.getElementById('f').files[0];if(!f)return;let s=document.getElementById('s');s.textContent='Загрузка…';try{let r=await fetch('upload/'+encodeURIComponent(f.name),{method:'PUT',body:f});s.textContent=await r.text();if(r.ok)setTimeout(()=>location.reload(),900)}catch(e){s.textContent='Не удалось подключиться к узлу'}}</script>"
            + "<p class='muted'>AetherNet 1.0 · local node · порт " + PORT + "</p></main></body></html>";
    }

    private void sendFile(OutputStream out, File file) throws Exception {
        String type = contentType(file.getName());
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: " + type + "\r\nContent-Length: " + file.length()
                + "\r\nContent-Disposition: inline; filename*=UTF-8''" + urlEncode(file.getName())
                + "\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        }
        out.flush();
    }

    private void sendText(OutputStream out, int code, String label, String body) throws Exception {
        byte[] data = ("<!doctype html><meta charset='utf-8'><pre>" + body + "</pre>").getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 " + code + " " + label + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "
                + data.length + "\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(data);
        out.flush();
    }

    private boolean isLocalClient(InetAddress address) {
        return address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress();
    }

    private String findLanIp() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            java.util.List<NetworkInterface> list = Collections.list(interfaces);
            // Prefer Wi-Fi / hotspot interfaces; a cellular private address is not a LAN address peers can dial.
            Collections.sort(list, (a, b) -> Integer.compare(interfaceRank(a.getName()), interfaceRank(b.getName())));
            for (NetworkInterface ni : list) {
                String name = ni.getName().toLowerCase();
                if (interfaceRank(name) >= 10 || !ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress address : Collections.list(ni.getInetAddresses())) {
                    if (!address.isLoopbackAddress() && address.isSiteLocalAddress()
                            && address.getHostAddress().indexOf(':') < 0) return address.getHostAddress();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private int interfaceRank(String name) {
        String n = name == null ? "" : name.toLowerCase();
        if (n.equals("wlan0") || n.startsWith("wlan")) return 0;
        if (n.equals("ap0") || n.startsWith("softap") || n.startsWith("swlan")) return 1;
        if (n.startsWith("p2p")) return 2;
        return 10;
    }

    private File uniqueFile(File dir, String name) {
        File file = new File(dir, name);
        if (!file.exists()) return file;
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
        int i = 2;
        while (file.exists()) file = new File(dir, base + "_" + i++ + ext);
        return file;
    }

    private String safeName(String name) {
        String safe = name == null ? "" : name.replaceAll("[^a-zA-Z0-9а-яА-Я._ -]", "_");
        safe = safe.replace("..", "_").replace("/", "_").replace("\\", "_").trim();
        if (safe.length() > 90) safe = safe.substring(0, 90);
        return safe;
    }

    private String decode(String value) {
        try { return URLDecoder.decode(value, "UTF-8"); } catch (Exception e) { return value; }
    }

    private String urlEncode(String value) {
        try { return URLEncoder.encode(value, "UTF-8").replace("+", "%20"); } catch (Exception e) { return value; }
    }

    private String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html") || n.endsWith(".htm")) return "text/html; charset=utf-8";
        if (n.endsWith(".mht") || n.endsWith(".mhtml")) return "multipart/related";
        if (n.endsWith(".txt") || n.endsWith(".md")) return "text/plain; charset=utf-8";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".gif")) return "image/gif";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".pdf")) return "application/pdf";
        if (n.endsWith(".mp4")) return "video/mp4";
        if (n.endsWith(".mp3")) return "audio/mpeg";
        return "application/octet-stream";
    }
}
