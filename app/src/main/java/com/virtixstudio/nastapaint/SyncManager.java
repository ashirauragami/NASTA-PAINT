package com.virtixstudio.nastapaint;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pDevice;
import android.net.wifi.p2p.WifiP2pDeviceList;
import android.net.wifi.p2p.WifiP2pInfo;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Synchronisation d'un projet entre deux appareils en Wi-Fi Direct (sans internet). */
class SyncManager {
    interface Listener {
        void onStatus(boolean connected);
        void onReceived(String type, String folder, File zip);
    }

    private static final int PORT = 8988;
    private static SyncManager inst;

    static synchronized SyncManager get(Context c) {
        if (inst == null) inst = new SyncManager(c.getApplicationContext());
        return inst;
    }

    private final Context app;
    private final ProjectStore store;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Activity cur;
    private Listener listener;
    private WifiP2pManager manager;
    private WifiP2pManager.Channel channel;
    private final List<WifiP2pDevice> peers = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private Socket socket;
    private ServerSocket server;
    private DataOutputStream out;
    private volatile boolean connected = false;
    private boolean busy = false;

    private SyncManager(Context app) {
        this.app = app;
        this.store = new ProjectStore(app);
    }

    void bind(Activity a, Listener l) { cur = a; listener = l; }

    void unbind(Activity a) {
        if (cur == a) { cur = null; listener = null; }
    }

    boolean isConnected() { return connected; }

    private void toast(String m) {
        ui.post(() -> Toast.makeText(app, m, Toast.LENGTH_SHORT).show());
    }

    private void status(boolean c) {
        ui.post(() -> { if (listener != null) listener.onStatus(c); });
    }

