package io.github.astralefae.openisle;
import android.content.*;
import android.os.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Журнал для отчёта о проблеме. Лежит в закрытой папке приложения, сам никуда не отправляется.
 * Сюда нельзя писать тексты уведомлений, имена, номера, названия песен, приложений и устройств: только вид события.
 */
final class Journal {
    static final long KEEP = 7L * 24 * 3600 * 1000; static final int MAX = 64 * 1024;
    private static File f; private static Handler h; private static volatile boolean on; private static String day = "";
    static void init(Context c) {
        f = new File(c.getFilesDir(), "journal.txt"); on = Hub.prefs(c).getBoolean("log", true);
        HandlerThread t = new HandlerThread("journal", android.os.Process.THREAD_PRIORITY_BACKGROUND); t.start(); h = new Handler(t.getLooper());
        Thread.UncaughtExceptionHandler was = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((th, e) -> { try { if (on) write(stamp(System.currentTimeMillis()) + " СБОЙ " + trace(e)); } catch (Throwable ignored) {} if (was != null) was.uncaughtException(th, e); });
        add("приложение запущено");
    }
    static String stamp(long t) { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(t)); }
    static void add(String m) { if (!on || h == null) return; String s = stamp(System.currentTimeMillis()) + " " + m; h.post(() -> write(s)); }
    static void error(String where, Throwable e) { add("ошибка, " + where + ": " + trace(e)); }
    /** Только виды ошибок и места в коде. Сообщение ошибки не берём: в нём могут оказаться чужие данные. */
    static String trace(Throwable e) {
        StringBuilder o = new StringBuilder(); int deep = 0;
        for (Throwable t = e; t != null && deep++ < 4; t = t.getCause()) {
            o.append(deep > 1 ? " | причина " : "").append(t.getClass().getName()); StackTraceElement[] s = t.getStackTrace();
            for (int i = 0; i < Math.min(10, s.length); i++) o.append(" < ").append(s[i].getClassName().replace("io.github.astralefae.openisle.", "")).append('.').append(s[i].getMethodName()).append(':').append(s[i].getLineNumber());
        }
        return o.toString();
    }
    private static synchronized void write(String s) {
        if (!on) return;
        try {
            String d = s.substring(0, 10); if (!d.equals(day) || f.length() > MAX) { day = d; save(fresh(load(), MAX / 2)); }
            try (OutputStream o = new FileOutputStream(f, true)) { o.write((s + "\n").getBytes(StandardCharsets.UTF_8)); }
        } catch (IOException ignored) {}
    }
    private static String load() throws IOException { return f.exists() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : ""; }
    private static void save(String s) throws IOException { try (OutputStream o = new FileOutputStream(f)) { o.write(s.getBytes(StandardCharsets.UTF_8)); } }
    /** Последние записи, не старше недели. */
    static String fresh(String all, int max) {
        String from = stamp(System.currentTimeMillis() - KEEP); ArrayDeque<String> q = new ArrayDeque<>(); int n = 0; String[] l = all.split("\n");
        for (int i = l.length - 1; i >= 0 && n < max; i--) if (l[i].length() > 19 && l[i].compareTo(from) >= 0) { q.addFirst(l[i]); n += l[i].length() * 2; }
        return q.isEmpty() ? "" : String.join("\n", q) + "\n";
    }
    static synchronized String read() { try { return fresh(load(), MAX * 2); } catch (IOException e) { return ""; } }
    static synchronized void clear() { if (f != null) f.delete(); }
    static boolean on() { return on; }
    static void set(Context c, boolean v) { on = v; Hub.prefs(c).edit().putBoolean("log", v).apply(); if (v) add("журнал включён"); else clear(); }
}
