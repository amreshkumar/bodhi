package com.tolaria.viewer;

import android.content.res.Configuration;
import android.view.View;
import android.view.Window;
import android.webkit.WebView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.Locale;

/** Edge to edge (EdgeToEdge.enable): the space the system bars, cutouts and keyboard take. */
final class SystemBars {
    private static final int BARS = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();

    private SystemBars() {
    }

    /**
     * Dark bar icons on a light theme and light ones on a dark theme. EdgeToEdge.enable picks
     * these too; setting them from the configuration keeps them right on every API level.
     */
    static void matchTheme(Window window, View root) {
        boolean light = !isDark(root.getResources().getConfiguration());
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, root);
        controller.setAppearanceLightStatusBars(light);
        controller.setAppearanceLightNavigationBars(light);
    }

    static boolean isDark(Configuration configuration) {
        return (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Native screens: keep every child clear of the bars, cutouts and keyboard. */
    static void padAll(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(BARS | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /**
     * The viewer draws under the status and navigation bars and pads itself (android.css), so the
     * bars take the colour of the page beneath them. The WebView itself only moves out of the way
     * of side cutouts and the keyboard.
     */
    static void shareWithPage(WebView webView, PageInsets pageInsets) {
        ViewCompat.setOnApplyWindowInsetsListener(webView, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(BARS);
            boolean keyboard = windowInsets.isVisible(WindowInsetsCompat.Type.ime());
            int keyboardBottom = keyboard ? windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom : 0;
            view.setPadding(bars.left, 0, bars.right, keyboardBottom);
            float density = view.getResources().getDisplayMetrics().density;
            pageInsets.update(webView, bars.top / density, keyboard ? 0 : bars.bottom / density);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** The bar sizes the page reads at start (VaultBridge) and is told about on every change. */
    static final class PageInsets {
        private volatile String json = toJson(0, 0);

        String json() {
            return json;
        }

        void update(WebView webView, float top, float bottom) {
            String next = toJson(top, bottom);
            if (next.equals(json)) return;
            json = next;
            String quoted = "'" + next + "'";
            webView.evaluateJavascript(
                "window.__tolariaAndroidInsets && window.__tolariaAndroidInsets(" + quoted + ")", null);
        }

        private static String toJson(float top, float bottom) {
            return String.format(Locale.ROOT, "{\"top\":%.1f,\"bottom\":%.1f}", top, bottom);
        }
    }
}
