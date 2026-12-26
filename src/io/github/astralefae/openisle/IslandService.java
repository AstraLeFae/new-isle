package io.github.astralefae.openisle;
import android.accessibilityservice.AccessibilityService;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import java.util.*;

/** Держит окно острова поверх строки состояния. События экрана не запрашивает. */
public class IslandService extends AccessibilityService implements IslandView.Host, SharedPreferences.OnSharedPreferenceChangeListener {
    Sys sys; Idle idle; WindowManager wm; IslandView v; WindowManager.LayoutParams lp; String chosen; SharedPreferences sp;
    final Handler ui = new Handler(Looper.getMainLooper()); final Runnable later = this::update;
    final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction()) || Intent.ACTION_USER_PRESENT.equals(i.getAction())) ui.post(() -> { if (idle != null) idle.touch(); });
            if (!sys.event(i, isInitialStickyBroadcast())) update();
        }
    };

    @Override protected void onServiceConnected() {
        if (v != null) return;
        wm = getSystemService(WindowManager.class); sp = Hub.prefs(this); sp.registerOnSharedPreferenceChangeListener(this);
        v = new IslandView(this, this);
        lp = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; lp.setTitle("Island");
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setFitInsetsTypes(0);
        if (Build.VERSION.SDK_INT >= 34) lp.setCanPlayMoveAnimation(false);
        config(); wm.addView(v, lp); Hub.island = this; sys = new Sys(this); idle = new Idle(this);
        IntentFilter f = new IntentFilter();
        for (String a : new String[]{Intent.ACTION_POWER_CONNECTED, Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT, Intent.ACTION_BATTERY_CHANGED, Intent.ACTION_AIRPLANE_MODE_CHANGED,
            android.media.AudioManager.RINGER_MODE_CHANGED_ACTION, NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED, PowerManager.ACTION_POWER_SAVE_MODE_CHANGED}) f.addAction(a);
        registerReceiver(rx, f, Context.RECEIVER_NOT_EXPORTED);
        Journal.add("остров запущен"); sys.start(); update(); idle.touch(); sys.am.registerAudioPlaybackCallback(idle.sound, ui);
    }
    Geo geo; String screen = "", shape = ""; int[] fake;
    /** Место и размеры под этот экран: вырез, строку состояния и плотность берём у системы. */
    void config() {
        float d = getResources().getDisplayMetrics().density; Rect b = wm.getMaximumWindowMetrics().getBounds(), cut = null; int sb = 0;
        try {
            WindowInsets in = wm.getMaximumWindowMetrics().getWindowInsets(); sb = in.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
            DisplayCutout dc = in.getDisplayCutout(); if (dc != null) { cut = dc.getBoundingRectTop(); if (dc.getCutoutPath() != null) { RectF pb = new RectF(); dc.getCutoutPath().computeBounds(pb, true); shape = pb.toShortString(); } }
        } catch (Exception ignored) {}
        if (cut == null) cut = new Rect();
        if (fake != null) { cut = new Rect(fake[0], 0, fake[1], fake[2]); sb = fake[3]; }
        else if (sp.getInt("ver", 0) < 6) { // 3.0: центр камеры находим сами; при обновлении остров остаётся на прежнем месте
            SharedPreferences.Editor ed = sp.edit().putInt("ver", 6); boolean old = false;
            try { android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0); old = pi.firstInstallTime != pi.lastUpdateTime; } catch (Exception ignored) {}
            if (old) { float was = cut.isEmpty() ? 22 * d : cut.bottom * .58f, now = Geo.of(b.width(), b.height(), d, cut.left, cut.right, cut.bottom, sb, Geo.W0, Geo.IW0, Geo.H0, 0, 0).cy; ed.putInt("y", Math.max(-30, Math.min(30, sp.getInt("y", 0) + Math.round((was - now) * 2 / d)))); }
            ed.apply();
        }
        Geo g = geo = Geo.of(b.width(), b.height(), d, cut.left, cut.right, cut.bottom, sb, sp.getInt("w", Geo.W0), sp.getInt("iw", Geo.IW0), sp.getInt("h", Geo.H0), sp.getInt("x", 0), sp.getInt("y", 0));
        String was = screen; screen = b.width() + "x" + b.height() + " d=" + d + " вырез=" + cut.toShortString() + " строка=" + sb + " форма=" + shape; if (!screen.equals(was)) Journal.add("экран " + screen + ", камера " + g.kind);
        v.cam = g.cam; v.cy = g.cy; v.ch = g.ch; v.idleW = g.idleW; v.cwBase = g.cwBase; v.expW = g.expW; v.cellPx = g.cell; lp.x = Math.round(g.x);
        v.idle = sp.getBoolean("idle", true); v.iphone = sp.getBoolean("iphone", false); v.bar = sp.getInt("bar", 0);
    }
    /** На телефоне боком остров прячем, на планшетах и раскладушках он остаётся. */
    boolean sideways() { Configuration c = getResources().getConfiguration(); return c.orientation == Configuration.ORIENTATION_LANDSCAPE && c.smallestScreenWidthDp < 600; }
    @Override public void onSharedPreferenceChanged(SharedPreferences s, String k) { if (k != null && !k.equals("fxt")) { dirty.add(k); ui.removeCallbacks(changed); ui.postDelayed(changed, 1500); } config(); update(); if (idle != null && ("fx".equals(k) || "master".equals(k))) idle.touch(); }
    @Override public void onConfigurationChanged(Configuration c) { if (v != null) { v.d = getResources().getDisplayMetrics().density; config(); update(); ui.postDelayed(() -> { if (v != null) { config(); update(); } }, 1500); } } // строка состояния обновляется чуть позже

    final Set<String> dirty = new TreeSet<>(); final Runnable changed = () -> { StringBuilder o = new StringBuilder("настройки:"); for (String k : dirty) o.append(' ').append(k).append('=').append(sp.getAll().get(k)); dirty.clear(); Journal.add(o.toString()); };
    boolean on(String k) { return sp.getBoolean(k, true); }
    List<Act> acts() {
        List<Act> l = new ArrayList<>(); boolean locked = getSystemService(KeyguardManager.class).isKeyguardLocked();
        long now = System.currentTimeMillis();
        if (Hub.flash != null) {
            long left = Hub.flash.until - now;
            if (left <= 0 && !v.want) Hub.flash = null;
            else if (Hub.flash.type >= Act.CHARGE || !locked) { l.add(Hub.flash); ui.postDelayed(later, Math.max(300, left + 20)); }
        }
        if (v.lock > 0) l.add(lockAct);
        if (!locked && on("ongoing")) for (Act a : Hub.ongoing.values()) if (a.call) l.add(a);
        if (Hub.media != null && on("media")) {
            long left = Hub.media.playing ? 1 : Hub.pausedAt + 60000 - now;
            if (left > 0 || v.want) { l.add(Hub.media); if (!Hub.media.playing) ui.postDelayed(later, Math.max(1000, left + 20)); }
        }
        if (!locked && on("ongoing")) for (Act a : Hub.ongoing.values()) if (!a.call) l.add(a);
        if (on("sys")) l.addAll(Hub.system.values());
        if (!Hub.hidden.isEmpty()) { Set<String> k = new HashSet<>(); for (Act a : l) k.add(a.key); Hub.hidden.retainAll(k); l.removeIf(a -> a != Hub.flash && Hub.hidden.contains(a.key)); }
        return l;
    }
    static final String HEADS = "heads_up_notifications_enabled";
    /** Всплывающие уведомления Android прячем, только пока остров сам их показывает. Если переключатель не трогали, настройку не меняем. */
    boolean denied;
    void popups(boolean alive) {
        if (!sp.contains("heads")) return;
        boolean land = sideways();
        int want = alive && on("master") && on("notif") && !land && Hub.notif != null && !on("heads") ? 0 : 1;
        try { if (android.provider.Settings.Global.getInt(getContentResolver(), HEADS, 1) != want) { android.provider.Settings.Global.putInt(getContentResolver(), HEADS, want); Journal.add("всплывающие Android: " + (want == 1 ? "показаны" : "скрыты")); } } catch (SecurityException e) { if (!denied) Journal.add("всплывающие Android скрыть нельзя: нет разрешения"); denied = true; }
    }
    void update() {
        if (v == null) return;
        popups(true);
        ui.removeCallbacks(later);
        if (!on("master")) { Hub.flash = null; v.want = false; v.awake = false; v.lock = 0; v.setAct(null, null); if (idle != null) idle.sync(); return; } // обычный Android
        List<Act> l = acts(); Act a = l.isEmpty() ? null : l.get(0);
        if (a != null && a != Hub.flash) for (Act b : l) if (b.key.equals(chosen) && v.lock == 0) a = b;
        // раскрытое событие не подменяем, пока человек с ним работает
        if (v.want && v.cur != null) for (Act b : l) if (b.key.equals(v.cur.key)) a = b;
        boolean land = sideways();
        v.awake = !land && getSystemService(PowerManager.class).isInteractive();
        Act sec = null; if (on("bubble")) for (Act b : l) if (b != a && b != Hub.flash) { sec = b; break; }
        v.setAct(a, sec); lockPoll.run(); if (idle != null) idle.sync();
    }
    void info(int glyph, String title, String text, String chip, int color, long ms, Act.Btn... b) {
        Act a = new Act("i" + ++infoN, Act.INFO); a.glyph = glyph; a.app = "Телефон"; a.title = title; a.text = text; a.chip = chip; a.color = color; a.btns.addAll(Arrays.asList(b)); Hub.flash(a, ms);
    }
    int infoN;
    /** Проверка через adb: dumpsys activity service io.github.astralefae.openisle/.IslandService buds */
    @Override protected void dump(java.io.FileDescriptor fd, java.io.PrintWriter o, String[] args) {
        List<String> l = args == null ? new ArrayList<>() : Arrays.asList(args);
        if (l.contains("log")) { o.print(Journal.read()); return; }
        if (l.contains("report")) { o.print(Report.build(this, new ArrayList<>(), "", Journal.read())); return; }
        if (l.contains("fx")) { // dumpsys … fx [on|off] [номер сценки] [show]
            ui.post(() -> { if (l.contains("on") || l.contains("off")) sp.edit().putBoolean("fx", l.contains("on")).apply(); int k = -1; for (int i = 0; i <= Scene.N; i++) if (l.contains("" + i)) k = i; if (l.contains("show")) idle.preview(k); else if (k >= 0) sp.edit().putInt("fxn", k).apply(); }); // show выбор не сохраняет
            o.println("эффекты=" + sp.getBoolean("fx", false) + " сценка=" + sp.getInt("fxn", 0) + " показана=" + v.scene + " таймаут=" + Idle.timeout(this) + " датчик=" + idle.listening + " свободен=" + idle.free() + " касание=" + (SystemClock.uptimeMillis() - idle.touched) / 1000 + "с тряска=" + idle.shake + " медиа=" + idle.media() + " причина=" + idle.why + " ждёт=" + idle.ui.hasCallbacks(idle.check)); return;
        }
        if (l.contains("player")) { ui.post(this::showPlayer); return; }
        if (l.contains("prefs")) { // настройки: показать или задать через adb, например prefs y=i3 fx=btrue
            SharedPreferences.Editor ed = sp.edit(); for (String t : l) { int q = t.indexOf('='); if (q > 0) { String val = t.substring(q + 2); if (t.charAt(q + 1) == 'i') ed.putInt(t.substring(0, q), Integer.parseInt(val)); else ed.putBoolean(t.substring(0, q), Boolean.parseBoolean(val)); } } ed.apply();
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) o.println("P " + e.getKey() + "=" + (e.getValue() instanceof Integer ? "i" : "b") + e.getValue()); return;
        }
        if (l.contains("geo")) { // dumpsys … geo [other|samsung]: размеры и проверка вида настроек на чужом телефоне
            for (String t : l) if (t.startsWith("cut=")) ui.post(() -> { fake = null; if (!t.equals("cut=off")) { String[] q = t.substring(4).split(","); fake = new int[4]; for (int i = 0; i < 4; i++) fake[i] = Integer.parseInt(q[i]); } config(); update(); if (fake != null) info(Act.PHONES, "Проверка", "Заряд 87%", "87%", Act.GREEN, 4000); });
            if (l.contains("other") || l.contains("samsung")) ui.post(() -> sp.edit().putBoolean("other", l.contains("other")).apply());
            o.println(screen + " | " + geo.kind + " x=" + geo.x + " cy=" + geo.cy + " ch=" + geo.ch + " w=" + geo.cwBase + " iw=" + geo.idleW + " exp=" + geo.expW + " окно=" + v.getWidth() + "x" + v.getHeight() + " виден=" + v.awake); return;
        }
        if (!l.contains("buds")) return;
        o.println("разрешение=" + Sys.allowed(this) + " sys=" + on("sys") + " buds=" + on("buds") + " master=" + on("master") + " событие=" + (Hub.flash != null) + " раскрыт=" + (v != null && v.want) + " замок=" + (v == null ? -1 : v.lock));
        for (android.media.AudioDeviceInfo d : sys.am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)) if (Sys.wireless(d)) o.println("наушники тип=" + d.getType() + " заряд=" + sys.charge(d));
        ui.post(sys::show);
    }
    /** Входящий звонок, будильник: показать главным и раскрыть. */
    void urgent(Act a) { chosen = a.key; Hub.flash = null; update(); boolean ok = v != null && v.cur == a; Journal.add((a.ring ? "входящий: " : "будильник: ") + (ok ? "карточка раскрыта" : "карточка не показана")); if (ok) v.expand(true, a.ring ? 180000 : 30000); }
    /** Ответили на звонок: карточка больше не нужна. */
    void answered(String key) { if (v != null && v.want && v.cur != null && v.cur.key.equals(key)) v.expand(false); }
    /** Входящий на разблокированном экране не сворачиваем от касания мимо, чтобы «Ответить» не пропало. Убрать можно смахиванием вверх. */
    @Override public boolean sticky(Act a) { return a != null && a.ring && !getSystemService(android.app.KeyguardManager.class).isKeyguardLocked(); }
    static Bundle launch() {
        ActivityOptions o = ActivityOptions.makeBasic();
        if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        return o.toBundle();
    }
    /** Экран блокировки: лицо узнано раньше, чем экран открыт, и сообщения об этом система не шлёт, поэтому сверяемся сами. */
    final Act lockAct = new Act("lock", Act.INFO); { lockAct.glyph = Act.LOCK; lockAct.color = Act.WHITE; lockAct.app = "Телефон"; }
    void lock(int s, boolean anim) {
        if (v == null || v.lock == s) return;
        v.setLock(s, anim); lockAct.title = s == 1 ? "Заблокировано" : "Разблокировано"; ui.post(this::update);
    }
    boolean lockDemo; final Runnable lockPoll = this::pollLock, lockEnd = () -> lock(0, false);
    void pollLock() {
        ui.removeCallbacks(lockPoll); if (v == null || lockDemo) return;
        KeyguardManager k = getSystemService(KeyguardManager.class);
        if (!v.awake || !on("unlock") || !k.isDeviceSecure()) { lock(0, false); return; }
        if (k.isKeyguardLocked()) {
            ui.removeCallbacks(lockEnd); int s = k.isDeviceLocked() ? 1 : 2; lock(s, v.lock == 1); ui.postDelayed(lockPoll, 200);
        } else if (v.lock == 1) { lock(2, true); ui.postDelayed(lockEnd, 900); }
        else if (v.lock == 2) { // код или палец: блокировка уходит раньше, чем доиграет замок, поэтому проверяем ещё раз
            long left = 900 - (SystemClock.uptimeMillis() - v.lockAt);
            if (left <= 0) lock(0, false); else ui.postDelayed(lockPoll, left + 10);
        }
    }
    /** Сразу раскрыть уведомление и свернуть через 4,5 секунды. */
    void peek(Act a) {
        if (v == null || v.cur != a || v.want) return;
        v.expand(true); v.ui.removeCallbacks(v.autoClose); v.ui.postDelayed(v.autoClose, 4500);
    }
    void charge() {
        if (!on("charge")) return;
        int pct = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        Act a = new Act("charge", Act.CHARGE); a.glyph = Act.BOLT; a.chip = pct + "%"; a.color = pct < 20 ? Act.AMBER : Act.GREEN;
        long left = getSystemService(BatteryManager.class).computeChargeTimeRemaining(); a.app = "Батарея"; a.title = "Зарядка: " + pct + "%";
        if (left > 0) a.text = "До полной: " + (left >= 3600000 ? left / 3600000 + " ч " : "") + left / 60000 % 60 + " мин"; Hub.flash(a, 4500);
    }
    Bitmap own() { return Hub.notif == null ? null : Hub.notif.icon(getPackageName()); }
    /** Показ возможностей без настоящих уведомлений. */
    void demo() {
        long t = 0;
        at(t, () -> { lockDemo = true; lock(1, false); }); at(t + 900, () -> lock(2, true)); at(t + 1900, () -> { lock(0, false); lockDemo = false; });
        at(t += 2000, () -> info(Act.MUTE, "Без звука", "", "Тихо", Act.RED, 2200));
        at(t += 2500, () -> info(Act.PHONES, "Наушники", "Заряд 87%", "87%", Act.GREEN, 2200));
        at(t += 2500, this::charge);
        at(t += 2500, () -> { Act a = new Act("demo", Act.NOTIF); a.app = "Open Isle"; a.title = "Привет!"; a.text = "Так выглядит уведомление"; a.color = Act.VIOLET; a.icon = own(); Hub.flash(a, 5000); });
        at(t += 1500, () -> v.expand(true)); at(t += 2500, () -> v.expand(false));
        at(t += 1000, () -> {
            Hub.flash = null;
            Act a = new Act("demo2", Act.ONGOING); a.app = "Таймер"; a.title = "Чай"; a.chrono = a.down = true; a.when = System.currentTimeMillis() + 90000; a.color = Act.AMBER; a.icon = own();
            a.btns.add(new Act.Btn("Пауза", Act.AMBER, () -> {})); a.btns.add(new Act.Btn("Стоп", Act.RED, () -> {})); Hub.ongoing.put(a.key, a);
            Act b = new Act("demo3", Act.ONGOING); b.app = "Доставка"; b.title = "Курьер в пути"; b.text = "Будет через 12 минут"; b.max = 100; b.prog = 65; b.chip = "65%"; b.color = 0xFF5AC8FA; b.icon = own(); Hub.ongoing.put(b.key, b);
            chosen = "demo2"; update(); });
        at(t += 2500, () -> v.expand(true)); at(t += 2500, () -> v.expand(false)); at(t += 1000, () -> select("demo3"));
        at(t += 2500, () -> { Hub.ongoing.remove("demo2"); Hub.ongoing.remove("demo3"); update(); });
    }
    /** Показать плеер после выбора вида полосы: настоящий, если музыка играет, иначе пример. */
    void showPlayer() {
        if (v == null || !on("master")) return;
        if (Hub.media != null && Hub.media.playing && on("media")) { Hub.flash = null; chosen = "media"; update(); if (v.cur == Hub.media) { v.expand(true, 5000); return; } }
        if (Hub.flash == null || !Hub.flash.key.equals("player")) {
            Act a = new Act("player", Act.MEDIA); a.app = "Пример"; a.title = "Название песни"; a.text = "Исполнитель"; a.playing = true; a.dur = 214000; a.pos = 86000; a.posAt = SystemClock.elapsedRealtime(); a.color = 0xFFFFD84D; a.icon = own(); Hub.flash(a, 5000);
        }
        v.expand(true, 5000);
    }
    void at(long ms, Runnable r) { ui.postDelayed(() -> { if (v != null) r.run(); }, ms); }

    @Override public void layoutNeeded() {
        if (v == null || !v.isAttachedToWindow()) return;
        boolean big = v.big(); float d = v.d, top = v.top();
        int w = Math.round(big ? v.expW * 1.06f : v.collapsedW()), h = Math.round(big ? top + Math.max(v.h.x, v.h.t) * 1.1f + 8 * d : top + v.ch * 1.1f + 6 * d);
        if (!big && (v.scene >= 0 || v.fx.x > 0)) { w = Math.max(w, Math.round(v.fxW() * 1.06f + 16 * d)); h = Math.round(top + v.ch + v.fxH() * 1.08f + 16 * d); }
        int fl = lp.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (v.scene < 0 && v.cur == null && Hub.hidden.isEmpty() || v.vis.t == 0) fl |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; // пустой остров не мешает шторке
        if (w == v.lastW && h == v.lastH && fl == lp.flags && lp.x == v.lastX) return;
        lp.width = v.lastW = w; lp.height = v.lastH = h; v.lastX = lp.x; lp.flags = fl;
        wm.updateViewLayout(v, lp); v.invalidate();
    }
    @Override public void openAct(Act a) {
        PendingIntent pi = a.open != null ? a.open : a.mc != null ? a.mc.getSessionActivity() : null;
        try {
            if (pi != null) {
                pi.send(this, 0, null, null, null, null, launch());
            } else if (a.mc != null) { Intent i = getPackageManager().getLaunchIntentForPackage(a.mc.getPackageName()); if (i != null) startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        } catch (Exception e) { Journal.error("открыть событие", e); }
        if (a.type == Act.NOTIF) { Hub.flash = null; update(); }
    }
    @Override public void nextAct() {
        if (v.cur == null) return;
        if (v.cur == Hub.flash) { Hub.flash = null; update(); return; }
        List<Act> l = acts();
        if (l.size() < 2) { Hub.hidden.add(v.cur.key); update(); return; } // одно событие: спрятать, нажатие на остров вернёт
        int i = 0; for (int k = 0; k < l.size(); k++) if (l.get(k).key.equals(v.cur.key)) i = k;
        chosen = l.get((i + 1) % l.size()).key; update();
    }
    @Override public void select(String k) { Hub.flash = null; chosen = k; update(); }
    @Override public void touched() { if (idle != null) idle.touch(); }
    @Override public void restore() { Hub.hidden.clear(); update(); }
    @Override public void shade() { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        Journal.add("остров остановлен"); if (sp != null) popups(false);
        Hub.island = null; ui.removeCallbacksAndMessages(null);
        if (v != null) { sys.stop(); idle.stop(); sys.am.unregisterAudioPlaybackCallback(idle.sound); Hub.system.clear(); unregisterReceiver(rx); sp.unregisterOnSharedPreferenceChangeListener(this); wm.removeView(v); v = null; }
        super.onDestroy();
    }
}
