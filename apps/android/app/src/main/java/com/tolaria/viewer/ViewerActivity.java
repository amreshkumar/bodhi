package com.tolaria.viewer;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.webkit.WebViewAssetLoader;

/** Hosts the shared Tolaria shell (the web build) and hands it the chosen vault. */
public final class ViewerActivity extends ComponentActivity {
    /** After this many crashes in a row the viewer gives up rather than loop. */
    private static final int MAX_SHELL_RESTARTS = 2;

    /** Coming back after this long re-reads the vault: it may have synced meanwhile. */
    private static final long REFRESH_AFTER_MS = 5_000;

    private final SystemBars.PageInsets pageInsets = new SystemBars.PageInsets();
    private long pausedAt;
    private VaultSource source;
    private int shellRestarts;
    private WebView webView;
    private VaultBridge bridge;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        source = VaultChoice.sourceFor(this, getIntent());
        showShell(savedInstanceState);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // The page steps back between its screens (androidBack.ts) and says "false" on
                // the list. Never the WebView's history: it holds every note opened so far.
                webView.evaluateJavascript(
                    "window.__tolariaAndroidBack ? window.__tolariaAndroidBack() : false",
                    handled -> {
                        if (!"true".equals(handled)) finish();
                    });
            }
        });
    }

    private void showShell(@Nullable Bundle savedState) {
        webView = createWebView(source);
        SystemBars.shareWithPage(webView, pageInsets);
        setContentView(webView);
        SystemBars.matchTheme(getWindow(), webView);
        if (savedState == null || webView.restoreState(savedState) == null) {
            webView.loadUrl(ShellAssets.START_URL);
        }
    }

    /** A crashed page takes its WebView with it: start a fresh one instead of closing the app. */
    private void replaceCrashedShell(WebView crashed) {
        crashed.destroy();
        if (++shellRestarts > MAX_SHELL_RESTARTS) {
            Toast.makeText(this, R.string.shell_crashed, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Log.w("TolariaViewer", "The page crashed; reloading the shell");
        showShell(null);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView createWebView(VaultSource source) {
        WebView view = new WebView(this);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // No white flash before the page paints, in either theme.
        view.setBackgroundColor(getColor(R.color.surface));
        bridge = new VaultBridge(source, pageInsets);
        bridge.setDarkTheme(SystemBars.isDark(getResources().getConfiguration()));
        view.addJavascriptInterface(bridge, VaultBridge.JS_NAME);
        view.setWebViewClient(new ShellClient(ShellAssets.loader(this, source)));
        return view;
    }

    /** The viewer stays open through a system theme change (uiMode in the manifest): pass it on. */
    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean dark = SystemBars.isDark(newConfig);
        if (dark == bridge.isDarkTheme()) return;
        bridge.setDarkTheme(dark);
        SystemBars.matchTheme(getWindow(), webView);
        webView.setBackgroundColor(getColor(R.color.surface));
        getWindow().getDecorView().setBackgroundColor(getColor(R.color.surface));
        webView.evaluateJavascript(
            "window.__tolariaAndroidTheme && window.__tolariaAndroidTheme(" + dark + ")", null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausedAt = System.currentTimeMillis();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pausedAt == 0 || System.currentTimeMillis() - pausedAt < REFRESH_AFTER_MS) return;
        webView.evaluateJavascript("window.__tolariaAndroidRefresh && window.__tolariaAndroidRefresh()", null);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        webView.destroy();
        super.onDestroy();
    }

    /** Serves the packed shell; links that leave it open in the browser. */
    private final class ShellClient extends WebViewClient {
        private final WebViewAssetLoader loader;

        ShellClient(WebViewAssetLoader loader) {
            this.loader = loader;
        }

        @Nullable
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return loader.shouldInterceptRequest(request.getUrl());
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (view == webView) replaceCrashedShell(view);
            else view.destroy();
            return true;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (url.toString().startsWith(ShellAssets.ORIGIN)) return false;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, url));
            } catch (ActivityNotFoundException error) {
                Log.w("TolariaViewer", "No app opens " + url.getScheme() + " links", error);
            }
            return true;
        }
    }
}
