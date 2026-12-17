package com.tolaria.viewer;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

/** Picks the vault: a folder through the system picker, or the bundled demo vault. */
public final class MainActivity extends ComponentActivity {
    private final ActivityResultLauncher<Uri> folderPicker =
        registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::onFolderPicked);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        boolean firstLaunch = savedInstanceState == null;
        Uri remembered = VaultChoice.rememberedTree(this);
        if (firstLaunch && remembered != null) {
            startActivity(VaultChoice.viewerIntent(this, remembered));
        } else if (firstLaunch && VaultChoice.rememberedDemo(this)) {
            startActivity(VaultChoice.viewerIntent(this, null));
        }
        LinearLayout picker = buildPicker(remembered);
        setContentView(picker);
        SystemBars.matchTheme(getWindow(), picker);
    }

    private LinearLayout buildPicker(@Nullable Uri remembered) {
        PickerViews views = new PickerViews(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(getColor(R.color.surface));
        SystemBars.padAll(column);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int margin = views.dp(24);
        content.setPadding(margin, views.dp(48), margin, margin);
        content.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        column.addView(content);

        content.addView(views.appIcon());
        content.addView(views.headline(getString(R.string.picker_title)));
        content.addView(views.body(getString(R.string.picker_body)));
        content.addView(views.spacer());
        addActions(content, views, remembered);
        return column;
    }

    /** One filled button for the likely next step; the others step back in emphasis. */
    private void addActions(LinearLayout content, PickerViews views, @Nullable Uri remembered) {
        if (remembered != null) {
            String label = getString(R.string.continue_vault, VaultChoice.folderName(remembered));
            content.addView(views.button(label, PickerViews.ButtonStyle.FILLED,
                () -> startActivity(VaultChoice.viewerIntent(this, remembered))));
            content.addView(views.button(getString(R.string.choose_other_folder), PickerViews.ButtonStyle.OUTLINED,
                () -> folderPicker.launch(null)));
            content.addView(views.button(getString(R.string.open_demo), PickerViews.ButtonStyle.TEXT, this::openDemo));
            return;
        }
        content.addView(views.button(getString(R.string.open_folder), PickerViews.ButtonStyle.FILLED,
            () -> folderPicker.launch(null)));
        content.addView(views.button(getString(R.string.open_demo), PickerViews.ButtonStyle.OUTLINED, this::openDemo));
    }

    private void onFolderPicked(@Nullable Uri treeUri) {
        if (treeUri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException error) {
            Toast.makeText(this, R.string.folder_unreadable, Toast.LENGTH_LONG).show();
            return;
        }
        VaultChoice.rememberTree(this, treeUri);
        startActivity(VaultChoice.viewerIntent(this, treeUri));
        recreate();
    }

    private void openDemo() {
        VaultChoice.rememberDemo(this);
        startActivity(VaultChoice.viewerIntent(this, null));
    }
}
