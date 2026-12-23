package com.verity.aethernet;

import android.content.Context;

import com.wireguard.android.backend.Backend;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * WireGuard client for a private server the user owns or is authorized to use.
 * Profiles are stored only in this app's private files directory.
 */
public final class WireGuardProfileManager {
    private final Context context;
    private final Backend backend;
    private final File profileDir;
    private volatile File activeProfile;

    private final Tunnel tunnel = new Tunnel() {
        @Override public String getName() { return "aether-private"; }
        @Override public void onStateChange(State newState) { }
    };

    public WireGuardProfileManager(Context context) {
        this.context = context.getApplicationContext();
        this.profileDir = new File(this.context.getFilesDir(), "aethernet/wireguard");
        if (!profileDir.exists()) profileDir.mkdirs();
        this.backend = new GoBackend(this.context);
    }

    public File importProfile(String displayName, InputStream input) throws Exception {
        if (input == null) throw new IllegalArgumentException("Файл конфигурации пуст.");
        File temporary = File.createTempFile("wg_import_", ".conf", profileDir);
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            byte[] buffer = new byte[8192];
            int n;
            long total = 0;
            while ((n = input.read(buffer)) != -1) {
                total += n;
                if (total > 256 * 1024) throw new IllegalArgumentException("Конфигурация превышает 256 КБ.");
                out.write(buffer, 0, n);
            }
        }
        try (FileInputStream in = new FileInputStream(temporary)) {
            Config config = Config.parse(in);
            if (config.getPeers().isEmpty()) throw new IllegalArgumentException("В профиле нет серверного Peer.");
        } catch (Exception e) {
            temporary.delete();
            throw e;
        }

        String safe = safeName(displayName);
        if (!safe.toLowerCase().endsWith(".conf")) safe += ".conf";
        File target = uniqueFile(safe);
        if (!temporary.renameTo(target)) {
            try (FileInputStream in = new FileInputStream(temporary);
                 FileOutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            }
            temporary.delete();
        }
        return target;
    }

    public List<File> getProfiles() {
        File[] files = profileDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".conf"));
        List<File> result = new ArrayList<>();
        if (files != null) {
            result.addAll(Arrays.asList(files));
            result.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        }
        return result;
    }

    public synchronized void connect(File profile) throws Exception {
        if (profile == null || !profile.isFile()) throw new IllegalArgumentException("Профиль не найден.");
        Config config;
        try (FileInputStream in = new FileInputStream(profile)) {
            config = Config.parse(in);
        }
        backend.setState(tunnel, Tunnel.State.UP, config);
        activeProfile = profile;
    }

    public synchronized void disconnect() throws Exception {
        backend.setState(tunnel, Tunnel.State.DOWN, null);
        activeProfile = null;
    }

    public boolean isConnected() {
        try {
            return backend.getState(tunnel) == Tunnel.State.UP;
        } catch (Exception ignored) {
            return false;
        }
    }

    public String status() {
        if (!isConnected()) return "VPN отключён";
        File file = activeProfile;
        return file == null ? "WireGuard подключён" : "WireGuard подключён · " + file.getName();
    }

    public void deleteProfile(File profile) {
        if (profile != null && !profile.equals(activeProfile)) profile.delete();
    }

    public File getActiveProfile() {
        return activeProfile;
    }

    private File uniqueFile(String name) {
        File target = new File(profileDir, name);
        if (!target.exists()) return target;
        String base = name.substring(0, name.length() - 5);
        int i = 2;
        while (target.exists()) target = new File(profileDir, base + "_" + i++ + ".conf");
        return target;
    }

    private String safeName(String value) {
        String safe = value == null ? "private-vpn" : value.replaceAll("[^a-zA-Z0-9а-яА-Я._ -]", "_").trim();
        safe = safe.replace("..", "_").replace("/", "_").replace("\\", "_");
        if (safe.isEmpty()) safe = "private-vpn";
        if (safe.length() > 55) safe = safe.substring(0, 55);
        return safe;
    }
}
