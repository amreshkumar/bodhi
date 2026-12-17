package com.tolaria.viewer;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

/** Picks the vault: a folder through the system picker, or the bundled demo vault. */
public final class MainActivity extends ComponentActivity {
    private final ActivityResultLauncher<Uri> folderPicker =
        registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::onFolderPicked);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean firstLaunch = savedInstanceState == null;
        Uri remembered = VaultChoice.rememberedTree(this);
        if (firstLaunch && remembered != null) {
            startActivity(VaultChoice.viewerIntent(this, remembered));
        } else if (firstLaunch && VaultChoice.rememberedDemo(this)) {
            startActivity(VaultChoice.viewerIntent(this, null));
        }
        setContentView(buildPicker(remembered));
    }

    private LinearLayout buildPicker(@Nullable Uri remembered) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        int margin = dp(28);
        column.setPadding(margin, margin, margin, margin);

        column.addView(text(getString(R.string.picker_title), 26, true));
        column.addView(text(getString(R.string.picker_body), 16, false));
        if (remembered != null) {
            String label = getString(R.string.continue_vault, VaultChoice.folderName(remembered));
            column.addView(button(label, () -> startActivity(VaultChoice.viewerIntent(this, remembered))));
        }
        column.addView(button(getString(R.string.open_folder), () -> folderPicker.launch(null)));
        column.addView(button(getString(R.string.open_demo), this::openDemo));
        SystemBarPadding.apply(column);
        return column;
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

    private TextView text(String value, int sizeSp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(0xFF32302B);
        view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(0, 0, 0, dp(16));
        return view;
    }

    private Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        button.setLayoutParams(params);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
