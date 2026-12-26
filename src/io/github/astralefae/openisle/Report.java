package io.github.astralefae.openisle;
import android.app.*;
import android.content.*;
import android.graphics.Rect;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.util.*;

/** Собирает отчёт о проблеме. Всё, что сюда добавляется, должно быть перечислено в HAS и в PRIVACY.md. */
final class Report {
    static final String HAS = "• марка и модель телефона, версия Android, номер сборки прошивки, дата обновления безопасности\n"
        + "• язык системы и какое приложение «Телефон» выбрано основным\n"
        + "• экран: размер, плотность, частота, вырез камеры, высота строки состояния, размер шрифта, время до выключения\n"
        + "• какие доступы выданы и ограничивает ли система работу в фоне\n"
        + "• настройки Open Isle\n"
        + "• когда и почему система останавливала Open Isle\n"
        + "• журнал не больше чем за 7 дней: время и вид события (звонок, таймер, загрузка, уведомление, плеер, наушники), смена настроек и ошибки приложения\n"
        + "• то, что вы отметили и написали сами";
    static final String NOT = "• тексты уведомлений, имена, номера телефонов\n• названия песен, наушников и приложений, кроме основного «Телефона»\n• список установленных приложений\n• аккаунты, почта, местоположение, серийный номер и IMEI";

