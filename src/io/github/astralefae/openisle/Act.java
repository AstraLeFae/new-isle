package io.github.astralefae.openisle;
import android.app.*;
import android.graphics.*;
import android.media.session.MediaController;
import java.util.*;

/** Одно событие, которое показывает остров. */
final class Act {
    static final int MEDIA = 0, ONGOING = 1, NOTIF = 2, CHARGE = 3, INFO = 4;
    // рисованные значки
    static final int BOLT = 1, BELL = 2, MUTE = 3, VIBE = 4, MOON = 5, PHONES = 6, LOW = 7, LEAF = 8, LOCK = 9, TORCH = 10, PLANE = 11, CHECK = 12;
    static final int GREEN = 0xFF5BE584, RED = 0xFFFF5F57, AMBER = 0xFFFFB454, VIOLET = 0xFF9D8CFF, WHITE = 0xFFFFFFFF;
    static final class Btn { final String title; final int color; final Runnable run; Btn(String t, int c, Runnable r) { title = t; color = c; run = r; } }
    int glyph;
    final String key; final int type;
    String app = "", title = "", text = "", chip = "";
    Bitmap icon; int color = 0xFF7CF5C4;
    boolean chrono, down, call, ring; long total, when;          // таймер или секундомер
    int prog, max; boolean indet;                   // прогресс
    long until;                                     // для временных событий
    PendingIntent open; List<Btn> btns = new ArrayList<>();
    MediaController mc; boolean playing; long pos, dur, posAt; float speed = 1;
    Act(String k, int t) { key = k; type = t; }

    long position() {
        long p = playing ? pos + (long) ((android.os.SystemClock.elapsedRealtime() - posAt) * speed) : pos;
        return Math.max(0, dur > 0 ? Math.min(p, dur) : p);
    }
    /** Доля для кольца: ход загрузки или остаток таймера; меньше нуля, если показывать нечего. */
    float part() {
        if (max > 0) return prog / (float) max;
        return chrono && down && total > 0 ? Math.max(0, when - System.currentTimeMillis()) / (float) total : -1;
    }
    String chronoText() {
        long now = System.currentTimeMillis();
        return time(Math.max(0, down ? when - now + 999 : now - when));
    }
    static String time(long ms) {
        long s = ms / 1000, h = s / 3600;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, s / 60 % 60, s % 60)
                     : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
    /** Самый насыщенный цвет картинки, осветлённый для чёрного фона. */
    static int accent(Bitmap b) {
        if (b == null) return 0xFF7CF5C4;
        Bitmap s = Bitmap.createScaledBitmap(b, 14, 14, true);
        float[] hsv = new float[3]; float best = -1; int c = 0xFFFFFFFF;
        for (int y = 0; y < 14; y++) for (int x = 0; x < 14; x++) {
            int p = s.getPixel(x, y);
            if (Color.alpha(p) < 128) continue;
            Color.colorToHSV(p, hsv);
            float q = hsv[1] * hsv[2];
            if (q > best) { best = q; c = p; }
        }
        Color.colorToHSV(c, hsv);
        hsv[2] = Math.max(hsv[2], .88f); hsv[1] = Math.min(hsv[1], .7f);
        return Color.HSVToColor(hsv);
    }
}
