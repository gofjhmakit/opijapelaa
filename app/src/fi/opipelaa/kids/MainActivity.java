package fi.opipelaa.kids;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import java.io.File;
import java.io.FileOutputStream;

/**
 * "Opi ja pelaa" — a tiny fullscreen WebView wrapper that shows the offline
 * Kids Hub from the SD card. No address bar, no tabs. Fully offline.
 */
public class MainActivity extends Activity {

    private WebView web;
    private static final String HUB_URL =
            "file:///storage/sdcard1/kids-hub/index.html";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        maybeCreateShortcut();
        // keep the screen awake while a child is using it
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // for the localStorage star counter
        s.setAllowFileAccess(true);
        s.setBuiltInZoomControls(false);
        s.setSupportZoom(false);
        try { s.setDatabasePath(getFilesDir().getPath()); } catch (Throwable t) {}

        // keep every link inside this WebView (never spawn the browser)
        web.setWebViewClient(new WebViewClient());

        // bridge so the drawing app can save a picture to the device gallery.
        // On API 16 every public method is exposed (no @JavascriptInterface needed);
        // the content is our own offline HTML so there is no untrusted-JS risk.
        web.addJavascriptInterface(new KidsDraw(this), "KidsDraw");

        // Default to the Hub; honor an incoming file:// link only if it points
        // into our own kids-hub folder (e.g. the old browser bookmark icon).
        String url = HUB_URL;
        try {
            Intent in = getIntent();
            if (in != null && in.getData() != null) {
                String d = in.getData().toString();
                if (d.indexOf("/storage/sdcard1/kids-hub") >= 0) url = d;
            }
        } catch (Throwable t) {}
        web.loadUrl(url);
        setContentView(web);
    }

    /** Add a labeled home-screen icon once (standard pre-Oreo mechanism). */
    private void maybeCreateShortcut() {
        SharedPreferences p = getSharedPreferences("app", MODE_PRIVATE);
        if (p.getBoolean("shortcut_made", false)) return;
        try {
            Intent launch = new Intent(this, MainActivity.class);
            launch.setAction(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LAUNCHER);

            Intent sc = new Intent();
            sc.putExtra(Intent.EXTRA_SHORTCUT_INTENT, launch);
            sc.putExtra(Intent.EXTRA_SHORTCUT_NAME, "Opi ja pelaa");
            sc.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(this, R.drawable.ic_launcher));
            sc.putExtra("duplicate", false);
            sc.setAction("com.android.launcher.action.INSTALL_SHORTCUT");
            sendBroadcast(sc);

            p.edit().putBoolean("shortcut_made", true).commit();
        } catch (Throwable t) {
            // ignore: app still works from the app drawer
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    /** Writes a PNG data-URL from the drawing app to the SD card's Pictures folder
     *  and asks the media scanner to index it, so it shows up in the Gallery. */
    public static class KidsDraw {
        private final Context ctx;
        public KidsDraw(Context c) { ctx = c; }
        public boolean saveImage(String dataUrl) {
            try {
                int comma = dataUrl.indexOf(',');
                String b64 = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                File dir = new File("/storage/sdcard1/Pictures/OpiPiirrokset");
                if (!dir.exists()) { dir.mkdirs(); }
                File f = new File(dir, "piirros_" + System.currentTimeMillis() + ".png");
                FileOutputStream fos = new FileOutputStream(f);
                fos.write(bytes);
                fos.close();
                try {
                    Intent scan = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                    scan.setData(Uri.fromFile(f));
                    ctx.sendBroadcast(scan);
                } catch (Throwable t) {}
                return true;
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
