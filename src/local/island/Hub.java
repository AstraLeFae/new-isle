package local.island;
import android.content.*;
import java.util.*;

/** Общее состояние двух служб; всё происходит в главном потоке. */
final class Hub {
    static IslandService island; static NotifService notif;
    static Act media, flash; static long pausedAt;
    static final Map<String, Act> ongoing = new LinkedHashMap<>();
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("p", 0); }
    static void changed() { if (island != null) island.update(); }
    static void flash(Act a, long ms) {
        a.until = System.currentTimeMillis() + ms; flash = a; changed();
    }
}
