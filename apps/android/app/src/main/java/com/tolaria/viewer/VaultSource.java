package com.tolaria.viewer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** A folder of Markdown notes, read in full for the shell's `list_vault`. */
abstract class VaultSource {
    /** Bigger notes are listed with an empty body rather than stalling the page. */
    static final int MAX_NOTE_BYTES = 4 * 1024 * 1024;

    abstract String name();

    /** Every `.md` file below the root, skipping dot-files and dot-folders. */
    abstract JSONArray listMarkdownFiles() throws IOException, JSONException;

    static boolean isMarkdown(String name) {
        return name.toLowerCase().endsWith(".md");
    }

    static boolean isHidden(String name) {
        return name.startsWith(".");
    }

    static String childPath(String parent, String name) {
        return parent.isEmpty() ? name : parent + "/" + name;
    }

    static JSONObject fileJson(String path, long size, Long modifiedMillis, String content) throws JSONException {
        JSONObject file = new JSONObject();
        file.put("path", path);
        file.put("size", size);
        Object modified = modifiedMillis == null ? JSONObject.NULL : modifiedMillis / 1000;
        file.put("modifiedAt", modified);
        file.put("createdAt", modified);
        file.put("content", content);
        return file;
    }

    static String readText(InputStream stream, long size) throws IOException {
        if (size > MAX_NOTE_BYTES) return "";
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
