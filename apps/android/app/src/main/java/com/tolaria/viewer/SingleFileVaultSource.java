package com.tolaria.viewer;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.io.InputStream;

/**
 * One Markdown file another app handed over ("Open with", "Share"). There is no folder around it,
 * so it is a vault of one note, and its images and links to other notes cannot resolve.
 */
final class SingleFileVaultSource extends VaultSource {
    private static final String FALLBACK_NAME = "Note.md";

    private final ContentResolver resolver;
    private final Uri fileUri;
    private final String fileName;

    SingleFileVaultSource(ContentResolver resolver, Uri fileUri) {
        this.resolver = resolver;
        this.fileUri = fileUri;
        this.fileName = markdownName(displayName(resolver, fileUri));
    }

    @Override
    String name() {
        return fileName.substring(0, fileName.length() - ".md".length());
    }

    @Override
    JSONArray listMarkdownFiles() throws IOException, JSONException {
        InputStream stream = resolver.openInputStream(fileUri);
        String content = stream == null ? "" : readText(stream, 0);
        JSONArray files = new JSONArray();
        files.put(fileJson(fileName, content.length(), null, content));
        return files;
    }

    @Nullable
    @Override
    InputStream openFile(String path) {
        return null;
    }

    @Override
    String initialNotePath() {
        return fileName;
    }

    /** Plain-text files open too; the shell only lists `.md` notes. */
    static String markdownName(@Nullable String name) {
        if (name == null || name.trim().isEmpty() || isHidden(name)) return FALLBACK_NAME;
        String safe = name.replace('/', '_');
        return isMarkdown(safe) ? safe : safe + ".md";
    }

    @Nullable
    private static String displayName(ContentResolver resolver, Uri uri) {
        String[] columns = {OpenableColumns.DISPLAY_NAME};
        try (Cursor cursor = resolver.query(uri, columns, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0);
        } catch (RuntimeException unreadable) {
            // Some providers refuse metadata queries; the path's last segment is the next best name.
        }
        return uri.getLastPathSegment();
    }
}
