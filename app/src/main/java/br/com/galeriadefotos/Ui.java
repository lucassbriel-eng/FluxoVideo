package br.com.galeriadefotos;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.util.*;

abstract class Ui extends Activity {
    static final int MATCH = -1,
            WRAP = -2,
            WHITE = 0xffffffff,
            BLACK = 0xff101014,
            ICE = 0xffd6c3ff,
            DIM = 0xffbdb6ca,
            STAGE = 0xff1c1b21;
    SharedPreferences prefs;
    boolean dark;
    int bg, surface, muted, fg, accent, tint, line, soft, danger;
    FrameLayout root;
    int screenWidth, screenHeight;

    void palette() {
        int mode = prefs.getInt("theme", 0);
        dark =
                mode == 2
                        || (mode == 0
                                && (getResources().getConfiguration().uiMode
                                                & Configuration.UI_MODE_NIGHT_MASK)
                                        == Configuration.UI_MODE_NIGHT_YES);
        bg = dark ? 0xff10161c : 0xfff6f8fb;
        surface = dark ? 0xff18232d : WHITE;
        fg = dark ? 0xfff3f8fc : 0xff142332;
        muted = dark ? 0xffacbdca : 0xff526777;
        accent = dark ? 0xff73dfcf : 0xff006c64c7;
        tint = dark ? 0xff194740 : 0xffd5f4ed;
        line = dark ? 0xff2c3a46 : 0xffdce5eb;
        soft = dark ? 0xff23303b : 0xffe7edf1;
        danger = dark ? 0xffffa292 : 0xffb62f33;
    }

