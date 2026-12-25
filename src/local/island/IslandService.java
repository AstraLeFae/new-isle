package local.island;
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
    WindowManager wm; IslandView v; WindowManager.LayoutParams lp; String chosen; SharedPreferences sp;
    final Handler ui = new Handler(Looper.getMainLooper()); final Runnable later = this::update;
    final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_POWER_CONNECTED.equals(i.getAction())) ui.postDelayed(IslandService.this::charge, 600);
            update();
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
        config(); wm.addView(v, lp); Hub.island = this;
        IntentFilter f = new IntentFilter();
        for (String a : new String[]{Intent.ACTION_POWER_CONNECTED, Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT}) f.addAction(a);
        registerReceiver(rx, f, Context.RECEIVER_NOT_EXPORTED);
        update();
    }
    void config() {
        float d = getResources().getDisplayMetrics().density; Rect b = wm.getMaximumWindowMetrics().getBounds(), cut = null;
        try { DisplayCutout dc = wm.getMaximumWindowMetrics().getWindowInsets().getDisplayCutout(); if (dc != null) cut = dc.getBoundingRectTop(); } catch (Exception ignored) {}
        boolean has = cut != null && !cut.isEmpty();
        v.cam = has ? cut.width() : 24 * d;
        v.cy = (has ? cut.bottom * .58f : 22 * d) + sp.getInt("y", 0) * d / 2;
        v.ch = sp.getInt("h", 34) * d; v.idleW = sp.getInt("iw", 92) * d; v.cwBase = Math.min(140, sp.getInt("w", 122)) * d;
        v.expW = Math.min(Math.min(b.width(), b.height()) - 8 * d, 420 * d); v.idle = sp.getBoolean("idle", true);
        lp.x = Math.round((has ? cut.exactCenterX() - b.width() / 2f : 0) + sp.getInt("x", 0) * d / 2);
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences s, String k) { config(); update(); }
    @Override public void onConfigurationChanged(Configuration c) { if (v != null) { v.d = getResources().getDisplayMetrics().density; config(); update(); } }

    boolean on(String k) { return sp.getBoolean(k, true); }
    List<Act> acts() {
        List<Act> l = new ArrayList<>(); boolean locked = getSystemService(KeyguardManager.class).isKeyguardLocked();
        long now = System.currentTimeMillis();
        if (Hub.flash != null) {
            long left = Hub.flash.until - now;
            if (left <= 0 && !v.want) Hub.flash = null;
            else if (Hub.flash.type == Act.CHARGE || !locked) { l.add(Hub.flash); ui.postDelayed(later, Math.max(300, left + 20)); }
        }
        if (!locked && on("ongoing")) for (Act a : Hub.ongoing.values()) if (a.call) l.add(a);
        if (Hub.media != null && on("media")) {
            long left = Hub.media.playing ? 1 : Hub.pausedAt + 60000 - now;
            if (left > 0 || v.want) { l.add(Hub.media); if (!Hub.media.playing) ui.postDelayed(later, Math.max(1000, left + 20)); }
        }
        if (!locked && on("ongoing")) for (Act a : Hub.ongoing.values()) if (!a.call) l.add(a);
        return l;
    }
    void update() {
        if (v == null) return;
        ui.removeCallbacks(later);
        List<Act> l = acts(); Act a = l.isEmpty() ? null : l.get(0);
        if (a != null && a != Hub.flash) for (Act b : l) if (b.key.equals(chosen)) a = b;
        // раскрытое событие не подменяем, пока человек с ним работает
        if (v.want && v.cur != null) for (Act b : l) if (b.key.equals(v.cur.key)) a = b;
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        v.awake = !land && getSystemService(PowerManager.class).isInteractive();
        v.setAct(a);
    }
    /** Сразу раскрыть уведомление и свернуть через 4,5 секунды. */
    void peek(Act a) {
        if (v == null || v.cur != a || v.want) return;
        v.expand(true); v.ui.removeCallbacks(v.autoClose); v.ui.postDelayed(v.autoClose, 4500);
    }
    void charge() {
        if (!on("charge")) return;
        int pct = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        Act a = new Act("charge", Act.CHARGE); a.chip = pct + "%"; a.color = pct < 20 ? 0xFFFFB454 : 0xFF5BE584; Hub.flash(a, 4500);
    }
    Bitmap own() { return Hub.notif == null ? null : Hub.notif.icon(getPackageName()); }
    /** Показ возможностей без настоящих уведомлений. */
    void demo() {
        charge();
        ui.postDelayed(() -> { Act a = new Act("demo", Act.NOTIF); a.app = "Остров"; a.title = "Привет!"; a.text = "Так выглядит уведомление"; a.color = 0xFF9D8CFF; a.icon = own(); Hub.flash(a, 5000); }, 5000);
        ui.postDelayed(() -> { if (v != null) v.expand(true); }, 7000);
        ui.postDelayed(() -> { if (v != null) v.expand(false); }, 10000);
        ui.postDelayed(() -> { Act a = new Act("demo2", Act.ONGOING); a.app = "Таймер"; a.title = "Чай"; a.chrono = a.down = true; a.when = System.currentTimeMillis() + 90000; a.max = 100; a.prog = 40; a.color = 0xFFFFB454; a.icon = own(); Hub.ongoing.put("demo2", a); chosen = "demo2"; update(); }, 11000);
        ui.postDelayed(() -> { if (v != null) v.expand(true); }, 13000);
        ui.postDelayed(() -> { if (v != null) v.expand(false); Hub.ongoing.remove("demo2"); update(); }, 17000);
    }

    @Override public void layoutNeeded() {
        if (v == null || !v.isAttachedToWindow()) return;
        boolean big = v.big(); float d = v.d, top = v.top();
        int w = Math.round(big ? v.expW * 1.06f : v.collapsedW()), h = Math.round(big ? top + Math.max(v.h.x, v.h.t) * 1.1f + 8 * d : top + v.ch * 1.1f + 6 * d);
        int fl = lp.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (v.cur == null || v.vis.t == 0) fl |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; // пустой остров не мешает шторке
        if (w == v.lastW && h == v.lastH && fl == lp.flags && lp.x == v.lastX) return;
        lp.width = v.lastW = w; lp.height = v.lastH = h; v.lastX = lp.x; lp.flags = fl;
        wm.updateViewLayout(v, lp); v.invalidate();
    }
    @Override public void openAct(Act a) {
        PendingIntent pi = a.open != null ? a.open : a.mc != null ? a.mc.getSessionActivity() : null;
        try {
            if (pi != null) {
                ActivityOptions o = ActivityOptions.makeBasic();
                if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                pi.send(this, 0, null, null, null, null, o.toBundle());
            } else if (a.mc != null) { Intent i = getPackageManager().getLaunchIntentForPackage(a.mc.getPackageName()); if (i != null) startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        } catch (Exception ignored) {}
        if (a.type == Act.NOTIF) { Hub.flash = null; update(); }
    }
    @Override public void nextAct() {
        List<Act> l = acts(); if (l.size() < 2 || v.cur == null) return;
        int i = 0; for (int k = 0; k < l.size(); k++) if (l.get(k).key.equals(v.cur.key)) i = k;
        if (v.cur == Hub.flash) Hub.flash = null;
        chosen = l.get((i + 1) % l.size()).key; update();
    }
    @Override public void shade() { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        Hub.island = null; ui.removeCallbacksAndMessages(null);
        if (v != null) { unregisterReceiver(rx); sp.unregisterOnSharedPreferenceChangeListener(this); wm.removeView(v); v = null; }
        super.onDestroy();
    }
}
