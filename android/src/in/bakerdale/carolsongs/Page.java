package in.bakerdale.carolsongs;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The carol book page: checks it is complete, saves it, and downloads a newer one. */
final class Page {
    private static final Pattern BUILD = Pattern.compile("<meta name=\"app-build\" content=\"(\\d{1,15})\">");
    private static final int MIN = 100000, MAX = 8000000;

    private Page() {}

    /** Build number of a complete page, or 0 for anything damaged or unexpected. */
    static long build(byte[] b) {
        if (b == null || b.length < MIN || b.length > MAX) return 0;
        try {
            String s = new String(b, "UTF-8");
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
            if (c.getResponseCode() != 200) return null;
            byte[] b = readAll(c.getInputStream());
            if (build(b) == 0) return null;
            tag[0] = c.getHeaderField("ETag");
            return b;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
