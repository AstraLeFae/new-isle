package io.github.astralefae.openisle;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Общие детали экранов приложения: карточки, подписи, переключатели. */
class Page extends Activity {
    LinearLayout box; SharedPreferences sp; float d;
    /** top: запас сверху, чтобы остров не закрывал заголовок. */
    void page(int top) {
        sp = Hub.prefs(this); d = getResources().getDisplayMetrics().density; box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(0xFF0B0C10); sv.setClipToPadding(false); sv.addView(box);
        sv.setOnApplyWindowInsetsListener((v, i) -> { Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(px(16) + s.left, s.top + px(top), px(16) + s.right, s.bottom + px(24));
            if (i.isVisible(WindowInsets.Type.ime())) v.post(() -> { // поле ввода не должно оказаться под клавиатурой
                View f = getCurrentFocus(); if (!(f instanceof EditText)) return; Rect r = new Rect(); f.getDrawingRect(r); sv.offsetDescendantRectToMyCoords(f, r);
                sv.scrollTo(0, Math.max(0, Math.min(r.top - s.top - px(70), sv.getChildAt(0).getHeight() + v.getPaddingTop() + v.getPaddingBottom() - v.getHeight()))); });
            return i; });
        setContentView(sv); getWindow().getInsetsController().setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
    }
    /** Цвета задаём сами: системные на чёрном фоне не видны. */
    Switch toggle() {
        Switch s = new Switch(this); int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{0xFFFFFFFF, 0xFFB8BCC8})); s.setTrackTintList(new ColorStateList(st, new int[]{0xFF2FBF8F, 0xFF4A4E5A})); s.setTrackTintMode(PorterDuff.Mode.SRC_IN); return s;
    }
    int px(float v) { return Math.round(v * d); }
    LinearLayout card(String t) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(18), px(14), px(18), px(14));
        GradientDrawable g = new GradientDrawable(); g.setColor(0xFF171920); g.setCornerRadius(px(24)); l.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = px(14); box.addView(l, p);
        text(l, t, 13, 0xFF9AA0AE, true); return l;
    }
    TextView text(LinearLayout l, String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setPadding(0, px(4), 0, px(4)); t.setLineSpacing(px(3), 1);
        if (bold) t.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false)); l.addView(t); return t;
    }
    TextView link(LinearLayout l, Runnable r) { TextView t = text(l, "", 16, 0xFFFFFFFF, false); t.setMinHeight(px(48)); t.setGravity(Gravity.CENTER_VERTICAL); t.setOnClickListener(v -> r.run()); return t; }
    void slide(LinearLayout l, String name, String k, int min, int max, int def) {
        TextView t = text(l, "", 15, 0xFFFFFFFF, false); SeekBar s = new SeekBar(this); s.setMin(min); s.setMax(max); s.setProgress(sp.getInt(k, def)); t.setText(name + ": " + s.getProgress());
        s.setProgressTintList(ColorStateList.valueOf(0xFF7CF5C4)); s.setThumbTintList(ColorStateList.valueOf(0xFF7CF5C4)); s.setContentDescription(name);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean u) { t.setText(name + ": " + v); if (u) sp.edit().putInt(k, v).apply(); }
            public void onStartTrackingTouch(SeekBar b) {} public void onStopTrackingTouch(SeekBar b) {} });
        l.addView(s, new LinearLayout.LayoutParams(-1, px(40)));
    }
    void sw(LinearLayout l, String name, String k) { sw(l, name, k, true); }
    void sw(LinearLayout l, String name, String k, boolean def) {
        Switch s = toggle(); s.setText(name); s.setTextSize(16); s.setTextColor(0xFFFFFFFF); s.setMinHeight(px(48)); s.setChecked(sp.getBoolean(k, def));
        s.setOnCheckedChangeListener((v, on) -> sp.edit().putBoolean(k, on).apply()); l.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }
}
