package in.bakerdale.carolsongs;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The carol book page: checks it is complete, saves it, and downloads a newer one. */
final class Page {
    private static final Pattern BUILD = Pattern.compile("<meta name=\"app-build\" content=\"(\\d{1,15})\">");
    private static final int MIN = 100000, MAX = 8000000;

    /** Only pages signed with the matching private key, which is kept off the website, are accepted as updates. */
    private static final String KEY = "3059301306072a8648ce3d020106082a8648ce3d0301070342000432edf2f52e9304c2e59f85e57012792a8f51a446275c4dc818296349c42600ffd24b9e441740d90015f508756c8e9c1e2b1170a321f1f929ce795fdedcc9430d";
    private static final String MARK = "<!--sig:";

    /** What happened to the last download, for the phone's log. */
    static volatile String last = "";

    private Page() {}

    /** Build number of a page whose signature is right, or 0. */
    static long signedBuild(byte[] b) {
        return signedBuild(b, KEY);
    }

    static long signedBuild(byte[] b, String key) {
        try {
            if (b == null || b.length < MIN || b.length > MAX) return 0;
            int from = b.length - 300;
            String tail = new String(b, from, 300, "ISO-8859-1");
            int at = tail.lastIndexOf(MARK), end = tail.lastIndexOf("-->");
            if (at < 0 || end < at || !tail.substring(end + 3).trim().isEmpty()) return 0;
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(hex(key))));
            s.update(b, 0, from + at);
            return s.verify(hex(tail.substring(at + MARK.length(), end))) ? build(b) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private static byte[] hex(String h) {
        if (h.length() % 2 != 0) throw new IllegalArgumentException();
        byte[] out = new byte[h.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(h.substring(2 * i, 2 * i + 2), 16);
        return out;
    }

    /** Build number of a complete page, or 0 for anything damaged or unexpected. */
    static long build(byte[] b) {
        if (b == null || b.length < MIN || b.length > MAX) return 0;
        try {
            String s = new String(b, "UTF-8");
            int sig = s.lastIndexOf(MARK);
            if (sig > 0) s = s.substring(0, sig);
            if (!s.startsWith("<!DOCTYPE html>") || !s.trim().endsWith("</html>") || !s.contains("\n#end\n")) return 0;
            Matcher m = BUILD.matcher(s);
            return m.find() ? Long.parseLong(m.group(1)) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    static byte[] readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > MAX) throw new IOException("too big");
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    static byte[] read(File f) {
        try {
            return f.exists() ? readAll(new FileInputStream(f)) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Writes beside the old file and swaps, so a phone switched off midway keeps the old page. */
    static boolean save(File f, byte[] b) {
        File tmp = new File(f.getPath() + ".tmp");
        try {
            FileOutputStream out = new FileOutputStream(tmp);
            try { out.write(b); out.getFD().sync(); } finally { out.close(); }
            return tmp.renameTo(f);
        } catch (IOException e) {
            tmp.delete();
            return false;
        }
    }

    /** Downloads the page. Null when there is no internet, nothing new, or a wrong answer. tag[0] is updated on success. */
    static byte[] fetch(String url, String[] tag) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            if (tag[0] != null) c.setRequestProperty("If-None-Match", tag[0]);
            int code = c.getResponseCode();
            last = code == 304 ? "no change" : "server answered " + code;
            if (code != 200) return null;
            byte[] b = readAll(c.getInputStream());
            long build = signedBuild(b);
            last = build == 0 ? "REFUSED: damaged, or not signed by the publisher" : "genuine page, build " + build;
            if (build == 0) return null;
            tag[0] = c.getHeaderField("ETag");
            return b;
        } catch (Exception e) {
            last = "could not download: " + e.getClass().getSimpleName();
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