    void bars(boolean viewer) {
        Window w = getWindow();
        boolean light = !viewer && !dark;
        int color = viewer ? BLACK : bg;
        root.setBackgroundColor(color);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = w.getInsetsController();
            if (controller != null) {
                int mask =
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(light ? mask : 0, mask);
            }
        } else {
            w.getDecorView()
                    .setSystemUiVisibility(
                            light
                                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                            | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                                    : 0);
        }
        w.setStatusBarColor(color);
        w.setNavigationBarColor(viewer ? BLACK : surface);
    }

    int dp(float d) {
        return Math.round(getResources().getDisplayMetrics().density * d);
    }

    boolean wide() {
        return screenWidth > dp(600);
    }

    boolean shortScreen() {
        return screenHeight < dp(490);
    }

    int side() {
        return wide() ? dp(26) : dp(16);
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout.LayoutParams wh(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    LinearLayout.LayoutParams flex(int w, int h) {
        return new LinearLayout.LayoutParams(w, h, 1);
    }

    FrameLayout.LayoutParams pos(int w, int h, int gravity) {
        return new FrameLayout.LayoutParams(w, h, gravity);
    }

    void gap(LinearLayout l, int dp) {
        l.addView(new Space(this), wh(dp(dp), dp(dp)));
    }

    void spacer(LinearLayout l) {
        l.addView(new Space(this), flex(0, 0));
    }

    void pad(View v, int x, int y) {
        v.setPadding(dp(x), dp(y), dp(x), dp(y));
    }

    void inset(View v, int y) {
        v.setPadding(side(), dp(y), side(), dp(y));
    }

    GradientDrawable bg(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    TextView text(CharSequence s, float sp, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    TextView title(CharSequence s, float sp, int color) {
        TextView v = text(s, sp, color);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setLetterSpacing(-.015f);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    TextView heading(String s, int size, int color) {
        TextView v = title(s, size, color);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLetterSpacing(-.035f);
        return v;
    }

    TextView label(String s, float size, int color) {
        TextView t = title(s, size, color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    void click(View v, Runnable action) {
        v.setFocusable(true);
        v.setOnClickListener(b -> action.run());
    }

    void ripple(View v, int fill, int radius) {
        v.setBackground(
                new RippleDrawable(
                        ColorStateList.valueOf(0x347763d3), bg(fill, radius), bg(WHITE, radius)));
    }

    Glyph icon(String name, int ink, int size) {
        return new Glyph(this, name, ink, size);
    }

    Glyph button(String icon, String desc, int ink, Runnable action) {
        Glyph v = icon(icon, ink, 23);
        v.setLayoutParams(wh(dp(46), dp(46)));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        v.setContentDescription(desc);
        v.setTooltipText(desc);
        ripple(v, 0, 24);
        click(v, action);
        return v;
    }

    TextView pill(String label, int color, int base, Runnable action) {
        TextView v = label(label, 14, color);
        pad(v, 16, 9);
        v.setMinHeight(dp(40));
        ripple(v, base, 24);
        click(v, action);
        return v;
    }

    LinearLayout action(String image, String desc, int color, Runnable run) {
        LinearLayout l = column();
        l.setGravity(Gravity.CENTER);
        l.addView(icon(image, color, 23), wh(dp(30), dp(26)));
        gap(l, 3);
        TextView t = label(desc, 11.5f, color);
        t.setAutoSizeTextTypeUniformWithConfiguration(
                9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        l.addView(t, wh(MATCH, dp(17)));
        ripple(l, 0, 14);
        click(l, run);
        l.setContentDescription(desc);
        l.setTooltipText(desc);
        return l;
    }

    void addAction(LinearLayout l, String image, String desc, int color, Runnable run) {
        l.addView(action(image, desc, color, run), flex(0, dp(58)));
    }

    View divider() {
        View v = new View(this);
        v.setBackgroundColor(line);
        v.setLayoutParams(wh(MATCH, Math.max(1, dp(.7f))));
        return v;
    }

    static class Option {
        String icon, label;
        Runnable run;

        Option(String i, String s, Runnable r) {
            icon = i;
            label = s;
            run = r;
        }
    }

    Option opt(String i, String s, Runnable r) {
        return new Option(i, s, r);
    }

    void menu(String name, Option... options) {
        Dialog d = new Dialog(this, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        LinearLayout content = column();
        pad(content, 12, 10);
        GradientDrawable panel = bg(surface, 26);
        content.setBackground(panel);
        LinearLayout head = row();
        head.setPadding(dp(12), dp(4), 0, dp(5));
        head.addView(heading(name, 21, fg), flex(0, WRAP));
        head.addView(button("close", "Fechar", muted, d::dismiss));
        content.addView(head);
        ScrollView list = new ScrollView(this);
        LinearLayout items = column();
        for (Option o : options) {
            if (o == null) continue;
            int ink = (o.icon.equals("trash") || o.icon.equals("delete")) ? danger : fg;
            LinearLayout l = row();
            pad(l, 12, 10);
            l.setMinimumHeight(dp(53));
            l.addView(
                    icon(o.icon, o.icon.equals("checked") ? accent : ink, 21), wh(dp(25), dp(25)));
            gap(l, 16);
            l.addView(text(o.label, 16, ink), flex(0, WRAP));
            ripple(l, 0, 14);
            click(
                    l,
                    () -> {
                        d.dismiss();
                        o.run.run();
                    });
            items.addView(l, wh(MATCH, WRAP));
        }
        list.addView(items);
        content.addView(list, wh(MATCH, WRAP));
        d.setContentView(content);
        Window window = d.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.setGravity((wide() ? Gravity.CENTER : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL);
        window.getAttributes().y = dp(10);
        window.setDimAmount(.38f);
        d.setCanceledOnTouchOutside(true);
        d.show();
        window.setLayout(Math.min(dp(440), screenWidth - dp(20)), WRAP);
    }

    AlertDialog.Builder dialog(String name) {
        return new AlertDialog.Builder(
                        this,
                        dark
                                ? android.R.style.Theme_Material_Dialog_Alert
                                : android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle(name);
    }

    void note(String head, String body) {
        dialog(head).setMessage(body).setPositiveButton("OK", null).show();
    }

    void toast(String msg) {
        if (!isDestroyed()) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    void keyboard(View v, boolean show) {
        InputMethodManager im = getSystemService(InputMethodManager.class);
        if (show) {
            v.requestFocus();
            v.post(() -> im.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT));
        } else im.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    static String count(int n) {
        return n == 1 ? "1 item" : n + " itens";
    }
}
