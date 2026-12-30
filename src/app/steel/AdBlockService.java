package app.steel;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.system.OsConstants;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * On in Kid Mode only. The child's games are cut off from the internet, so adverts have nowhere to load from.
 * If every app is allowed online, it refuses address lookups for advert companies instead.
 */
public class AdBlockService extends VpnService {
    private volatile ParcelFileDescriptor tun;
    private volatile boolean cut;
    private ExecutorService pool;
    private List<InetAddress> servers = new ArrayList<InetAddress>();
    private long serversAt;

    static boolean allowed(Context c) { try { return prepare(c) == null; } catch (RuntimeException x) { return false; } }
    static void on(Context c) {
        try { if (allowed(c)) c.startService(new Intent(c, AdBlockService.class)); } catch (RuntimeException x) { android.util.Log.e("Steel", "adblock", x); }
    }
    static void off(Context c) {
        try { c.startService(new Intent(c, AdBlockService.class).setAction("off")); } catch (RuntimeException x) { android.util.Log.e("Steel", "adblock", x); }
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && "off".equals(i.getAction()) || !Store.get(this).kidOn()) { shut(); stopSelf(); return START_NOT_STICKY; }
        if (tun == null) open();
        return START_STICKY;
    }

    private void open() {
        try {
            Builder b = new Builder().setSession("Steel Kid Mode").setMtu(9000).setBlocking(true)
                .addAddress("10.111.222.1", 32).addDnsServer("10.111.222.2").addRoute("10.111.222.2", 32)
                .allowFamily(OsConstants.AF_INET).allowFamily(OsConstants.AF_INET6);
            try { Builder.class.getMethod("setMetered", boolean.class).invoke(b, false); } catch (Exception x) { /* before Android 10 */ }
            cut = offline(b);
            tun = b.establish();
        } catch (RuntimeException x) { tun = null; }
        if (tun == null) { stopSelf(); return; }
        pool = Executors.newFixedThreadPool(12);
        final ParcelFileDescriptor t = tun;
        final ExecutorService p = pool;
        new Thread(new Runnable() { @Override public void run() { read(t, p); } }, "steel-dns").start();
    }

    /** Puts only the offline apps behind this wall, with every route leading into it. */
    private boolean offline(Builder b) {
        int n = 0;
        for (String p : Store.get(this).kidOffline()) if (wall(b, p)) n++;
        if (n == 0) return false;
        wall(b, "com.android.vending");
        b.addAddress("fd00:7374:6565:6c::1", 128).addRoute("0.0.0.0", 0).addRoute("::", 0);
        return true;
    }

    private static boolean wall(Builder b, String pkg) {
        try { b.addAllowedApplication(pkg); return true; }
        catch (android.content.pm.PackageManager.NameNotFoundException x) { return false; } // not installed
    }

    private void read(ParcelFileDescriptor t, ExecutorService p) {
        FileInputStream in = new FileInputStream(t.getFileDescriptor());
        final FileOutputStream out = new FileOutputStream(t.getFileDescriptor());
        byte[] buf = new byte[9000];
        try {
            while (tun == t) {
                int n = in.read(buf);
                if (n <= 0) continue;
                final byte[] q = Dns.query(buf, n);
                if (q == null) continue;
                final byte[] pkt = Arrays.copyOf(buf, n);
                // Refusing at once lets a game carry on instead of waiting. Everything else from it is dropped above.
                if (cut || Dns.isAd(Dns.host(q))) { send(out, Dns.reply(pkt, Dns.refuse(q))); continue; }
                p.execute(new Runnable() { @Override public void run() {
                    byte[] a = ask(q);
                    if (a != null) try { send(out, Dns.reply(pkt, a)); } catch (IOException x) { /* closed */ }
                } });
            }
        } catch (IOException x) { /* closed */ } catch (RejectedExecutionException x) { /* closing */ }
    }

    private static void send(FileOutputStream out, byte[] b) throws IOException { synchronized (out) { out.write(b); } }

    /** The address servers of the Wi-Fi or mobile network the phone is really on. */
    private synchronized List<InetAddress> servers() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - serversAt < 5000 && !servers.isEmpty()) return servers;
        List<InetAddress> l = new ArrayList<InetAddress>();
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities c = cm.getNetworkCapabilities(n);
            LinkProperties p = cm.getLinkProperties(n);
            if (c == null || p == null || c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) || !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue;
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) l.addAll(0, p.getDnsServers()); else l.addAll(p.getDnsServers());
        }
        try { l.add(InetAddress.getByAddress(new byte[]{8, 8, 8, 8})); } catch (IOException x) { /* fixed address */ }
        serversAt = now;
        return servers = l;
    }

    private byte[] ask(byte[] q) {
        List<InetAddress> l = servers();
        for (int i = 0; i < Math.min(4, l.size()); i++) {
            // The last try is always the public server.
            InetAddress to = i == 3 ? l.get(l.size() - 1) : l.get(i);
            DatagramSocket s = null;
            try {
                s = new DatagramSocket();
                if (!protect(s)) continue;
                s.setSoTimeout(1500);
                s.send(new DatagramPacket(q, q.length, to, 53));
                DatagramPacket r = new DatagramPacket(new byte[8000], 8000);
                s.receive(r);
                if (r.getLength() >= 12 && Dns.u16(r.getData(), 0) == Dns.u16(q, 0)) return Arrays.copyOf(r.getData(), r.getLength());
            } catch (IOException x) { /* try the next one */ } finally { if (s != null) s.close(); }
        }
        return null;
    }

    private void shut() {
        ParcelFileDescriptor t = tun;
        tun = null;
        if (pool != null) pool.shutdownNow();
        if (t != null) try { t.close(); } catch (IOException x) { /* already closed */ }
    }

    @Override public void onRevoke() { shut(); super.onRevoke(); }
    @Override public void onDestroy() { shut(); super.onDestroy(); }
}
