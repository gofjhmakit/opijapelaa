package fi.opipelaa.kids;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;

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
}
