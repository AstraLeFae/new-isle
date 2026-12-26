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

/** Экран настроек. */
public class MainActivity extends Activity {
    LinearLayout box; SharedPreferences sp; float d; TextView st1, st2, st3;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); sp = Hub.prefs(this); d = getResources().getDisplayMetrics().density;
        had = Sys.allowed(this); box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(0xFF0B0C10); sv.setClipToPadding(false); sv.addView(box);
        sv.setOnApplyWindowInsetsListener((v, i) -> { Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(px(16) + s.left, s.top + px(150), px(16) + s.right, s.bottom + px(24)); return i; });
        setContentView(sv);
        getWindow().getInsetsController().setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        text(box, "Open Isle", 30, 0xFFFFFFFF, true); text(box, "Без интернета и рекламы. Все данные остаются на телефоне.", 14, 0xFF9AA0AE, false);
        LinearLayout c = card("Главный переключатель"); master(c);
        c = card("Доступы");
        st1 = link(c, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        st2 = link(c, () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, NotifService.class).flattenToString())));
        st3 = link(c, () -> {
            if (Sys.allowed(this) || sp.getBoolean("asked", false) && !shouldShowRequestPermissionRationale(android.Manifest.permission.BLUETOOTH_CONNECT)) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())));
            else { sp.edit().putBoolean("asked", true).apply(); requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 1); }
        });
        c = card("Проверка"); TextView demo = link(c, () -> { if (Hub.island != null) Hub.island.demo(); else Toast.makeText(this, "Сначала включите специальные возможности", Toast.LENGTH_LONG).show(); });
        demo.setText("▶  Показать все анимации");
        c = card("Размер и положение");
        slide(c, "Ширина с событием", "w", 90, 140, 122); slide(c, "Ширина в покое", "iw", 50, 140, 92); slide(c, "Высота", "h", 24, 44, 34); slide(c, "Выше / ниже", "y", -30, 30, 0); slide(c, "Левее / правее", "x", -30, 30, 0);
        c = card("Что показывать");
        sw(c, "Таблетка, когда ничего нет", "idle"); sw(c, "Музыка", "media"); sw(c, "Таймеры, звонки, загрузки", "ongoing"); sw(c, "Уведомления", "notif"); sw(c, "Сразу раскрывать уведомления", "peek", false); sw(c, "Зарядка", "charge");
        sw(c, "Звук, режимы, наушники, батарея, фонарик", "sys"); sw(c, "Заряд беспроводных наушников", "buds"); sw(c, "Замочек при разблокировке", "unlock"); sw(c, "Точка: камера или микрофон заняты", "priv"); sw(c, "Второй пузырёк для двух событий", "bubble");
        c = card("Вид плеера"); player(c);
        c = card("Эффекты в покое"); effects(c);
        if (Sys.samsung(this)) { c = card("Now Bar от Samsung"); nowBar(c);
        text(c, "Плашка Samsung слева у часов: музыка, таймеры, звонки. Если включить её вместе с островом, события будут видны дважды.", 14, 0xFFB8BCC8, false); }
        c = card("Всплывающие уведомления Android"); heads(c);
        text(c, "Выключите, чтобы уведомления показывал только остров. В горизонтальном режиме и при выключенном острове они вернутся сами. В шторке уведомления остаются всегда.", 14, 0xFFB8BCC8, false);
        c = card("Жесты"); sw(c, "Как у iPhone: нажатие открывает приложение, удержание раскрывает", "iphone", false);
        text(c, "Обычно: нажатие раскрывает, удержание открывает приложение\nНа второй пузырёк: поменять события местами\nВлево или вправо: следующее событие или спрятать\nНа пустой остров: вернуть спрятанное\nВверх: свернуть\nВниз: шторка уведомлений", 14, 0xFFB8BCC8, false);
    }
    @Override protected void onResume() {
        super.onResume();
        boolean a = Hub.island != null, n = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, NotifService.class));
        st1.setText((a ? "✓  " : "○  ") + "Специальные возможности: рисовать остров"); st1.setTextColor(a ? 0xFF7CF5C4 : 0xFFFFB454);
        st2.setText((n ? "✓  " : "○  ") + "Доступ к уведомлениям: музыка и события"); st2.setTextColor(n ? 0xFF7CF5C4 : 0xFFFFB454);
        long t = Idle.timeout(this); fxHint.setText("Через 30 секунд без касаний, если телефон лежит неподвижно. Касание или движение убирает. Во время видео, музыки и звонков не появляется." + (t < Idle.LONG ? "\nСейчас экран гаснет слишком быстро: в настройках дисплея нужно 5 минут или больше." : "")); fxHint.setTextColor(t < Idle.LONG ? 0xFFFFB454 : 0xFFB8BCC8);
        Sys.rescue(this); style(); budsNow(); boolean h = Sys.allowed(this); st3.setText((h ? "✓  " : "○  ") + "Устройства поблизости: заряд наушников"); st3.setTextColor(h ? 0xFF7CF5C4 : 0xFFFFB454);
    }
    /** Выбор полосы трека; после выбора остров сразу показывает плеер. */
    void player(LinearLayout l) {
        RadioGroup g = new RadioGroup(this); String[] n = {"Переливы, как в шторке Samsung", "Ровная полоса, как у iPhone", "Столбики, как у голосовых", "Волна с кружком (прежняя)", "Волна с чёрточкой, как в чистом Android"};
        for (int i = 0; i < n.length; i++) {
            RadioButton b = new RadioButton(this); b.setId(i + 1); b.setText(n[i]); b.setTextSize(16); b.setTextColor(0xFFFFFFFF); b.setMinHeight(px(48)); b.setButtonTintList(ColorStateList.valueOf(0xFF7CF5C4)); final int k = i;
            b.setOnClickListener(v -> { sp.edit().putInt("bar", k).apply(); ((ScrollView) box.getParent()).smoothScrollTo(0, Math.max(0, l.getTop() - px(36))); if (Hub.island != null) Hub.island.showPlayer(); }); g.addView(b, new RadioGroup.LayoutParams(-1, -2));
        }
        g.check(sp.getInt("bar", 0) + 1); l.addView(g, new LinearLayout.LayoutParams(-1, -2));
    }
    TextView fxHint;
    /** Сценка под островом, когда телефон лежит без дела. */
    void effects(LinearLayout l) {
        sw(l, "Показывать сценку, когда телефон лежит", "fx", false);
        fxHint = text(l, "", 14, 0xFFB8BCC8, false);
        RadioGroup g = new RadioGroup(this);
        for (int i = 0; i <= Scene.N; i++) {
            RadioButton b = new RadioButton(this); b.setId(100 + i); b.setText(i < Scene.N ? Scene.NAMES[i] : "Все по очереди"); b.setTextSize(16); b.setTextColor(0xFFFFFFFF); b.setMinHeight(px(48)); b.setButtonTintList(ColorStateList.valueOf(0xFF7CF5C4)); final int k = i;
            b.setOnClickListener(v -> { sp.edit().putInt("fxn", k).apply(); ((ScrollView) box.getParent()).smoothScrollTo(0, Math.max(0, l.getTop() + px(20))); if (Hub.island != null) Hub.island.idle.preview(); }); g.addView(b, new RadioGroup.LayoutParams(-1, -2));
        }
        g.check(100 + sp.getInt("fxn", 0)); l.addView(g, new LinearLayout.LayoutParams(-1, -2));
    }
    boolean had;
    void budsNow() { boolean h = Sys.allowed(this); if (h && !had && Hub.island != null) Hub.island.sys.show(); had = h; }
    /** Разрешение получено: сразу показать заряд, чтобы было видно, что работает. */
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        budsNow();
    }
    static final String NOW_BAR = "quickstar_indicator_hide_ongoing_chip"; // вопреки названию: 1 = видна, 0 = скрыта
    boolean nowBarOn() {
        try { return Settings.Secure.getInt(getContentResolver(), NOW_BAR, 1) == 1; }
        catch (SecurityException e) { return sp.getBoolean("nowbar", false); }
    }
    void nowBar(LinearLayout l) {
        Switch s = toggle(); s.setText("Показывать Now Bar"); s.setTextSize(16); s.setTextColor(0xFFFFFFFF); s.setMinHeight(px(48)); s.setChecked(nowBarOn());
        s.setOnClickListener(v -> {
            boolean on = s.isChecked();
            if (!setNowBar(on)) s.setChecked(!on);
        });
        l.addView(s, new LinearLayout.LayoutParams(-1, -2)); bar = s;
    }
    boolean secure() { return checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    TextView back, brief;
    void openStyle() { try { startActivity(new Intent("android.settings.NOTIFICATION_POPUP_STYLE_SETTINGS")); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); } }
    /** Стиль «Кратко» у Samsung приложениям менять нельзя, поэтому только подсказываем и открываем нужный экран. */
    void style() {
        int e = Sys.samsung(this) ? Settings.System.getInt(getContentResolver(), "edge_lighting", -1) : -1; boolean on = sp.getBoolean("master", true);
        back.setText("Всплывающие уведомления сейчас в стиле «Подробно». Вернуть «Кратко»  ›"); back.setTextColor(0xFFFFB454); back.setVisibility(e == 0 && !on ? View.VISIBLE : View.GONE);
        brief.setText("Ещё мешают краткие плашки Samsung: выберите «Подробно»  ›"); brief.setTextColor(0xFFFFB454); brief.setVisibility(e == 1 && on && !sp.getBoolean("heads", true) ? View.VISIBLE : View.GONE);
    }
    void heads(LinearLayout l) {
        Switch s = toggle(); s.setText("Показывать всплывающие"); s.setTextSize(16); s.setTextColor(0xFFFFFFFF); s.setMinHeight(px(48)); s.setChecked(sp.getBoolean("heads", true));
        s.setOnClickListener(v -> {
            if (!secure()) { s.setChecked(true); Toast.makeText(this, "Нужно разрешение WRITE_SECURE_SETTINGS, его выдают через adb", Toast.LENGTH_LONG).show(); return; }
            sp.edit().putBoolean("heads", s.isChecked()).apply(); style();
        });
        l.addView(s, new LinearLayout.LayoutParams(-1, -2)); brief = link(l, this::openStyle);
    }
    Switch bar;
    boolean setNowBar(boolean on) {
        try { Settings.Secure.putInt(getContentResolver(), NOW_BAR, on ? 1 : 0); sp.edit().putBoolean("nowbar", on).apply(); return true; }
        catch (SecurityException e) { Toast.makeText(this, "Нет разрешения. Можно вручную: Good Lock → QuickStar → Ongoing Chip", Toast.LENGTH_LONG).show(); return false; }
    }
    /** Остров или обычный Android: прячет одно и возвращает другое. */
    void master(LinearLayout l) {
        Switch s = toggle(); s.setText("Остров включён"); s.setTextSize(20); s.setTextColor(0xFFFFFFFF); s.setMinHeight(px(56)); s.setChecked(sp.getBoolean("master", true));
        s.setOnClickListener(v -> { boolean on = s.isChecked(); sp.edit().putBoolean("master", on).apply(); if (Sys.samsung(this) && secure() && setNowBar(!on) && bar != null) bar.setChecked(!on); style(); });
        l.addView(s, new LinearLayout.LayoutParams(-1, -2));
        text(l, "Выключите, чтобы вернуть обычный Android: остров исчезнет, " + (Sys.samsung(this) ? "Now Bar от Samsung и " : "") + "всплывающие уведомления появятся. Настройки сохранятся.", 14, 0xFFB8BCC8, false);
        back = link(l, this::openStyle);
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
