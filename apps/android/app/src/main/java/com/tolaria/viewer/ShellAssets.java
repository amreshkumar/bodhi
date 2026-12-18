package com.tolaria.viewer;

import android.content.Context;
import android.webkit.WebResourceResponse;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.webkit.WebViewAssetLoader;

/** Serves the web build packed in assets/www at the root of the app's https origin. */
final class ShellAssets implements WebViewAssetLoader.PathHandler {
    static final String ORIGIN = "https://" + WebViewAssetLoader.DEFAULT_DOMAIN;
    static final String START_URL = ORIGIN + "/index.html";

    private final WebViewAssetLoader.AssetsPathHandler assets;

    ShellAssets(Context context) {
        assets = new WebViewAssetLoader.AssetsPathHandler(context);
    }

    static WebViewAssetLoader loader(Context context, VaultSource vault) {
        // The more specific path first: the loader asks the handlers in order.
        return new WebViewAssetLoader.Builder()
            .addPathHandler(VaultFiles.PREFIX, new VaultFiles(vault))
            .addPathHandler("/", new ShellAssets(context))
            .build();
    }

    @Nullable
    @Override
    public WebResourceResponse handle(@NonNull String path) {
        WebResourceResponse response = path.isEmpty() ? null : assets.handle("www/" + path);
        if (isFound(response)) return response;
        // The shell routes in the page: any other path without a file falls back to it.
        return path.startsWith("assets/") ? response : assets.handle("www/index.html");
    }

    /** AssetsPathHandler answers a missing file with an empty response, not null. */
    private static boolean isFound(@Nullable WebResourceResponse response) {
        return response != null && response.getData() != null;
    }
}
