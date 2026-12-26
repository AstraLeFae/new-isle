package io.github.astralefae.openisle;
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraManager;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import java.util.*;

/** Системные события, как у iPhone. Ни одно не требует разрешений. */
final class Sys {
    final IslandService s; final AudioManager am; final CameraManager cm; final Handler ui = new Handler(Looper.getMainLooper());
    int level = -1; long started, dndAt; final Set<String> busy = new HashSet<>();
    Sys(IslandService s) { this.s = s; am = s.getSystemService(AudioManager.class); cm = s.getSystemService(CameraManager.class); }

    final AudioDeviceCallback dev = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] l) { devices(l, true); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] l) { devices(l, false); }
    };
    void devices(AudioDeviceInfo[] l, boolean on) {
        if (SystemClock.uptimeMillis() - started < 2000 || !s.on("sys")) return; // при запуске приходит список уже подключённых
        for (AudioDeviceInfo d : l) {
            int t = d.getType(); if (!d.isSink()) continue;
            boolean bt = t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_BLE_HEADSET || t == AudioDeviceInfo.TYPE_BLE_SPEAKER;
            if (!bt && t != AudioDeviceInfo.TYPE_WIRED_HEADPHONES && t != AudioDeviceInfo.TYPE_WIRED_HEADSET && t != AudioDeviceInfo.TYPE_USB_HEADSET) continue;
            Journal.add("наушники " + (bt ? "беспроводные" : "проводные") + (on ? " подключены" : " отключены")); ui.removeCallbacksAndMessages(BUDS);
            String n = bt && d.getProductName() != null ? d.getProductName().toString() : "Наушники";
            s.info(Act.PHONES, n, on ? "Подключено" : "Отключено", on ? "✓" : "Откл", on ? Act.GREEN : 0xFFB8BCC8, 3000);
            if (bt && on) { Act shown = Hub.flash; for (long ms : new long[]{0, 1000, 2500, 5000, 9000}) ui.postDelayed(() -> connected(d, shown), BUDS, ms); } return;
        }
    }
    /** Остров не работает, а всплывающие уведомления скрыты им же: вернуть, чтобы ничего не пропало. */
    static void rescue(Context c) {
        if (Hub.island != null || !Hub.prefs(c).contains("heads")) return;
        try { if (Settings.Global.getInt(c.getContentResolver(), IslandService.HEADS, 1) == 0) { Settings.Global.putInt(c.getContentResolver(), IslandService.HEADS, 1); Journal.add("остров не работает, всплывающие Android возвращены"); } } catch (SecurityException ignored) {}
    }
    /** Now Bar и стили уведомлений есть только у Samsung. */
    static boolean samsung(Context c) { return "samsung".equalsIgnoreCase(Build.MANUFACTURER) && !Hub.prefs(c).getBoolean("other", false); }
    // ---------- заряд беспроводных наушников ----------
    static final Object BUDS = new Object(); static final long PAUSE = 10 * 60000; long budsAt = -PAUSE;
    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED; }
    static boolean wireless(AudioDeviceInfo d) { int t = d.getType(); return d.isSink() && (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_BLE_HEADSET || t == AudioDeviceInfo.TYPE_BLE_SPEAKER); }
    /** Проценты или -1, если наушники их не сообщают. */
    int charge(AudioDeviceInfo d) {
        if (!s.on("buds") || !allowed(s)) return -1;
        try {
            BluetoothAdapter b = s.getSystemService(BluetoothManager.class).getAdapter(); int byName = -1;
            java.lang.reflect.Method m = BluetoothDevice.class.getMethod("getBatteryLevel"); // в открытом API этого нет
            for (BluetoothDevice x : b.getBondedDevices()) {
                int v = (Integer) m.invoke(x); if (v < 0 || v > 100) continue;
                if (x.getAddress().equalsIgnoreCase(d.getAddress())) return v;
                if (d.getProductName() != null && (d.getProductName().toString().equals(x.getName()) || d.getProductName().toString().equals(x.getAlias()))) byName = v;
            }
            return byName;
        } catch (Exception e) { android.util.Log.w("Island", "заряд наушников: " + e); Journal.error("заряд наушников", e); return -1; }
    }
    static int tint(int v) { return v <= 20 ? Act.RED : v <= 40 ? Act.AMBER : Act.GREEN; }
    /** Наушники сообщают заряд не сразу: дописываем его в уже показанное событие или показываем отдельно. */
    void connected(AudioDeviceInfo d, Act shown) {
        int v = charge(d); if (v < 0) return;
        ui.removeCallbacksAndMessages(BUDS); budsAt = SystemClock.elapsedRealtime();
        if (Hub.flash == shown && shown != null) { shown.text = "Подключено, заряд " + v + "%"; shown.chip = v + "%"; shown.color = tint(v); Hub.flash(shown, 3000); }
        else buds(d, v);
    }
    void buds(AudioDeviceInfo d, int v) { s.info(Act.PHONES, d.getProductName() == null ? "Наушники" : d.getProductName().toString(), "Заряд " + v + "%", v + "%", tint(v), 3000); }
    /** Показать заряд сейчас, не дожидаясь паузы. */
    void show() { budsAt = -PAUSE + SystemClock.elapsedRealtime(); unlocked(3); }
    /** После разблокировки, но не чаще раза в 10 минут. */
    void unlocked(int tries) {
        if (!s.on("sys") || !s.on("buds") || !s.on("master") || SystemClock.elapsedRealtime() - budsAt < PAUSE || s.getSystemService(KeyguardManager.class).isKeyguardLocked()) return;
        if (s.v == null || s.v.want || Hub.flash != null || s.v.lock > 0) { if (tries > 0) ui.postDelayed(() -> unlocked(tries - 1), BUDS, 2000); return; } // не перебиваем другое событие
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (wireless(d)) {
            int v = charge(d); if (v >= 0) { budsAt = SystemClock.elapsedRealtime(); buds(d, v); return; }
        }
    }
    final AudioManager.AudioRecordingCallback rec = new AudioManager.AudioRecordingCallback() {
        @Override public void onRecordingConfigChanged(List<AudioRecordingConfiguration> l) {
            boolean m = false; for (AudioRecordingConfiguration c : l) m |= !c.isClientSilenced();
            if (s.v != null) { s.v.mic = m && s.on("priv"); s.v.kick(); }
        }
    };
    final CameraManager.AvailabilityCallback cam = new CameraManager.AvailabilityCallback() {
        @Override public void onCameraAvailable(String id) { busy.remove(id); show(); }
        @Override public void onCameraUnavailable(String id) { busy.add(id); show(); }
        void show() { if (s.v != null) { s.v.cams = !busy.isEmpty() && s.on("priv"); s.v.kick(); } }
    };
    final CameraManager.TorchCallback torch = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) {
            String k = "torch" + id;
            if (!on) { if (Hub.system.remove(k) != null) s.update(); return; }
            Act a = new Act(k, Act.INFO); a.glyph = Act.TORCH; a.app = "Телефон"; a.title = "Фонарик включён"; a.chip = "Вкл"; a.color = 0xFFFFE28A;
            a.btns.add(new Act.Btn("Выключить", a.color, () -> { try { cm.setTorchMode(id, false); } catch (Exception ignored) {} }));
            Hub.system.put(k, a); s.update();
        }
    };
    void start() {
        started = SystemClock.uptimeMillis(); am.registerAudioDeviceCallback(dev, ui); am.registerAudioRecordingCallback(rec, ui);
        cm.registerAvailabilityCallback(cam, ui); cm.registerTorchCallback(torch, ui);
    }
    void stop() { ui.removeCallbacksAndMessages(BUDS); am.unregisterAudioDeviceCallback(dev); am.unregisterAudioRecordingCallback(rec); cm.unregisterAvailabilityCallback(cam); cm.unregisterTorchCallback(torch); }

    /** true, если обновлять остров дополнительно не нужно. */
    boolean event(Intent i, boolean initial) {
        String a = i.getAction(); if (a == null) return true;
        boolean on = s.on("sys");
        switch (a) {
            case Intent.ACTION_BATTERY_CHANGED: {
                int now = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)), old = level; level = now;
                boolean plug = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0; if (old < 0 || now == old) return true;
                if (!plug && on) for (int t : new int[]{5, 10, 20}) if (old > t && now <= t) {
                    s.info(Act.LOW, "Батарея садится", "Осталось " + now + "%", now + "%", Act.RED, 6000, new Act.Btn("Энергосбережение", Act.AMBER, () -> { try { s.startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) {} })); break;
                }
                if (plug && now == 100 && s.on("charge")) s.info(Act.BOLT, "Заряжено", "Можно отключать", "100%", Act.GREEN, 5000);
                return true;
            }
            case Intent.ACTION_POWER_CONNECTED: ui.postDelayed(s::charge, 600); return true;
            case Intent.ACTION_USER_PRESENT: ui.removeCallbacksAndMessages(BUDS); ui.postDelayed(() -> unlocked(3), BUDS, 1800);
                if (s.v != null && s.v.lock > 0) return false; // замок уже показан на экране блокировки
                if (s.on("unlock")) { s.info(Act.LOCK, "Разблокировано", "", "", Act.WHITE, 1500); return true; } return false;
            case NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED: {
                if (initial || !on) return true; dndAt = SystemClock.uptimeMillis();
                boolean d = s.getSystemService(NotificationManager.class).getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
                s.info(Act.MOON, "Не беспокоить", d ? "Включено" : "Выключено", d ? "Вкл" : "Выкл", Act.VIOLET, 2500); return true;
            }
            case AudioManager.RINGER_MODE_CHANGED_ACTION: {
                if (initial || !on || SystemClock.uptimeMillis() - dndAt < 800) return true;
                int m = i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, 2);
                if (m == 0) s.info(Act.MUTE, "Без звука", "", "Тихо", Act.RED, 2500); else if (m == 1) s.info(Act.VIBE, "Вибрация", "", "Вибро", Act.AMBER, 2500); else s.info(Act.BELL, "Звук включён", "", "Звук", Act.WHITE, 2500);
                return true;
            }
            case PowerManager.ACTION_POWER_SAVE_MODE_CHANGED: {
                if (!on) return true; boolean p = s.getSystemService(PowerManager.class).isPowerSaveMode();
                s.info(Act.LEAF, "Энергосбережение", p ? "Включено" : "Выключено", p ? "Вкл" : "Выкл", Act.AMBER, 2500); return true;
            }
            case Intent.ACTION_AIRPLANE_MODE_CHANGED: {
                if (initial || !on) return true; boolean p = i.getBooleanExtra("state", false);
                s.info(Act.PLANE, "Режим полёта", p ? "Включён" : "Выключен", p ? "Вкл" : "Выкл", Act.AMBER, 2500); return true;
            }
        }
        return false;
    }
}