    private boolean ensurePermissions() {
        String p = Build.VERSION.SDK_INT >= 33
                ? "android.permission.NEARBY_WIFI_DEVICES"
                : android.Manifest.permission.ACCESS_FINE_LOCATION;
        if (cur.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true;
        cur.requestPermissions(new String[]{p}, 77);
        toast("Autorise l'accès, puis touche de nouveau l'icône");
        return false;
    }

    private boolean init() {
        if (manager != null) return true;
        manager = (WifiP2pManager) app.getSystemService(Context.WIFI_P2P_SERVICE);
        if (manager == null) {
            toast("Wi-Fi Direct indisponible sur cet appareil");
            return false;
        }
        channel = manager.initialize(app, Looper.getMainLooper(), null);
        BroadcastReceiver r = new BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            @Override
            public void onReceive(Context c, Intent i) {
                String act = i.getAction();
                if (WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(act)) {
                    manager.requestPeers(channel, list -> showPeers(list));
                } else if (WifiP2pManager.WIFI_P2P_CONNECTION_STATE_CHANGED_ACTION.equals(act)) {
                    manager.requestConnectionInfo(channel, info -> onInfo(info));
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION);
        f.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_STATE_CHANGED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_EXPORTED);
        else app.registerReceiver(r, f);
        return true;
    }

    @SuppressLint("MissingPermission")
    void openDialog() {
        if (cur == null || !ensurePermissions() || !init()) return;
        peers.clear();
        labels.clear();
        adapter = new ArrayAdapter<>(cur, android.R.layout.simple_list_item_1, labels);
        ListView lv = new ListView(cur);
        lv.setAdapter(adapter);
        AlertDialog.Builder b = new AlertDialog.Builder(cur)
                .setTitle(connected ? "Partenaire connecté" : "Choisis ton partenaire")
                .setView(lv)
                .setNegativeButton("Fermer", null);
        if (connected) b.setNeutralButton("Déconnecter", (d, w) -> disconnect());
        final AlertDialog dlg = b.show();
        lv.setOnItemClickListener((p, v, i, id) -> {
            if (i < peers.size()) connect(peers.get(i));
            dlg.dismiss();
        });
        manager.discoverPeers(channel, new WifiP2pManager.ActionListener() {
            @Override public void onSuccess() { }
            @Override public void onFailure(int reason) {
                toast("Recherche impossible : active le Wi-Fi");
            }
        });
        manager.requestPeers(channel, l -> showPeers(l));
    }

    private void showPeers(WifiP2pDeviceList list) {
        peers.clear();
        labels.clear();
        for (WifiP2pDevice d : list.getDeviceList()) {
            peers.add(d);
            labels.add(String.valueOf(d.deviceName) + (d.status == WifiP2pDevice.CONNECTED ? " (connecté)" : ""));
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    @SuppressLint("MissingPermission")
    private void connect(WifiP2pDevice d) {
        WifiP2pConfig cfg = new WifiP2pConfig();
        cfg.deviceAddress = d.deviceAddress;
        manager.connect(channel, cfg, new WifiP2pManager.ActionListener() {
            @Override public void onSuccess() {
                toast("Connexion en cours : l'autre appareil doit accepter");
            }
            @Override public void onFailure(int reason) {
                toast("Connexion refusée ou impossible");
            }
        });
    }

    private synchronized void onInfo(WifiP2pInfo info) {
        if (info == null || !info.groupFormed) {
            if (connected || busy) closeSocket();
            return;
        }
        if (busy) return;
        busy = true;
        if (info.isGroupOwner) {
            new Thread(() -> {
                try {
                    ServerSocket ss = new ServerSocket();
                    ss.setReuseAddress(true);
                    ss.bind(new InetSocketAddress(PORT));
                    server = ss;
                    Socket s = ss.accept();
                    ss.close();
                    attach(s);
                } catch (IOException e) {
                    closeSocket();
                }
            }).start();
        } else {
            final String host = info.groupOwnerAddress.getHostAddress();
            new Thread(() -> {
                for (int t = 0; t < 15; t++) {
                    try {
                        Socket s = new Socket();
                        s.connect(new InetSocketAddress(host, PORT), 3000);
                        attach(s);
                        return;
                    } catch (IOException e) {
                        try { Thread.sleep(700); } catch (InterruptedException x) { return; }
                    }
                }
                toast("Impossible de joindre le partenaire");
                closeSocket();
            }).start();
        }
    }

    private void attach(Socket s) throws IOException {
        DataOutputStream o = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        synchronized (this) {
            socket = s;
            out = o;
            connected = true;
        }
        status(true);
        toast("Partenaire connecté");
        try {
            while (true) {
                String type = in.readUTF();
                String folder = in.readUTF();
                long len = in.readLong();
                File f = new File(app.getCacheDir(), "sync_in_" + System.nanoTime() + ".zip");
                try (FileOutputStream fo = new FileOutputStream(f)) {
                    byte[] buf = new byte[16384];
                    long left = len;
                    while (left > 0) {
                        int n = in.read(buf, 0, (int) Math.min(buf.length, left));
                        if (n < 0) throw new EOFException();
                        fo.write(buf, 0, n);
                        left -= n;
                    }
                }
                final Listener l = listener;
                if (l == null) { f.delete(); continue; }
                ui.post(() -> l.onReceived(type, folder, f));
            }
        } catch (IOException e) {
            // connexion terminée
        } finally {
            closeSocket();
        }
    }

    private synchronized void closeSocket() {
        boolean was = connected;
        connected = false;
        busy = false;
        try { if (socket != null) socket.close(); } catch (IOException e) { }
        try { if (server != null) server.close(); } catch (IOException e) { }
        socket = null;
        server = null;
        out = null;
        if (was) {
            status(false);
            toast("Partenaire déconnecté");
        }
    }

    private void disconnect() {
        closeSocket();
        if (manager != null) manager.removeGroup(channel, null);
    }

    /** Envoie le projet complet (dossier zippé) au partenaire. */
    void send(Project p) {
        if (!connected || out == null) { toast("Pas de partenaire connecté"); return; }
        final File dir = store.projectDir(p);
        final String type = p.type;
        final String folder = p.folder;
        new Thread(() -> {
            File zip = new File(app.getCacheDir(), "sync_out.zip");
            try {
                zipDir(dir, zip);
                synchronized (SyncManager.this) {
                    if (out == null) throw new IOException("connexion fermée");
                    out.writeUTF(type);
                    out.writeUTF(folder);
                    out.writeLong(zip.length());
                    try (FileInputStream fi = new FileInputStream(zip)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = fi.read(buf)) > 0) out.write(buf, 0, n);
                    }
                    out.flush();
                }
                toast("Projet envoyé");
            } catch (IOException e) {
                toast("Envoi impossible : " + e.getMessage());
            } finally {
                zip.delete();
            }
        }).start();
    }

    /** Remplace le projet local par celui reçu, après une copie de sécurité. */
    void apply(String type, String folder, File zip) throws IOException {
        if (folder.isEmpty() || folder.contains("/") || folder.contains("\\") || folder.contains("..")) {
            throw new IOException("nom de projet invalide");
        }
        Project t = new Project();
        t.type = type;
        t.folder = folder;
        File dir = store.projectDir(t);
        if (dir.exists()) {
            File bak = new File(app.getFilesDir(), "sync_backup/" + folder + ".zip");
            bak.getParentFile().mkdirs();
            zipDir(dir, bak);
            deleteRec(dir);
        }
        dir.mkdirs();
        String base = dir.getCanonicalPath() + File.separator;
        try (ZipInputStream zi = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))) {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                File f = new File(dir, e.getName());
                if (!f.getCanonicalPath().startsWith(base)) continue;
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                try (FileOutputStream fo = new FileOutputStream(f)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = zi.read(buf)) > 0) fo.write(buf, 0, n);
                }
            }
        }
    }

    private static void zipDir(File dir, File zip) throws IOException {
        try (ZipOutputStream zo = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zip)))) {
            addDir(zo, dir, "");
        }
    }

    private static void addDir(ZipOutputStream zo, File dir, String prefix) throws IOException {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) { addDir(zo, f, prefix + f.getName() + "/"); continue; }
            zo.putNextEntry(new ZipEntry(prefix + f.getName()));
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) zo.write(buf, 0, n);
            }
            zo.closeEntry();
        }
    }

    private static void deleteRec(File f) {
        File[] fs = f.listFiles();
        if (fs != null) for (File c : fs) deleteRec(c);
        f.delete();
    }
}
