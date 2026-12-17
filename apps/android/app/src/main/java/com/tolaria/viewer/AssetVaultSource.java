package com.tolaria.viewer;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.io.InputStream;

/** The demo vault packed into the APK, for trying the app without a folder of notes. */
final class AssetVaultSource extends VaultSource {
    static final String ROOT = "demo-vault";

    private final AssetManager assets;

    AssetVaultSource(AssetManager assets) {
        this.assets = assets;
    }

    @Override
    String name() {
        return "Demo vault";
    }

    @Override
    JSONArray listMarkdownFiles() throws IOException, JSONException {
        JSONArray files = new JSONArray();
        collect("", files);
        return files;
    }

    private void collect(String folderPath, JSONArray files) throws IOException, JSONException {
        String[] names = assets.list(childPath(ROOT, folderPath));
        if (names == null) return;
        for (String child : names) {
            if (isHidden(child)) continue;
            String path = childPath(folderPath, child);
            if (isMarkdown(child)) {
                files.put(read(path));
            } else {
                collect(path, files);
            }
        }
    }

    private org.json.JSONObject read(String path) throws IOException, JSONException {
        try (InputStream stream = assets.open(childPath(ROOT, path))) {
            String content = readText(stream, 0);
            return fileJson(path, content.length(), null, content);
        }
    }
}
