package app.steel;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Reads and answers address lookups (DNS in IPv4 UDP packets). No Android code here. */
class Dns {
    static final Set<String> ADS = new HashSet<String>(Arrays.asList("doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "googletagservices.com", "admob.com", "unityads.unity3d.com", "applovin.com", "applvn.com", "vungle.com", "adcolony.com", "chartboost.com",
        "ironsrc.com", "ironsrc.mobi", "supersonicads.com", "mopub.com", "inmobi.com", "startapp.com", "startappservice.com", "an.facebook.com",
        "pangle.io", "pangleglobal.com", "tapjoy.com", "tapjoyads.com", "fyber.com", "inner-active.mobi", "smaato.net", "bidmachine.io",
        "mintegral.com", "rayjump.com", "liftoff.io", "moloco.com", "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "amazon-adsystem.com",
        "pubmatic.com", "rubiconproject.com", "openx.net", "adnxs.com", "casalemedia.com", "propellerads.com", "popads.net", "popcash.net",
        "adsterra.com", "an.yandex.ru", "mobfox.com", "ogury.com", "presage.io", "hisavana.com", "digitalturbine.com", "smartadserver.com",
        "3lift.com", "bidswitch.net", "adform.net", "teads.tv", "exoclick.com", "juicyads.com", "trafficjunky.net", "media.net"));

    static boolean isAd(String host) {
        for (String h = host; ; ) {
            if (ADS.contains(h)) return true;
            int i = h.indexOf('.');
            if (i < 0) return false;
            h = h.substring(i + 1);
        }
    }

    static int u16(byte[] b, int i) { return (b[i] & 255) << 8 | b[i + 1] & 255; }
    private static void put(byte[] b, int i, int v) { b[i] = (byte) (v >> 8); b[i + 1] = (byte) v; }

    /** The lookup inside a packet, or null if it is anything else. */
    static byte[] query(byte[] p, int len) {
        if (len < 28 || (p[0] >> 4 & 15) != 4 || p[9] != 17 || (u16(p, 6) & 0x3fff) != 0) return null;
        int ih = (p[0] & 15) * 4;
        if (ih < 20 || len < ih + 8 + 12 || u16(p, ih + 2) != 53) return null;
        int end = ih + u16(p, ih + 4);
        if (end > len || end < ih + 20) return null;
        return Arrays.copyOfRange(p, ih + 8, end);
    }

    /** End of the first question, or -1. Fills the name when sb is given. */
    private static int question(byte[] q, StringBuilder sb) {
        if (q.length < 17 || u16(q, 4) != 1) return -1;
        int i = 12;
        while (true) {
            if (i >= q.length) return -1;
            int n = q[i] & 255;
            if (n == 0) break;
            if (n > 63 || i + 1 + n >= q.length) return -1;
            if (sb != null) {
                if (sb.length() > 0) sb.append('.');
                for (int k = 1; k <= n; k++) sb.append((char) (q[i + k] & 255));
            }
            i += n + 1;
        }
        return i + 5 <= q.length ? i + 5 : -1;
    }

    static String host(byte[] q) {
        StringBuilder sb = new StringBuilder();
        return question(q, sb) < 0 ? "" : sb.toString().toLowerCase(java.util.Locale.US);
    }

    /** "No such address". */
    static byte[] refuse(byte[] q) {
        byte[] r = Arrays.copyOf(q, question(q, null));
        put(r, 2, 0x8183 & ~0x0100 | u16(q, 2) & 0x0100);
        put(r, 6, 0); put(r, 8, 0); put(r, 10, 0);
        return r;
    }

    /** Wraps an answer so it goes back to whoever sent the packet. */
    static byte[] reply(byte[] p, byte[] dns) {
        int ih = (p[0] & 15) * 4;
        byte[] r = new byte[28 + dns.length];
        r[0] = 0x45; put(r, 2, r.length); put(r, 6, 0x4000); r[8] = 64; r[9] = 17;
        System.arraycopy(p, 16, r, 12, 4); System.arraycopy(p, 12, r, 16, 4);
        put(r, 10, sum(r, 0, 20, 0));
        System.arraycopy(p, ih + 2, r, 20, 2); System.arraycopy(p, ih, r, 22, 2);
        put(r, 24, 8 + dns.length);
        System.arraycopy(dns, 0, r, 28, dns.length);
        int c = sum(r, 20, 8 + dns.length, 17 + 8 + dns.length + u16(r, 12) + u16(r, 14) + u16(r, 16) + u16(r, 18));
        put(r, 26, c == 0 ? 0xffff : c);
        return r;
    }

    static int sum(byte[] b, int off, int len, long s) {
        for (int i = 0; i < len; i += 2) s += (b[off + i] & 255) << 8 | (i + 1 < len ? b[off + i + 1] & 255 : 0);
        while (s >> 16 != 0) s = (s & 0xffff) + (s >> 16);
        return (int) ~s & 0xffff;
    }
}
