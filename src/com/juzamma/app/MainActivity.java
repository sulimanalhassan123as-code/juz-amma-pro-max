package com.juzamma.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

public class MainActivity extends Activity {

    private static final String HOME = "https://juz-amma-pro-max.vercel.app";
    private static final int REQ_PERMS = 1001;
    private static final int FC = 1002;

    private WebView web;
    private ProgressBar bar;
    private FrameLayout root;
    private boolean hasError = false;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);

        // Keep screen on when Azan plays
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0d3d12"));

        web = new WebView(this);
        web.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(web);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 8);
        bar.setLayoutParams(bp);
        bar.setMax(100);
        root.addView(bar);

        setContentView(root);
        configureWebView();

        if (savedState != null) {
            web.restoreState(savedState);
        } else {
            requestPermissionsAndLoad();
        }
    }

    private void configureWebView() {
        WebSettings s = web.getSettings();

        // JavaScript & Storage
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);

        // Layout
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);

        // Audio — allow Azan to autoplay WITHOUT user gesture
        s.setMediaPlaybackRequiresUserGesture(false);

        // Cache
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        // Mixed content
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        // Popups
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(false);

        // Geolocation
        s.setGeolocationEnabled(true);

        // File access
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String host = req.getUrl().getHost();
                if (host != null && host.contains("juz-amma-pro-max.vercel.app")) return false;
                if (host != null && (host.contains("praytimes.org") || host.contains("aladhan.com")
                    || host.contains("cdn.islamic.network") || host.contains("api.groq.com"))) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, req.getUrl()));
                    return true;
                } catch (Exception e) { return false; }
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError e) {
                if (req != null && req.isForMainFrame()) {
                    hasError = true;
                    showOfflinePage();
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            // Grant ALL WebView permission requests automatically
            @Override
            public void onPermissionRequest(final PermissionRequest req) {
                runOnUiThread(() -> req.grant(req.getResources()));
            }

            // Geolocation permission — auto grant
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, true);
            }

            // File chooser for uploads
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb,
                FileChooserParams params) {
                fileCallback = cb;
                try {
                    startActivityForResult(params.createIntent(), FC);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });
    }

    private void requestPermissionsAndLoad() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] perms = {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.VIBRATE
            };
            // Filter only ungranted
            java.util.List<String> needed = new java.util.ArrayList<>();
            for (String p : perms) {
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) needed.add(p);
            }
            if (!needed.isEmpty()) {
                requestPermissions(needed.toArray(new String[0]), REQ_PERMS);
                return;
            }
        }
        // Request notification permission on Android 13+
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_PERMS + 1);
            }
        }
        loadSite();
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        // Always load the site regardless of permission result
        loadSite();
    }

    private void loadSite() {
        if (isOnline()) {
            hasError = false;
            web.loadUrl(HOME);
        } else {
            showOfflinePage();
        }
    }

    private boolean isOnline() {
        try {
            android.net.ConnectivityManager cm =
                (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected();
        } catch (Exception e) { return true; }
    }

    private void showOfflinePage() {
        String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<style>body{background:#0d3d12;color:#e8f5e9;font-family:sans-serif;"
            + "display:flex;min-height:100vh;margin:0;align-items:center;justify-content:center;text-align:center}"
            + ".c{padding:24px;max-width:380px}"
            + "h1{color:#a5d6a7;font-size:1.4rem}p{font-size:.9rem;opacity:.8}"
            + "button{margin-top:20px;background:#2E7D32;color:#fff;border:0;"
            + "padding:14px 32px;border-radius:12px;font-size:1rem;cursor:pointer}"
            + "</style></head>"
            + "<body><div class='c'>"
            + "<div style='font-size:3rem'>🕌</div>"
            + "<h1>No Internet</h1>"
            + "<p>Juz Amma Pro Max needs a connection for prayer times and Azan audio. Please connect and retry.</p>"
            + "<button onclick=\"location.href='juz://retry'\">🔄 Try Again</button>"
            + "</div></body></html>";

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                if ("juz".equals(req.getUrl().getScheme())) {
                    configureWebView();
                    loadSite();
                    return true;
                }
                return false;
            }
        });
        web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
    }

    @Override
    protected void onActivityResult(int rc, int res, Intent data) {
        if (rc == FC) {
            if (fileCallback != null) {
                Uri[] result = null;
                if (res == RESULT_OK && data != null && data.getDataString() != null) {
                    result = new Uri[]{Uri.parse(data.getDataString())};
                }
                fileCallback.onReceiveValue(result);
                fileCallback = null;
            }
        } else {
            super.onActivityResult(rc, res, data);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && web.canGoBack() && !hasError) {
            web.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        web.destroy();
    }
}