    static String maker() { return (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT); }
    static boolean is(String... n) { for (String s : n) if (maker().contains(s)) return true; return false; }
    /** Что включить, если прошивка закрывает остров в фоне. */
    static String tips() {
        if (is("xiaomi", "redmi", "poco")) return "Xiaomi, Redmi, POCO: в сведениях о приложении включите «Автозапуск», а в «Контроле активности» выберите «Нет ограничений».";
        if (is("oppo", "realme", "oneplus")) return "OPPO, realme, OnePlus: в сведениях о приложении откройте «Использование батареи», разрешите работу в фоне и автозапуск.";
        if (is("vivo", "iqoo")) return "vivo: в настройках батареи разрешите Open Isle работать в фоне, в разрешениях включите автозапуск.";
        if (is("honor", "huawei")) return "Honor, Huawei: «Настройки → Батарея → Запуск приложений», для Open Isle выключите автоматическое управление и разрешите все три пункта.";
        if (is("samsung")) return "Samsung: в сведениях о приложении откройте «Батарея» и выберите «Не ограничено».";
        return "В сведениях о приложении откройте «Батарея» и снимите ограничения для Open Isle.";
    }
    static boolean access(Context c) { String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES); return s != null && s.contains(c.getPackageName() + "/"); }
    static boolean listens(Context c) { return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(c, NotifService.class)); }
    static boolean secure(Context c) { return c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    static String yes(boolean b) { return b ? "да" : "нет"; }
    static String why(int r) {
        switch (r) {
            case ApplicationExitInfo.REASON_CRASH: case ApplicationExitInfo.REASON_CRASH_NATIVE: return "сбой";
            case ApplicationExitInfo.REASON_ANR: return "зависание";
            case ApplicationExitInfo.REASON_LOW_MEMORY: return "не хватило памяти";
            case ApplicationExitInfo.REASON_SIGNALED: return "закрыто системой";
            case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE: return "большой расход ресурсов";
            case ApplicationExitInfo.REASON_USER_REQUESTED: return "остановлено вручную или при обновлении";
            case ApplicationExitInfo.REASON_PERMISSION_CHANGE: return "изменились разрешения";
            case 15: return "обновление состояния приложения"; case 16: return "обновление приложения";
            default: return "код " + r;
        }
    }
    static List<ApplicationExitInfo> exits(Context c) {
        List<ApplicationExitInfo> l = new ArrayList<>(); long from = System.currentTimeMillis() - Journal.KEEP;
        try { for (ApplicationExitInfo e : c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, 10)) if (e.getTimestamp() >= from) l.add(e); } catch (Exception ignored) {}
        return l;
    }
    /** Что приложение заметило само. */
    static List<String> notes(Context c) {
        List<String> l = new ArrayList<>(); SharedPreferences p = Hub.prefs(c); boolean acc = access(c);
        if (!acc) l.add("Специальные возможности не включены, поэтому остров не показывается.");
        else if (Hub.island == null) l.add("Специальные возможности включены, но остров не работает: похоже, система его остановила. Выключите и включите доступ заново.");
        if (!p.getBoolean("master", true)) l.add("Остров выключен главным переключателем.");
        if (!listens(c)) l.add("Нет доступа к уведомлениям: музыки, звонков и уведомлений в острове не будет.");
        else if (Hub.notif == null) l.add("Доступ к уведомлениям есть, но система не подключила службу. Обычно помогает выключить и включить его.");
        if (p.getBoolean("notif", true) && Hub.notif != null && Settings.Global.getInt(c.getContentResolver(), IslandService.HEADS, 1) == 1) l.add("Уведомления могут быть видны дважды: всплывающие Android включены" + (secure(c) ? "." : ", а разрешения скрывать их нет."));
        if (c.getSystemService(ActivityManager.class).isBackgroundRestricted()) l.add("Работа в фоне запрещена в настройках батареи: остров может пропадать.");
        int crash = 0, killed = 0; for (ApplicationExitInfo e : exits(c)) { int r = e.getReason(); if (r == ApplicationExitInfo.REASON_CRASH || r == ApplicationExitInfo.REASON_CRASH_NATIVE || r == ApplicationExitInfo.REASON_ANR) crash++; else if (r == ApplicationExitInfo.REASON_SIGNALED || r == ApplicationExitInfo.REASON_LOW_MEMORY || r == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE) killed++; }
        if (crash > 0) l.add("Сбоев и зависаний за неделю: " + crash + ".");
        if (killed > 0) l.add("Система закрывала приложение за неделю: " + killed + ". " + tips());
        if (p.getBoolean("fx", false) && Idle.timeout(c) < Idle.LONG) l.add("Сценки не появятся: экран гаснет раньше чем через 5 минут.");
        if (p.getInt("x", 0) != 0 || p.getInt("y", 0) != 0) l.add("Положение острова поправлено: по горизонтали " + p.getInt("x", 0) + ", по вертикали " + p.getInt("y", 0) + ".");
        if (l.isEmpty()) l.add("Явных проблем не найдено.");
        return l;
    }
    static String screen(Context c) {
        try {
            WindowMetrics m = c.getSystemService(WindowManager.class).getMaximumWindowMetrics(); WindowInsets in = m.getWindowInsets(); Rect b = m.getBounds(); DisplayCutout dc = in.getDisplayCutout();
            return b.width() + "x" + b.height() + ", плотность " + c.getResources().getDisplayMetrics().density + ", строка состояния " + in.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top + ", вырез " + (dc == null ? "нет" : dc.getBoundingRectTop().toShortString());
        } catch (Exception e) { return "не удалось узнать (" + e.getClass().getSimpleName() + ")"; }
    }
    static String build(Context c, List<String> problems, String comment, String log) {
        StringBuilder o = new StringBuilder(); SharedPreferences p = Hub.prefs(c); android.content.res.Configuration k = c.getResources().getConfiguration(); String v = "?";
        try { v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception ignored) {}
        o.append("Open Isle ").append(v).append(", отчёт от ").append(Journal.stamp(System.currentTimeMillis()));
        o.append("\n\n== Что случилось ==\n"); for (String s : problems) o.append("• ").append(s).append('\n'); o.append(comment.trim().isEmpty() ? problems.isEmpty() ? "не указано\n" : "" : comment.trim() + "\n");
        o.append("\n== Что заметило приложение ==\n"); for (String s : notes(c)) o.append("• ").append(s).append('\n');
        o.append("\n== Телефон ==\n").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" (").append(Build.DEVICE).append(")\nAndroid ").append(Build.VERSION.RELEASE).append(", SDK ").append(Build.VERSION.SDK_INT)
            .append(", сборка ").append(Build.DISPLAY).append(", безопасность ").append(Build.VERSION.SECURITY_PATCH).append("\nЯзык ").append(k.getLocales().get(0).toLanguageTag());
        try { o.append(", «Телефон»: ").append(c.getSystemService(android.telecom.TelecomManager.class).getDefaultDialerPackage()); } catch (Exception ignored) {}
        o.append("\n\n== Экран ==\n").append(screen(c));
        try { o.append(", частота ").append(Math.round(c.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRefreshRate())); } catch (Exception ignored) {}
        o.append("\nМеньшая сторона ").append(k.smallestScreenWidthDp).append(" dp, шрифт ").append(k.fontScale).append(", гаснет через ").append(Idle.timeout(c) / 1000).append(" с\n");
        IslandService s = Hub.island; if (s != null && s.geo != null) { Geo g = s.geo; o.append("Остров: камера ").append(g.kind).append(", x=").append(g.x).append(" центр=").append(g.cy).append(" высота=").append(g.ch).append(" ширина=").append(g.cwBase).append(" в покое=").append(g.idleW).append(" карточка=").append(g.expW).append('\n'); }
        o.append("\n== Доступы ==\nСпециальные возможности: ").append(yes(access(c))).append(", остров работает: ").append(yes(s != null)).append("\nУведомления: ").append(yes(listens(c))).append(", служба подключена: ").append(yes(Hub.notif != null))
            .append("\nУстройства поблизости: ").append(yes(Sys.allowed(c))).append("\nСкрывать всплывающие (adb): ").append(yes(secure(c))).append("\nБатарея без ограничений: ").append(yes(c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName()))).append('\n');
        o.append("\n== Настройки ==\n"); StringJoiner j = new StringJoiner(", "); for (Map.Entry<String, ?> e : new TreeMap<>(p.getAll()).entrySet()) j.add(e.getKey() + "=" + e.getValue()); o.append(j).append('\n');
        o.append("\n== Остановки за неделю ==\n"); List<ApplicationExitInfo> x = exits(c); if (x.isEmpty()) o.append("не было\n"); for (ApplicationExitInfo e : x) o.append(Journal.stamp(e.getTimestamp())).append(' ').append(why(e.getReason())).append('\n');
        o.append("\n== Журнал ==\n").append(log.isEmpty() ? Journal.on() ? "пусто\n" : "выключен\n" : log);
        return o.toString();
    }
}
