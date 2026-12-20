package fi.opipelaa.kids;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.MediaScannerConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import java.io.File;
import java.io.FileOutputStream;

/**
 * "Opi ja pelaa" — PHONE build.
 *
 * A tiny fullscreen WebView wrapper that shows the offline Kids Hub, which is
 * bundled inside the APK under assets/www/. No address bar, no tabs, no network,
 * no SD card. Fully self-contained and offline.
 */
public class MainActivity extends Activity {

    private WebView web;
    private static final String HUB_URL = "file:///android_asset/www/index.html";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // keep the screen awake while a child is using it
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // for the localStorage star counter
        s.setAllowFileAccess(true);
        // local-only app: let file:// pages read their sibling files if they ever need to
        try { s.setAllowFileAccessFromFileURLs(true); } catch (Throwable t) {}
        try { s.setAllowUniversalAccessFromFileURLs(true); } catch (Throwable t) {}
        s.setBuiltInZoomControls(false);
        s.setSupportZoom(false);
        // let the little success chime play without a user gesture
        try { s.setMediaPlaybackRequiresUserGesture(false); } catch (Throwable t) {}
        try { s.setDatabasePath(getFilesDir().getPath()); } catch (Throwable t) {}

        // keep every link inside this WebView (never spawn a browser)
        web.setWebViewClient(new WebViewClient());

        // bridge so the drawing app can save a picture to the phone's gallery
        web.addJavascriptInterface(new KidsDraw(), "KidsDraw");

        setContentView(web);
        web.loadUrl(HUB_URL);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    /** Saves a PNG data-URL from the drawing app to the phone's Pictures folder and
     *  scans it into the gallery. Returns false (and asks for the storage permission)
     *  if it isn't granted yet, so the web page can tell the child to try again. */
    private class KidsDraw {
        @JavascriptInterface
        public boolean saveImage(String dataUrl) {
            try {
                if (Build.VERSION.SDK_INT >= 23) {
                    if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            != PackageManager.PERMISSION_GRANTED) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                try { requestPermissions(new String[]{ Manifest.permission.WRITE_EXTERNAL_STORAGE }, 101); } catch (Throwable t) {}
                            }
                        });
                        return false;
                    }
                }
                int comma = dataUrl.indexOf(',');
                String b64 = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "OpiPiirrokset");
                if (!dir.exists()) { dir.mkdirs(); }
                File f = new File(dir, "piirros_" + System.currentTimeMillis() + ".png");
                FileOutputStream fos = new FileOutputStream(f);
                fos.write(bytes);
                fos.close();
                try {
                    MediaScannerConnection.scanFile(MainActivity.this, new String[]{ f.getAbsolutePath() }, new String[]{ "image/png" }, null);
                } catch (Throwable t) {}
                return true;
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
