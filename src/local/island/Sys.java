package local.island;
import android.app.NotificationManager;
import android.content.*;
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
            String n = bt && d.getProductName() != null ? d.getProductName().toString() : "Наушники";
            s.info(Act.PHONES, n, on ? "Подключено" : "Отключено", on ? "✓" : "Откл", on ? Act.GREEN : 0xFFB8BCC8, 3000); return;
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
    void stop() { am.unregisterAudioDeviceCallback(dev); am.unregisterAudioRecordingCallback(rec); cm.unregisterAvailabilityCallback(cam); cm.unregisterTorchCallback(torch); }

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
            case Intent.ACTION_USER_PRESENT: if (s.v != null && s.v.lock > 0) return false; // замок уже показан на экране блокировки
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
