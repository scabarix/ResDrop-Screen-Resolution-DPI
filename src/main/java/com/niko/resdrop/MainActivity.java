package com.niko.resdrop;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.view.animation.OvershootInterpolator;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    static final String FLAG = "/data/local/tmp/resdrop_pending";
    SharedPreferences sp;
    TextView status, resVal, dpiVal, autoBtn;
    WaveSlider resSlider, dpiSlider;
    String physSize, physDpi, overSize, overDpi;
    boolean dark, busy, auto;
    int bg, btn, card, accent, onAccent, text;

    final Shizuku.OnRequestPermissionResultListener permListener = (code, result) ->
            runOnUiThread(() -> {
                if (result == PackageManager.PERMISSION_GRANTED) toast("Shizuku access allowed");
                refresh();
            });

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        sp = getSharedPreferences("s", 0);
        auto = sp.getBoolean("auto", true);
        try { Shizuku.addRequestPermissionResultListener(permListener); } catch (Throwable ignored) {}
        build();
        refresh();
    }

    @Override protected void onDestroy() {
        try { Shizuku.removeRequestPermissionResultListener(permListener); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        build();
        show();
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    int pick(int res, int hex) { return sp.getBoolean("you", false) ? getColor(res) : hex; }
    int withA(int c, float a) { return (c & 0x00ffffff) | (Math.round(a * 255) << 24); }

    Typeface tf(int weight) {
        int id = weight >= 700 ? R.font.inter_bold
                : weight >= 600 ? R.font.inter_semibold
                : weight >= 500 ? R.font.inter_medium
                : R.font.inter_regular;
        return getResources().getFont(id);
    }

    void applyFont(View v, int weight) {
        if (v instanceof TextView) ((TextView) v).setTypeface(tf(weight));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyFont(g.getChildAt(i), weight);
        }
    }

    void colors() {
        int t = sp.getInt("theme", 0);
        dark = t == 2 || (t == 0 && (getResources().getConfiguration().uiMode & 48) == 32);
        if (dark) {
            bg = sp.getBoolean("black", false) ? Color.BLACK : pick(android.R.color.system_neutral1_900, 0xff0c1512);
            btn = pick(android.R.color.system_accent3_800, 0xff17362e);
            card = pick(android.R.color.system_accent2_800, 0xff382d1c);
            accent = pick(android.R.color.system_accent3_200, 0xff7ee0c2);
            onAccent = pick(android.R.color.system_accent3_900, 0xff00382b);
            text = pick(android.R.color.system_neutral1_100, 0xffe2f3ec);
        } else {
            bg = pick(android.R.color.system_neutral1_50, 0xfff2fbf7);
            btn = pick(android.R.color.system_accent3_100, 0xffc6ebdd);
            card = pick(android.R.color.system_accent2_100, 0xffffe4bd);
            accent = pick(android.R.color.system_accent3_600, 0xff00695a);
            onAccent = Color.WHITE;
            text = pick(android.R.color.system_neutral1_900, 0xff0f1f1a);
        }
    }

    // blocks: rectangles with slightly rounded corners
    GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(14));
        return g;
    }

    Drawable pressable(Drawable shape) {
        int ripple = (accent & 0x00ffffff) | 0x33000000;
        return new RippleDrawable(ColorStateList.valueOf(ripple), shape, null);
    }

    TextView label(String s, int size) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(text);
        v.setTypeface(tf(600));
        return v;
    }

    void bindPress(View v, Runnable r) {
        v.setOnTouchListener((x, e) -> {
            if (sp.getBoolean("bounce", true)) {
                float to = e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE ? .95f : 1f;
                x.animate().scaleX(to).scaleY(to).setInterpolator(new OvershootInterpolator(3)).setDuration(220).start();
            }
            return false;
        });
        v.setOnClickListener(x -> {
            if (sp.getBoolean("haptic", true)) x.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            r.run();
        });
    }

    TextView pill(String s, int fill, int fg, int height, Runnable r) {
        TextView v = label(s, 16);
        v.setTextColor(fg);
        v.setGravity(Gravity.CENTER);
        v.setBackground(pressable(round(fill)));
        v.setMinHeight(dp(height));
        v.setPadding(dp(24), 0, dp(24), 0);
        bindPress(v, r);
        return v;
    }

    void add(LinearLayout l, View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        l.addView(v, p);
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    // wavy filling track with a static ring on the right
    class WaveSlider extends View {
        float frac = .5f;
        boolean dragging;
        Runnable onChange, onRelease;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path wave = new Path();

        WaveSlider() { super(MainActivity.this); }

        float ringR() { return dp(14); }
        float left() { return dp(8); }
        float right() { return getWidth() - dp(8) - ringR() * 2 - dp(12); }

        void setFrac(float f) {
            frac = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float cy = getHeight() / 2f;
            float l = left(), r = Math.max(l + 1, right());
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            // empty track
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(4));
            p.setColor(withA(accent, .22f));
            c.drawLine(l, cy, r, cy, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(withA(accent, .6f));
            c.drawCircle(r, cy, dp(2), p);
            // fill wave
            float fx = l + (r - l) * frac;
            if (fx > l) {
                wave.reset();
                wave.moveTo(l, cy);
                float step = Math.max(1f, dp(2)), len = dp(26), amp = dp(3);
                for (float x = l; x <= fx; x += step)
                    wave.lineTo(x, cy + (float) Math.sin((x - l) / len * Math.PI * 2) * amp);
                wave.lineTo(fx, cy + (float) Math.sin((fx - l) / len * Math.PI * 2) * amp);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(5));
                p.setColor(accent);
                c.drawPath(wave, p);
            }
            // static ring
            float cx = getWidth() - dp(8) - ringR();
            float rr = Math.min(ringR(), getHeight() / 2f - dp(3));
            p.setStrokeWidth(dp(5));
            p.setColor(withA(accent, .22f));
            c.drawCircle(cx, cy, rr, p);
            p.setColor(accent);
            c.drawArc(new RectF(cx - rr, cy - rr, cx + rr, cy + rr), -90, 360f * frac, false, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float l = left(), r = Math.max(l + 1, right());
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    setFrac((e.getX() - l) / (r - l));
                    if (sp.getBoolean("haptic", true)) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (onChange != null) onChange.run();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    setFrac((e.getX() - l) / (r - l));
                    if (onChange != null) onChange.run();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && onRelease != null) onRelease.run();
                    return true;
            }
            return super.onTouchEvent(e);
        }
    }

    void build() {
        colors();
        LinearLayout root = column();

        // top bar: presets left, title centered, settings right
        FrameLayout bar = new FrameLayout(this);
        TextView title = label("ResDrop", 22);
        title.setTextColor(accent);
        title.setTypeface(tf(700));
        title.setLetterSpacing(.04f);
        bar.addView(title, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        TextView pre = label("Presets", 14);
        pre.setTextColor(accent);
        pre.setAlpha(.85f);
        pre.setPadding(dp(6), dp(10), dp(6), dp(10));
        bindPress(pre, this::presets);
        bar.addView(pre, new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL));

        TextView set = label("Settings", 14);
        set.setTextColor(accent);
        set.setAlpha(.85f);
        set.setPadding(dp(6), dp(10), dp(6), dp(10));
        bindPress(set, this::settings);
        bar.addView(set, new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        // small status line
        status = label("Checking root", 13);
        status.setTypeface(tf(500));
        status.setAlpha(.65f);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(6), dp(6), dp(6), dp(6));
        status.setOnClickListener(v -> {
            if (!ready() && shizukuRunning() && !shizukuGranted()) Shizuku.requestPermission(0);
            else refresh();
        });
        add(root, status, 4);

        // sliders block, centered in the free space
        LinearLayout sliderBox = new LinearLayout(this);
        sliderBox.setOrientation(LinearLayout.VERTICAL);
        sliderBox.setGravity(Gravity.CENTER_VERTICAL);

        resSlider = new WaveSlider();
        resSlider.onChange = this::onResDrag;
        resSlider.onRelease = this::commitRes;
        sliderBox.addView(sliderBlock("Screen resolution", resSlider, true), new LinearLayout.LayoutParams(-1, -2));

        dpiSlider = new WaveSlider();
        dpiSlider.onChange = this::onDpiDrag;
        dpiSlider.onRelease = this::commitDpi;
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(18);
        sliderBox.addView(sliderBlock("DPI", dpiSlider, false), dlp);

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(sliderBox, blp);

        // bottom: only one button
        autoBtn = pill("Auto mode: " + (auto ? "on" : "off"), accent, onAccent, 60, this::toggleAuto);
        add(root, autoBtn, 12);

        root.setBackground(decor());
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(dp(16) + i.left, dp(10) + i.top, dp(16) + i.right, dp(14) + i.bottom);
            return in;
        });
        setContentView(root);
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : light, light);
    }

    LinearLayout sliderBlock(String name, WaveSlider slider, boolean isRes) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(round(isRes ? card : btn));
        b.setPadding(dp(16), dp(14), dp(16), dp(6));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView cap = label(name, 14);
        cap.setAlpha(.7f);
        TextView val = label("—", 20);
        val.setTypeface(tf(700));
        val.setGravity(Gravity.END);
        head.addView(cap, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(val);
        b.addView(head);
        b.addView(slider, new LinearLayout.LayoutParams(-1, dp(58)));
        if (isRes) resVal = val; else dpiVal = val;
        return b;
    }

    Drawable decor() {
        return new Drawable() {
            public void draw(Canvas c) {
                float w = getBounds().width(), h = getBounds().height();
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                c.drawColor(bg);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w * .05f);
                p.setColor(withA(accent, .08f));
                for (int i = 1; i <= 3; i++) c.drawCircle(w, h * .08f, w * .18f * i, p);
                p.setStyle(Paint.Style.FILL);
                c.rotate(45, w * .08f, h * .72f);
                c.drawRoundRect(-w * .25f, h * .72f - w * .33f, w * .41f, h * .72f + w * .33f, w * .08f, w * .08f, p);
                c.drawRect(w * .48f, h * .72f - w * .07f, w * .62f, h * .72f + w * .07f, p);
            }
            public void setAlpha(int a) {}
            public void setColorFilter(ColorFilter f) {}
            public int getOpacity() { return PixelFormat.OPAQUE; }
        };
    }

    // ---- slider value ranges ----

    int minW() { return Math.max(480, ((width(physSize) / 2) / 2) * 2); }
    int maxW() { return width(physSize) - (width(physSize) % 2); }
    int hFor(int w) { return Math.max(2, Math.round(height(physSize) * w / (float) width(physSize) / 2) * 2); }
    int wAt(float f) {
        int v = Math.round(minW() + f * (maxW() - minW()));
        v = (v / 2) * 2;
        return Math.max(minW(), Math.min(maxW(), v));
    }
    float wFrac(int w) {
        float f = (w - minW()) / (float) Math.max(1, maxW() - minW());
        return Math.max(0f, Math.min(1f, f));
    }
    int minD() { return Math.max(160, Math.round(Integer.parseInt(physDpi) * .6f)); }
    int maxD() { return Math.round(Integer.parseInt(physDpi) * 1.4f); }
    int dAt(float f) { return Math.round(minD() + f * (maxD() - minD())); }
    float dFrac(int d) {
        float f = (d - minD()) / (float) Math.max(1, maxD() - minD());
        return Math.max(0f, Math.min(1f, f));
    }
    // auto: keep the same layout scale (dp size of the screen)
    int autoDpi(int w) {
        return Math.max(minD(), Math.min(maxD(), Math.round(Integer.parseInt(physDpi) * w / (float) width(physSize))));
    }
    int autoW(int d) {
        int v = Math.round(width(physSize) * d / (float) Integer.parseInt(physDpi));
        v = (v / 2) * 2;
        return Math.max(minW(), Math.min(maxW(), v));
    }

    void onResDrag() {
        if (!ready() || resSlider == null) return;
        int w = wAt(resSlider.frac);
        resVal.setText(w + " × " + hFor(w));
        if (auto) {
            int d = autoDpi(w);
            dpiSlider.setFrac(dFrac(d));
            dpiVal.setText("" + d);
        }
    }

    void onDpiDrag() {
        if (!ready() || dpiSlider == null) return;
        int d = dAt(dpiSlider.frac);
        dpiVal.setText("" + d);
        if (auto) {
            int w = autoW(d);
            resSlider.setFrac(wFrac(w));
            resVal.setText(w + " × " + hFor(w));
        }
    }

    void commitRes() {
        if (!ready() || busy) { refresh(); return; }
        int w = wAt(resSlider.frac);
        apply(w + "x" + hFor(w), "" + dAt(dpiSlider.frac));
    }

    void commitDpi() {
        if (!ready() || busy) { refresh(); return; }
        int w = wAt(resSlider.frac);
        apply(w + "x" + hFor(w), "" + dAt(dpiSlider.frac));
    }

    void toggleAuto() {
        auto = !auto;
        sp.edit().putBoolean("auto", auto).apply();
        if (autoBtn != null) autoBtn.setText("Auto mode: " + (auto ? "on" : "off"));
        if (auto && ready()) {
            int w = wAt(resSlider.frac);
            int d = autoDpi(w);
            dpiSlider.setFrac(dFrac(d));
            dpiVal.setText("" + d);
            if (!busy) apply(w + "x" + hFor(w), "" + d);
        }
    }

    // ---- shell: root first, Shizuku as fallback ----

    static String su(String cmd) {
        try {
            java.lang.Process p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            return p.waitFor() == 0 ? out : null;
        } catch (Exception e) { return null; }
    }

    static boolean shizukuRunning() {
        try { return Shizuku.pingBinder(); } catch (Throwable t) { return false; }
    }

    static boolean shizukuGranted() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    static String shiz(String cmd) {
        try {
            java.lang.Process p = Shizuku.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            String out = new String(p.getInputStream().readAllBytes());
            return p.waitFor() == 0 ? out : null;
        } catch (Throwable t) { return null; }
    }

    String shell(String cmd) {
        if (shizukuGranted()) {
            String o = shiz(cmd);
            if (o != null) return o;
        }
        return su(cmd);
    }

    static String find(String s, String re) {
        Matcher m = Pattern.compile(re).matcher(s);
        return m.find() ? m.group(1) : null;
    }

    void read() {
        String o = shell("wm size; wm density");
        if (o == null) { physSize = null; return; }
        physSize = find(o, "Physical size: (\\d+x\\d+)");
        overSize = find(o, "Override size: (\\d+x\\d+)");
        physDpi = find(o, "Physical density: (\\d+)");
        overDpi = find(o, "Override density: (\\d+)");
    }

    void refresh() { new Thread(() -> { read(); runOnUiThread(this::show); }).start(); }
    boolean ready() { return physSize != null && physDpi != null; }
    String size() { return overSize != null ? overSize : physSize; }
    String dpi() { return overDpi != null ? overDpi : physDpi; }
    static int width(String s) { return Integer.parseInt(s.split("x")[0]); }
    static int height(String s) { return Integer.parseInt(s.split("x")[1]); }

    void show() {
        boolean ok = ready();
        if (ok) {
            status.setText("Native " + physSize + " at " + physDpi + " dpi");
            int cw = width(size()), ch = height(size()), cd = Integer.parseInt(dpi());
            if (resSlider != null && !resSlider.dragging) resSlider.setFrac(wFrac(cw));
            if (dpiSlider != null && !dpiSlider.dragging) dpiSlider.setFrac(dFrac(cd));
            if (resVal != null) resVal.setText(cw + " × " + ch);
            if (dpiVal != null) dpiVal.setText("" + cd);
        } else {
            if (resVal != null) resVal.setText("—");
            if (dpiVal != null) dpiVal.setText("—");
            if (shizukuRunning() && !shizukuGranted()) {
                status.setText("No root. Tap here to allow Shizuku");
            } else if (shizukuRunning()) {
                status.setText("Shizuku is running, but the shell command failed");
            } else {
                status.setText("No root yet. Allow ResDrop in your root manager or start Shizuku, then reopen");
            }
        }
        if (autoBtn != null) autoBtn.setText("Auto mode: " + (auto ? "on" : "off"));
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(this, dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert).setTitle(title);
    }

    AlertDialog show(AlertDialog.Builder b) {
        AlertDialog a = b.show();
        applyFont(a.getWindow().getDecorView(), 500);
        return a;
    }

    void presets() {
        if (!ready()) { refresh(); return; }
        List<String> names = new ArrayList<>();
        names.add("Native");
        int pw = width(physSize);
        for (int w : new int[]{720, 900}) if (w < pw)
            names.add(w + "x" + (Math.round(height(physSize) * w / (float) pw / 2) * 2) + " @ " + Math.round(Integer.parseInt(physDpi) * w / (float) pw));
        Set<String> saved = new TreeSet<>(sp.getStringSet("presets", new HashSet<>()));
        names.addAll(saved);
        names.add("+ Save current");
        if (!saved.isEmpty()) names.add("Delete all saved");
        show(dialog("Custom presets").setItems(names.toArray(new String[0]), (x, i) -> {
            String n = names.get(i);
            if (n.equals("Native")) apply("reset", "reset");
            else if (n.startsWith("+")) {
                saved.add(size() + " @ " + dpi());
                sp.edit().putStringSet("presets", saved).apply();
                toast("Saved");
            } else if (n.startsWith("Delete")) sp.edit().remove("presets").apply();
            else {
                String[] p = n.split(" @ ");
                apply(p[0], p[1]);
            }
        }));
    }

    void apply(String s, String d) {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            read();
            String back = "wm size " + (overSize != null ? overSize : "reset") + "; wm density " + (overDpi != null ? overDpi : "reset");
            String id = "" + System.nanoTime();
            // the shell-side timer reverts even if this app dies or the screen is unusable
            String ok = shell("echo " + id + " > " + FLAG + " || exit 1; nohup sh -c 'sleep 15; [ \"$(cat " + FLAG + ")\" = " + id
                    + " ] && { " + back + "; rm " + FLAG + "; }' >/dev/null 2>&1 & wm size " + s + " && wm density " + d);
            if (ok == null) shell("rm -f " + FLAG + "; " + back);
            read();
            runOnUiThread(() -> {
                show();
                if (ok == null) { busy = false; toast("Android refused that change"); }
                else confirm(back);
            });
        }).start();
    }

    void confirm(String back) {
        AlertDialog a = dialog("Keep these settings?").setMessage("Reverting soon").setCancelable(false)
                .setPositiveButton("Keep", null).setNegativeButton("Revert", null).create();
        a.show();
        applyFont(a.getWindow().getDecorView(), 500);
        CountDownTimer t = new CountDownTimer(14000, 1000) {
            public void onTick(long ms) { a.setMessage("Reverting in " + (ms / 1000 + 1) + "s"); }
            public void onFinish() { finishChange(a, "rm -f " + FLAG + "; " + back); }
        }.start();
        a.getButton(-1).setOnClickListener(v -> { t.cancel(); finishChange(a, "rm " + FLAG); });
        a.getButton(-2).setOnClickListener(v -> { t.cancel(); finishChange(a, "rm -f " + FLAG + "; " + back); });
    }

    void finishChange(AlertDialog a, String cmd) {
        if (!isDestroyed()) a.dismiss();
        new Thread(() -> { shell(cmd); busy = false; read(); runOnUiThread(this::show); }).start();
    }

    void settings() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout l = column();
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        l.setBackground(round(bg));
        String[] themes = {"System", "Light", "Dark"};
        int t = sp.getInt("theme", 0);
        add(l, pill("Theme: " + themes[t], accent, onAccent, 48, () -> {
            sp.edit().putInt("theme", (t + 1) % 3).apply();
            d.dismiss(); build(); show(); settings();
        }), 0);
        add(l, pill(shizukuText(), card, text, 48, () -> {
            if (!shizukuRunning()) { toast("Start Shizuku first"); return; }
            if (shizukuGranted()) { toast("Shizuku access is already allowed"); return; }
            Shizuku.requestPermission(0);
        }), 12);
        toggle(l, d, "Material You colors", "you", false);
        toggle(l, d, "Pure black in dark mode", "black", false);
        toggle(l, d, "Bouncy buttons", "bounce", true);
        toggle(l, d, "Haptic feedback", "haptic", true);
        add(l, pill("Reset to native", accent, onAccent, 48, () -> { d.dismiss(); apply("reset", "reset"); }), 12);
        d.setContentView(l);
        d.show();
        applyFont(d.getWindow().getDecorView(), 500);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        d.getWindow().setGravity(Gravity.BOTTOM);
        d.getWindow().setLayout(-1, -2);
    }

    String shizukuText() {
        if (!shizukuRunning()) return "Shizuku: not running";
        return shizukuGranted() ? "Shizuku: access allowed" : "Shizuku: tap to allow access";
    }

    void toggle(LinearLayout l, Dialog d, String name, String key, boolean def) {
        Switch s = new Switch(this);
        s.setText(name);
        s.setTypeface(tf(500));
        s.setTextColor(text);
        s.setTextSize(15);
        s.setMinHeight(dp(52));
        s.setChecked(sp.getBoolean(key, def));
        s.setThumbTintList(ColorStateList.valueOf(accent));
        s.setTrackTintList(ColorStateList.valueOf(card));
        s.setOnCheckedChangeListener((x, on) -> {
            sp.edit().putBoolean(key, on).apply();
            build(); show();
            if (key.equals("you") || key.equals("black")) { d.dismiss(); settings(); }
        });
        add(l, s, 4);
    }
}
