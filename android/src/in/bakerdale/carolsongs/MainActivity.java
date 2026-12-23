package in.bakerdale.carolsongs;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Collections;

/**
 * Shows the carol book. The page always comes from the phone: the newest saved copy, or the one built into the app.
 * A newer page is downloaded quietly and used the next time the app is opened or returned to.
 */
public class MainActivity extends Activity {
    /** An address Android reserves for this use: page requests to it are answered from the phone. */
    private static final String HOME = "https://appassets.androidplatform.net/index.html";
    private static final String HOST = "https://appassets.androidplatform.net/";
    private static final String SITE = "https://paulalexpax.github.io/bakerdale-carols/index.html";

    private static final String TAG = "BakerdaleCarol";

    private WebView web;
    private SharedPreferences prefs;
    private File saved;
    private volatile byte[] page;
    private volatile long shown;
    private volatile boolean fromSaved;
    private volatile boolean checking;
    private long lastCheck;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("page", MODE_PRIVATE);
        saved = new File(getFilesDir(), "page.html");
        choosePage();
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setGeolocationEnabled(false);
        web.getSettings().setTextZoom(100);
        /* lets the page see which app is installed, so it can say when a newer one is ready */
        try {
            web.getSettings().setUserAgentString(web.getSettings().getUserAgentString()
                    + " BakerdaleCarol/" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (Exception e) { /* the page then treats the app as an old one */ }
        web.setWebViewClient(new Client());
        setContentView(web);
        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }

    /** Picks the newest complete page on the phone. */
    private void choosePage() {
        byte[] own = null;
        try { own = Page.readAll(getAssets().open("index.html")); } catch (Exception e) { /* always present */ }
        long ownBuild = Page.build(own);
        byte[] copy = Page.read(saved);
        long copyBuild = Page.signedBuild(copy);
        fromSaved = copyBuild > ownBuild && copyBuild != prefs.getLong("bad", 0);
        page = fromSaved ? copy : own;
        shown = fromSaved ? copyBuild : ownBuild;
    }

    private void useBuiltIn(long bad) {
        Log.w(TAG, "build " + bad + " did not show the songs; back to the built-in page");
        prefs.edit().putLong("bad", bad).putLong("ready", 0).apply();
        saved.delete();
        choosePage();
        web.reload();
    }

    @Override protected void onStart() {
        super.onStart();
        long ready = prefs.getLong("ready", 0);
        String url = web.getUrl();
        boolean atList = url != null && (url.equals(HOME) || url.equals(HOME + "#"));
        if (ready > shown && atList) {
            choosePage();
            web.reload();
        }
        check();
    }

    private void check() {
        if (checking || System.currentTimeMillis() - lastCheck < 600000) return;
        checking = true;
        lastCheck = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String[] tag = { prefs.getString("tag", null) };
                    byte[] b = Page.fetch(SITE, tag);
                    long build = Page.signedBuild(b);
                    Log.i(TAG, "update check: " + Page.last + " (showing " + shown + ")");
                    if (build == 0) return;
                    SharedPreferences.Editor e = prefs.edit().putString("tag", tag[0]);
                    if (build > shown && build != prefs.getLong("bad", 0)) {
                        if (!Page.save(saved, b)) return;
                        e.putLong("ready", build);
                        Log.i(TAG, "saved build " + build + " for next time");
                    }
                    e.apply();
                } finally {
                    checking = false;
                }
            }
        }).start();
    }

    private final class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            String url = r.getUrl().toString();
            if (!url.startsWith(HOST)) return null;
            boolean main = "/index.html".equals(r.getUrl().getPath());
            WebResourceResponse a = new WebResourceResponse(main ? "text/html" : "text/plain", "utf-8",
                new ByteArrayInputStream(main ? page : new byte[0]));
            a.setResponseHeaders(Collections.singletonMap("Cache-Control", "no-store"));
            if (!main) a.setStatusCodeAndReasonPhrase(404, "Not Found");
            return a;
        }

        @Override @SuppressWarnings("deprecation")
        public boolean shouldOverrideUrlLoading(WebView v, String url) {
            if (url.startsWith(HOST)) return false;
            if (!url.startsWith("https://")) return true; /* web links only: never calls, files or other apps' private links */
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "This phone could not open that link.", Toast.LENGTH_LONG).show();
            }
            return true;
        }

        /** If a downloaded page does not show the songs, go back to the built-in one and never use that page again. */
        @Override public void onPageFinished(WebView v, String url) {
            if (!fromSaved || !url.startsWith(HOME)) return;
            final long build = shown;
            v.postDelayed(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed() || !fromSaved || shown != build) return;
                    web.evaluateJavascript("document.querySelectorAll('#list .go').length>=50||(typeof view==='string'&&view!=='')", new ValueCallback<String>() {
                        @Override public void onReceiveValue(String ok) {
                            if (!"true".equals(ok) && fromSaved && shown == build) useBuiltIn(build);
                        }
                    });
                }
            }, 3000);
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
