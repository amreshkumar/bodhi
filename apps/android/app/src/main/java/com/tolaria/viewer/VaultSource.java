package com.tolaria.viewer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;

/** A folder of Markdown notes, read in full for the shell's `list_vault`. */
abstract class VaultSource {
    /** Bigger notes are listed with an empty body rather than stalling the page. */
    static final int MAX_NOTE_BYTES = 4 * 1024 * 1024;

    private volatile Collection<String> otherFiles = Collections.emptyList();

    abstract String name();

    /**
     * Every `.md` file below the root, skipping dot-files and dot-folders. Also notes every other
     * file it passes, for {@link #otherFilesJson()} and {@link #openFile(String)}.
     */
    abstract JSONArray listMarkdownFiles() throws IOException, JSONException;

    /** A file's bytes for the page (images in notes), or null when the vault has no such file. */
    @Nullable
    abstract InputStream openFile(String path) throws IOException;

    /** The note to show at once: the file another app opened in the viewer, else null. */
    @Nullable
    String initialNotePath() {
        return null;
    }

    /** The non-Markdown files the last listing found, as vault-relative paths. */
    final JSONArray otherFilesJson() {
        return new JSONArray(otherFiles);
    }

    final void setOtherFiles(Collection<String> paths) {
        otherFiles = Collections.unmodifiableCollection(paths);
    }

    /** No file outside the vault: rejects absolute paths and any `..` segment. */
    static boolean isInsideVault(String path) {
        if (path.isEmpty() || path.startsWith("/")) return false;
        for (String segment : path.split("/")) {
            if (segment.equals("..") || segment.isEmpty()) return false;
        }
        return true;
    }

    static boolean isMarkdown(String name) {
        return name.toLowerCase(Locale.ROOT).endsWith(".md");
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
