package io.github.astralefae.openisle;
import android.content.*;
import java.util.*;

/** Общее состояние двух служб; всё происходит в главном потоке. */
final class Hub {
    static IslandService island; static NotifService notif;
    static Act media, flash; static long pausedAt;
    static final Map<String, Act> ongoing = new LinkedHashMap<>(), system = new LinkedHashMap<>();
    static final Set<String> hidden = new HashSet<>();   // убранные смахиванием
    static SharedPreferences prefs(Context c) {
        SharedPreferences p = c.getSharedPreferences("p", 0);
        // 1.3: новые пропорции, ближе к Dynamic Island; один раз заменяют прежние
        if (p.getInt("ver", 0) < 4) p.edit().putInt("ver", 4).putInt("w", 122).putInt("h", 34).putInt("iw", 92).apply();
        return p;
    }
    static void changed() { if (island != null) island.update(); }
    static void flash(Act a, long ms) {
        a.until = System.currentTimeMillis() + ms; flash = a; changed();
    }
}
