package com.tolaria.viewer;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.net.Uri;
import android.provider.DocumentsContract;

import androidx.annotation.Nullable;

/** Which vault the viewer opens, remembered across launches. */
final class VaultChoice {
    static final String EXTRA_KIND = "vault_kind";
    static final String EXTRA_URI = "vault_uri";
    static final String KIND_TREE = "tree";
    static final String KIND_DEMO = "demo";

    private static final String PREFS = "vault";

    private VaultChoice() {
    }

    static void rememberTree(Context context, Uri treeUri) {
        prefs(context).edit().putString(EXTRA_KIND, KIND_TREE).putString(EXTRA_URI, treeUri.toString()).apply();
    }

    static void rememberDemo(Context context) {
        prefs(context).edit().putString(EXTRA_KIND, KIND_DEMO).remove(EXTRA_URI).apply();
    }

    /** The remembered folder, while the app still holds read access to it. */
    @Nullable
    static Uri rememberedTree(Context context) {
        SharedPreferences prefs = prefs(context);
        if (!KIND_TREE.equals(prefs.getString(EXTRA_KIND, null))) return null;
        Uri uri = Uri.parse(prefs.getString(EXTRA_URI, ""));
        for (UriPermission permission : context.getContentResolver().getPersistedUriPermissions()) {
            if (permission.getUri().equals(uri) && permission.isReadPermission()) return uri;
        }
        return null;
    }

    static boolean rememberedDemo(Context context) {
        return KIND_DEMO.equals(prefs(context).getString(EXTRA_KIND, null));
    }

    static Intent viewerIntent(Context context, @Nullable Uri treeUri) {
        Intent intent = new Intent(context, ViewerActivity.class);
        intent.putExtra(EXTRA_KIND, treeUri == null ? KIND_DEMO : KIND_TREE);
        if (treeUri != null) intent.putExtra(EXTRA_URI, treeUri.toString());
        return intent;
    }

    static VaultSource sourceFor(Context context, Intent intent) {
        Uri handedOver = handedOverFile(intent);
        if (handedOver != null) return new SingleFileVaultSource(context.getContentResolver(), handedOver);
        String uri = intent.getStringExtra(EXTRA_URI);
        if (!KIND_TREE.equals(intent.getStringExtra(EXTRA_KIND)) || uri == null) {
            return new AssetVaultSource(context.getAssets());
        }
        Uri treeUri = Uri.parse(uri);
        return new TreeVaultSource(context.getContentResolver(), treeUri, folderName(treeUri));
    }

    /** The file another app opened ("Open with") or shared with the viewer, if any. */
    @Nullable
    @SuppressWarnings("deprecation") // getParcelableExtra(String, Class) needs API 33.
    static Uri handedOverFile(Intent intent) {
        if (Intent.ACTION_VIEW.equals(intent.getAction())) return intent.getData();
        if (Intent.ACTION_SEND.equals(intent.getAction())) return intent.getParcelableExtra(Intent.EXTRA_STREAM);
        return null;
    }

    /** "primary:Documents/Notes" becomes "Notes". */
    static String folderName(Uri treeUri) {
        String documentId = DocumentsContract.getTreeDocumentId(treeUri);
        String path = documentId.substring(documentId.indexOf(':') + 1);
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.isEmpty() ? "Vault" : name;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
