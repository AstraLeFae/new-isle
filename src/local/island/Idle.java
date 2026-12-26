package local.island;
import android.app.KeyguardManager;
import android.content.Context;
import android.hardware.*;
import android.os.*;
import android.provider.Settings;

/** Эффекты в покое: экран включён, телефон лежит неподвижно, 30 секунд нет касаний. */
final class Idle implements SensorEventListener {
    static final long WAIT = 30000, LONG = 300000;
    final IslandService s; final Handler ui = new Handler(Looper.getMainLooper()); final Runnable check = this::check, end = this::stop; final SensorManager sm; final Sensor acc;
    long touched; float shake; String why = "";
    float[] base; int n; long from; boolean listening, preview; int turn = -1;
    Idle(IslandService s) { this.s = s; sm = s.getSystemService(SensorManager.class); acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); }

    boolean enabled() { return s.sp.getBoolean("fx", false) && s.on("master"); }
    static long timeout(Context c) { return Settings.System.getLong(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 0); }
    boolean free() { return s.v != null && s.v.awake && !s.v.want && s.v.lock == 0 && !s.getSystemService(KeyguardManager.class).isKeyguardLocked(); }
    /** Касание, включение экрана или смена настроек: убрать сценку и отсчитывать заново. */
    void touch() { touched = SystemClock.uptimeMillis(); stop(); if (enabled()) ui.postDelayed(check, WAIT); }
    void check() {
        ui.removeCallbacks(check); if (!enabled() || s.v == null || !s.v.awake) return; // включение экрана запустит отсчёт снова
        if (!free() || timeout(s) < LONG) { why = "занят или короткий таймаут"; ui.postDelayed(check, WAIT); return; }
        listen(true); if (acc == null) show(-1);
    }
    void listen(boolean on) {
        if (on == listening || acc == null) return; listening = on; base = null; n = 0;
        if (on) { from = SystemClock.uptimeMillis(); sm.registerListener(this, acc, 100000, ui); } else sm.unregisterListener(this);
    }
    @Override public void onSensorChanged(SensorEvent e) {
        if (!listening || s.v == null) return;
        if (base == null) { base = e.values.clone(); return; }
        float m = 0; for (int i = 0; i < 3; i++) m = Math.max(m, Math.abs(e.values[i] - base[i]));
        shake = m; boolean on = s.v.scene >= 0; n = m > (on ? 1.8f : .35f) ? n + 1 : 0;
        if (n >= (on ? 2 : 1)) { if (on) touch(); else { why = "движение " + m; listen(false); ui.postDelayed(check, 10000); } return; } // в руках, проверим позже
        if (!on && SystemClock.uptimeMillis() - from > 1500) { if (free()) show(-1); else { listen(false); ui.postDelayed(check, WAIT); } }
    }
    @Override public void onAccuracyChanged(Sensor x, int a) {}
    void show(int k) {
        if (k < 0) k = s.sp.getInt("fxn", 0); if (k >= Scene.N) k = turn = (turn + 1) % Scene.N;
        s.v.setScene(k);
    }
    /** Показ из настроек: 10 секунд, без ожидания. */
    void preview() { if (s.v == null || !s.v.awake || !s.on("master")) return; stop(); s.v.expand(false); preview = true; show(-1); ui.postDelayed(end, 10000); }
    void stop() { boolean p = preview; preview = false; ui.removeCallbacks(check); ui.removeCallbacks(end); listen(false); if (s.v != null) s.v.setScene(-1); if (p && enabled()) ui.postDelayed(check, WAIT); }
    /** Экран погас, событие раскрыто или показан замок. */
    void sync() { if (s.v != null && s.v.scene >= 0 && !free()) touch(); }
}
