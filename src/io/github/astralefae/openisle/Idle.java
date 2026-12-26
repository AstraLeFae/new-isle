package io.github.astralefae.openisle;
import android.app.KeyguardManager;
import android.content.Context;
import android.hardware.*;
import android.media.*;
import android.os.*;
import android.provider.Settings;

/** Эффекты в покое: экран включён, телефон лежит неподвижно, 30 секунд нет касаний. */
final class Idle implements SensorEventListener {
    static final long WAIT = 30000, LONG = 300000;
    final IslandService s; final Handler ui = new Handler(Looper.getMainLooper()); final Runnable check = this::check, end = this::stop; final SensorManager sm; final Sensor acc;
    long touched; float shake; String why = "";
    float[] base; int n; long from; boolean listening, preview; final Runnable next = this::next;
    Idle(IslandService s) { this.s = s; sm = s.getSystemService(SensorManager.class); acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); }

    boolean enabled() { return s.sp.getBoolean("fx", false) && s.on("master"); }
    static long timeout(Context c) { return Settings.System.getLong(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 0); }
    boolean free() { return s.v != null && s.v.awake && !s.v.want && s.v.lock == 0 && !s.getSystemService(KeyguardManager.class).isKeyguardLocked(); }
    /** Видео, музыка, игра со звуком или разговор: не мешаем. Плеер с нулевой громкостью тоже считается. */
    boolean media() {
        AudioManager a = s.sys.am; if (Hub.media != null && Hub.media.playing || a.isMusicActive() || a.getMode() != AudioManager.MODE_NORMAL) return true;
        for (AudioPlaybackConfiguration c : a.getActivePlaybackConfigurations()) { int u = c.getAudioAttributes().getUsage(); if (u == AudioAttributes.USAGE_MEDIA || u == AudioAttributes.USAGE_GAME || u == AudioAttributes.USAGE_UNKNOWN) return true; }
        return false;
    }
    final AudioManager.AudioPlaybackCallback sound = new AudioManager.AudioPlaybackCallback() { @Override public void onPlaybackConfigChanged(java.util.List<AudioPlaybackConfiguration> l) { sync(); } };
    /** Касание, включение экрана или смена настроек: убрать сценку и отсчитывать заново. */
    void touch() { touched = SystemClock.uptimeMillis(); stop(); if (enabled()) ui.postDelayed(check, WAIT); }
    void check() {
        ui.removeCallbacks(check); if (!enabled() || s.v == null || !s.v.awake) return; // включение экрана запустит отсчёт снова
        if (!free() || media() || timeout(s) < LONG) { why = media() ? "играет медиа" : "занят или короткий таймаут"; ui.postDelayed(check, WAIT); return; }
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
        if (!on && SystemClock.uptimeMillis() - from > 1500) { if (free() && !media()) show(-1); else { listen(false); ui.postDelayed(check, WAIT); } }
    }
    @Override public void onAccuracyChanged(Sensor x, int a) {}
    void show(int k) {
        if (k < 0) k = s.sp.getInt("fxn", 0); ui.removeCallbacks(next);
        if (k >= Scene.N) { k = (s.sp.getInt("fxt", -1) + 1) % Scene.N; s.sp.edit().putInt("fxt", k).apply(); ui.postDelayed(next, 40000); } // очередь помним и после перезапуска
        s.v.setScene(k);
    }
    void next() { if (s.v != null && s.v.scene >= 0 && !preview) show(-1); }
    /** Показ из настроек: 10 секунд, без ожидания. */
    void preview() { preview(-1); }
    void preview(int k) { if (s.v == null || !s.v.awake || !s.on("master")) return; stop(); s.v.expand(false); preview = true; show(k); ui.postDelayed(end, 10000); }
    void stop() { boolean p = preview; preview = false; ui.removeCallbacks(check); ui.removeCallbacks(end); ui.removeCallbacks(next); listen(false); if (s.v != null) s.v.setScene(-1); if (p && enabled()) ui.postDelayed(check, WAIT); }
    /** Экран погас, событие раскрыто или показан замок. */
    void sync() { if (s.v != null && s.v.scene >= 0 && (!free() || !preview && media())) touch(); }
}
