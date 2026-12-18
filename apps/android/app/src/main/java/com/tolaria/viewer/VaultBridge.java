package com.tolaria.viewer;

import android.util.Log;
import android.webkit.JavascriptInterface;

/** `window.TolariaAndroid`: what apps/android/bridge/androidBridge.ts reads the vault through. */
final class VaultBridge {
    static final String JS_NAME = "TolariaAndroid";
    private static final String TAG = "TolariaVault";

    private final VaultSource source;
    private final SystemBars.PageInsets insets;
    private volatile boolean darkTheme;

    VaultBridge(VaultSource source, SystemBars.PageInsets insets) {
        this.source = source;
        this.insets = insets;
    }

    @JavascriptInterface
    public String systemInsets() {
        return insets.json();
    }

    /** The page follows this rather than the WebView's own colour-scheme answer (systemTheme.ts). */
    @JavascriptInterface
    public boolean isDarkTheme() {
        return darkTheme;
    }

    void setDarkTheme(boolean dark) {
        darkTheme = dark;
    }

    @JavascriptInterface
    public String vaultName() {
        return source.name();
    }

    /** Paths of the vault's other files (images), for resolving `![[picture.png]]` embeds. */
    @JavascriptInterface
    public String listOtherFiles() {
        return source.otherFilesJson().toString();
    }

    /** The note to open at once (a file another app handed over), or "". */
    @JavascriptInterface
    public String initialNotePath() {
        String path = source.initialNotePath();
        return path == null ? "" : path;
    }

    @JavascriptInterface
    public String listMarkdownFiles() {
        try {
            return source.listMarkdownFiles().toString();
        } catch (Exception error) {
            Log.e(TAG, "Could not read the vault", error);
            return "[]";
        }
    }
}
