package com.example.sudoku;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

final class NeriTheme {
    static final int BACKGROUND = 0xff101012, SURFACE = 0xff1c1c1e, SIDEBAR = 0xff151515,
            INK = 0xfff5f5f7, MUTED = 0xffa5a8b3, BORDER = 0xff3a3a3c, BLUE = 0xff3d8bff,
            CYAN = 0xff45c7ff, PURPLE = 0xff7a5cff, LINK = 0xff8bb7ff,
            PALE = 0xff24334d, DEEP_BLUE = 0xff245fd1, DEEP_PURPLE = 0xff6542ce;
    private static Typeface body, bodyBold, heading, headingBold;
    static synchronized void init(Context context) {
        if (body != null) return;
        body = load(context, "inter_400.ttf", Typeface.DEFAULT);
        bodyBold = load(context, "inter_700.ttf", Typeface.DEFAULT_BOLD);
        heading = load(context, "space_400.ttf", body);
        headingBold = load(context, "space_700.ttf", bodyBold);
    }
    private static Typeface load(Context context, String file, Typeface fallback) {
        try { return Typeface.createFromAsset(context.getAssets(), "fonts/" + file); }
        catch (RuntimeException e) { return fallback; }
    }
    static Typeface font(boolean title, boolean bold) {
        if (title) return bold ? headingBold : heading;
        return bold ? bodyBold : body;
    }
    static GradientDrawable gradient(float radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{DEEP_BLUE, DEEP_PURPLE});
        d.setCornerRadius(radius);
        return d;
    }
    private NeriTheme() { }
}
