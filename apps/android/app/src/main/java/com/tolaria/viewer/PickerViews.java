package com.tolaria.viewer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The vault picker's building blocks, sized and coloured after Material 3. */
final class PickerViews {
    enum ButtonStyle { FILLED, OUTLINED, TEXT }

    private final Context context;

    PickerViews(Context context) {
        this.context = context;
    }

    View appIcon() {
        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.logo_mark);
        FrameLayout container = new FrameLayout(context);
        container.setBackground(rounded(color(R.color.icon_container), dp(20)));
        container.addView(icon, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
        container.setLayoutParams(new LinearLayout.LayoutParams(dp(80), dp(80)));
        return container;
    }

    TextView headline(String value) {
        TextView view = text(value, 28, R.color.on_surface);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setLineSpacing(0, 1.1f);
        return withTopMargin(view, 24);
    }

    TextView body(String value) {
        TextView view = text(value, 16, R.color.on_surface_variant);
        view.setLineSpacing(0, 1.3f);
        return withTopMargin(view, 12);
    }

    Button button(String label, ButtonStyle style, Runnable action) {
        Button button = new Button(context, null, 0, 0);
        button.setText(label);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setTextColor(color(style == ButtonStyle.FILLED ? R.color.on_primary : R.color.primary));
        button.setMinHeight(dp(56));
        button.setBackground(buttonBackground(style));
        button.setStateListAnimator(null);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(56));
        params.topMargin = dp(12);
        button.setLayoutParams(params);
        return button;
    }

    View spacer() {
        View view = new View(context);
        view.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1f));
        return view;
    }

    int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private RippleDrawable buttonBackground(ButtonStyle style) {
        GradientDrawable shape = rounded(style == ButtonStyle.FILLED ? color(R.color.primary) : 0, dp(28));
        if (style == ButtonStyle.OUTLINED) shape.setStroke(dp(1), color(R.color.outline));
        int rippleColor = style == ButtonStyle.FILLED ? 0x33FFFFFF : (color(R.color.primary) & 0x00FFFFFF) | 0x22000000;
        GradientDrawable mask = rounded(0xFFFFFFFF, dp(28));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask);
    }

    private TextView text(String value, int sizeSp, int colorRes) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color(colorRes));
        return view;
    }

    private <T extends View> T withTopMargin(T view, int marginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(marginDp);
        view.setLayoutParams(params);
        return view;
    }

    private GradientDrawable rounded(int fill, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(radius);
        return shape;
    }

    private int color(int colorRes) {
        return context.getColor(colorRes);
    }
}
