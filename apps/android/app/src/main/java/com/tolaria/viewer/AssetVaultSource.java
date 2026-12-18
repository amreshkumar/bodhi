package com.tolaria.viewer;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import androidx.annotation.Nullable;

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
        List<String> others = new ArrayList<>();
        collect("", files, others);
        setOtherFiles(others);
        return files;
    }

    @Nullable
    @Override
    InputStream openFile(String path) throws IOException {
        if (!isInsideVault(path)) return null;
        try {
            return assets.open(childPath(ROOT, path));
        } catch (FileNotFoundException missing) {
            return null;
        }
    }

    private void collect(String folderPath, JSONArray files, List<String> others) throws IOException, JSONException {
        String[] names = assets.list(childPath(ROOT, folderPath));
        if (names == null) return;
        for (String child : names) {
            if (isHidden(child)) continue;
            String path = childPath(folderPath, child);
            if (isMarkdown(child)) {
                files.put(read(path));
            } else if (isFolder(path)) {
                collect(path, files, others);
            } else {
                others.add(path);
            }
        }
    }

    /** Assets have no directory flag: a folder is a path that lists children. */
    private boolean isFolder(String path) throws IOException {
        String[] children = assets.list(childPath(ROOT, path));
        return children != null && children.length > 0;
    }

    private org.json.JSONObject read(String path) throws IOException, JSONException {
        try (InputStream stream = assets.open(childPath(ROOT, path))) {
            String content = readText(stream, 0);
            return fileJson(path, content.length(), null, content);
        }
    }
}
