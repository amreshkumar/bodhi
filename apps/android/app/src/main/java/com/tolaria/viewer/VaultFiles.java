package com.tolaria.viewer;

import android.util.Log;
import android.webkit.MimeTypeMap;
import android.webkit.WebResourceResponse;

import androidx.annotation.NonNull;
import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Locale;

/** Serves the vault's own files (images in notes) to the page at `/vault/<path>`. */
final class VaultFiles implements WebViewAssetLoader.PathHandler {
    static final String PREFIX = "/vault/";
    private static final String FALLBACK_MIME = "application/octet-stream";

    private final VaultSource source;

    VaultFiles(VaultSource source) {
        this.source = source;
    }

    @NonNull
    @Override
    public WebResourceResponse handle(@NonNull String path) {
        if (!VaultSource.isInsideVault(path)) return notFound();
        try {
            InputStream stream = source.openFile(path);
            return stream == null ? notFound() : new WebResourceResponse(mimeType(path), null, stream);
        } catch (IOException | SecurityException error) {
            Log.w("TolariaVault", "Could not read a vault file for the page", error);
            return notFound();
        }
    }

    static String mimeType(String path) {
        String extension = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (extension.equals("svg")) return "image/svg+xml";
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
        return mime == null ? FALLBACK_MIME : mime;
    }

    /** An explicit 404: returning null would fall through to the shell's index.html. */
    private static WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
            Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }
}
