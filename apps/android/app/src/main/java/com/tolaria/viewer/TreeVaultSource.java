package com.tolaria.viewer;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import androidx.annotation.Nullable;

/** A folder the user granted through the system picker (Storage Access Framework). */
final class TreeVaultSource extends VaultSource {
    private static final String[] COLUMNS = {
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_LAST_MODIFIED,
        Document.COLUMN_SIZE,
    };

    private final ContentResolver resolver;
    private final Uri treeUri;
    private final String name;
    /** Document ids of the files the last listing found, by vault-relative path. */
    private volatile Map<String, String> fileIds = new HashMap<>();

    TreeVaultSource(ContentResolver resolver, Uri treeUri, String name) {
        this.resolver = resolver;
        this.treeUri = treeUri;
        this.name = name;
    }

    @Override
    String name() {
        return name;
    }

    @Override
    JSONArray listMarkdownFiles() throws IOException, JSONException {
        JSONArray files = new JSONArray();
        Map<String, String> others = new HashMap<>();
        collect(DocumentsContract.getTreeDocumentId(treeUri), "", files, others);
        fileIds = others;
        setOtherFiles(others.keySet());
        return files;
    }

    @Nullable
    @Override
    InputStream openFile(String path) throws IOException {
        String id = fileIds.get(path);
        return id == null ? null : resolver.openInputStream(documentUri(id));
    }

    private void collect(String folderId, String folderPath, JSONArray files, Map<String, String> others)
            throws IOException, JSONException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId);
        try (Cursor cursor = resolver.query(children, COLUMNS, null, null, null)) {
            if (cursor == null) return;
            while (cursor.moveToNext()) collectRow(cursor, folderPath, files, others);
        }
    }

    private void collectRow(Cursor row, String folderPath, JSONArray files, Map<String, String> others)
            throws IOException, JSONException {
        String id = row.getString(0);
        String displayName = row.getString(1);
        if (displayName == null || isHidden(displayName)) return;
        String path = childPath(folderPath, displayName);
        if (Document.MIME_TYPE_DIR.equals(row.getString(2))) {
            collect(id, path, files, others);
        } else if (isMarkdown(displayName)) {
            Long modified = row.isNull(3) ? null : row.getLong(3);
            long size = row.isNull(4) ? 0 : row.getLong(4);
            files.put(fileJson(path, size, modified, read(id, size)));
        } else {
            others.put(path, id);
        }
    }

    private String read(String documentId, long size) throws IOException {
        InputStream stream = resolver.openInputStream(documentUri(documentId));
        return stream == null ? "" : readText(stream, size);
    }

    private Uri documentUri(String documentId) {
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
    }
}
