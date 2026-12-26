package io.github.astralefae.openisle;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.service.notification.*;
import java.util.*;

/** Музыка и уведомления. Тексты нигде не сохраняет и никуда не отправляет: в журнал идёт только вид события. */
public class NotifService extends NotificationListenerService {
    MediaSessionManager msm; final Map<MediaController, MediaController.Callback> cbs = new HashMap<>();
    Bitmap rawArt, art; int artColor; final Map<String, Bitmap> icons = new HashMap<>();
    final MediaSessionManager.OnActiveSessionsChangedListener sl = this::sessions;

    @Override public void onListenerConnected() {
        Journal.add("доступ к уведомлениям подключён"); Hub.notif = this; msm = getSystemService(MediaSessionManager.class); ComponentName me = new ComponentName(this, NotifService.class);
        try { msm.removeOnActiveSessionsChangedListener(sl); msm.addOnActiveSessionsChangedListener(sl, me); sessions(msm.getActiveSessions(me)); } catch (SecurityException e) { Journal.error("плеер", e); }
        Hub.ongoing.clear();
        try { for (StatusBarNotification s : getActiveNotifications()) handle(s, null); } catch (Exception e) { Journal.error("список уведомлений", e); }
        Hub.changed();
    }
    @Override public void onListenerDisconnected() { Journal.add("доступ к уведомлениям отключён"); clear(); }
    @Override public void onDestroy() { clear(); super.onDestroy(); }
    void clear() {
        if (msm != null) msm.removeOnActiveSessionsChangedListener(sl);
        sessions(null); Hub.ongoing.clear(); Hub.notif = null; Hub.changed();
    }

    // ---------- музыка ----------
    void sessions(List<MediaController> l) {
        for (Map.Entry<MediaController, MediaController.Callback> x : cbs.entrySet()) x.getKey().unregisterCallback(x.getValue());
        cbs.clear();
        if (l != null) for (MediaController m : l) {
            MediaController.Callback cb = new MediaController.Callback() {
                @Override public void onPlaybackStateChanged(PlaybackState s) { media(); }
                @Override public void onMetadataChanged(MediaMetadata d) { media(); }
                @Override public void onSessionDestroyed() { media(); }
            };
            m.registerCallback(cb, new Handler(Looper.getMainLooper())); cbs.put(m, cb);
        }
        order = l == null ? new ArrayList<>() : l; media();
    }
    List<MediaController> order = new ArrayList<>();
    static boolean playing(MediaController m) {
        PlaybackState s = m.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }
    static String str(CharSequence s) { return s == null ? "" : s.toString().replace('\n', ' ').trim(); }
    void media() {
        MediaController best = null;
        for (MediaController m : order) if (m.getMetadata() != null && m.getPlaybackState() != null && (best == null || playing(m) && !playing(best))) best = m;
        if (best == null) { Hub.media = null; Hub.changed(); return; }
        MediaMetadata md = best.getMetadata(); PlaybackState s = best.getPlaybackState();
        Act a = new Act("media", Act.MEDIA); a.mc = best; a.playing = playing(best);
        a.title = str(md.getText(MediaMetadata.METADATA_KEY_TITLE)); if (a.title.isEmpty()) a.title = str(md.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
        a.text = str(md.getText(MediaMetadata.METADATA_KEY_ARTIST)); a.app = label(best.getPackageName());
        a.dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION); a.pos = s.getPosition(); a.speed = s.getPlaybackSpeed();
        a.posAt = s.getLastPositionUpdateTime() > 0 ? s.getLastPositionUpdateTime() : SystemClock.elapsedRealtime();
        Bitmap b = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); if (b == null) b = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null) { a.icon = icon(best.getPackageName()); a.color = Act.accent(a.icon); }
        else {
            if (rawArt == null || !(b == rawArt || b.sameAs(rawArt))) { rawArt = b; art = fit(b); artColor = Act.accent(art); }
            a.icon = art; a.color = artColor;
        }
        boolean was = Hub.media != null && Hub.media.playing;
        if (!a.playing && was) Hub.pausedAt = System.currentTimeMillis();
        boolean had = Hub.media != null; Hub.media = a.playing || !a.title.isEmpty() ? a : null; if (!had && Hub.media != null) Journal.add("плеер появился"); Hub.changed();
    }
    static Bitmap fit(Bitmap b) {
        if (b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false);
        float k = 256f / Math.max(1, Math.min(b.getWidth(), b.getHeight()));
        return k >= 1 ? b : Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true);
    }

    // ---------- уведомления ----------
    @Override public void onNotificationPosted(StatusBarNotification s, RankingMap m) { Sys.rescue(this); handle(s, m); Hub.changed(); }
    @Override public void onNotificationRemoved(StatusBarNotification s) {
        Act was = Hub.ongoing.remove(s.getKey()); if (was != null) Journal.add(kind(was) + ": закончилось"); totals.remove(s.getKey());
        if (Hub.flash != null && Hub.flash.key.equals(s.getKey())) Hub.flash = null;
        Hub.changed();
    }
    static final Set<String> LIVE = new HashSet<>(Arrays.asList(Notification.CATEGORY_CALL, Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_STOPWATCH, Notification.CATEGORY_WORKOUT, Notification.CATEGORY_PROGRESS, Notification.CATEGORY_ALARM));
    void handle(StatusBarNotification s, RankingMap map) {
        Notification n = s.getNotification(); Bundle x = n.extras; String pkg = s.getPackageName();
        if (pkg.equals(getPackageName()) || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || x.containsKey(Notification.EXTRA_MEDIA_SESSION)) return;
        boolean ui = pkg.equals("com.android.systemui");
        if (ui) { // музыку и фонарик остров показывает сам, копии от Samsung не нужны
            String t = str(x.getCharSequence(Notification.EXTRA_TITLE)).toLowerCase(Locale.ROOT), ch = String.valueOf(n.getChannelId());
            if (ch.startsWith("MediaOngoing") || t.contains("фонар") || t.contains("flashlight")) return;
        }
        int max = x.getInt(Notification.EXTRA_PROGRESS_MAX), prog = x.getInt(Notification.EXTRA_PROGRESS); boolean ind = x.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE);
        boolean chrono = x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && n.when > 0;
        String chip = str(x.getCharSequence("android.shortCriticalText")); if (chip.isEmpty()) chip = str(x.getCharSequence("android.ongoingActivityNoti.chipExpandedText"));
        boolean samsung = x.containsKey("android.ongoingActivityNoti.style"), promoted = x.getBoolean("android.requestPromotedOngoing");
        boolean live = s.isOngoing() && (max > 0 || ind || chrono || samsung || promoted || LIVE.contains(n.category)) || max > 0 && prog < max;
        if (!live) Hub.ongoing.remove(s.getKey());
        boolean fresh = map != null && !s.isOngoing() && !live;
        if (!live && !fresh) return;
        if (fresh) {
            Ranking k = new Ranking();
            if (!Hub.prefs(this).getBoolean("notif", true) || !map.getRanking(s.getKey(), k)) return;
            // уважаем «Не беспокоить», тихие уведомления и повторы без звука
            if (!k.matchesInterruptionFilter() || k.getImportance() < NotificationManager.IMPORTANCE_DEFAULT || Notification.CATEGORY_TRANSPORT.equals(n.category)) return;
            if ((n.flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0 && !seen.add(s.getKey())) return;
        }
        Act a = new Act(s.getKey(), live ? Act.ONGOING : Act.NOTIF);
        a.app = label(pkg); a.title = str(x.getCharSequence(Notification.EXTRA_TITLE)); a.text = str(x.getCharSequence(Notification.EXTRA_TEXT));
        if (samsung) {
            String t1 = str(x.getCharSequence("android.ongoingActivityNoti.nowbarPrimaryInfo")), t2 = str(x.getCharSequence("android.ongoingActivityNoti.nowbarSecondaryInfo"));
            if (t2.isEmpty()) t2 = str(x.getCharSequence("android.ongoingActivityNoti.secondaryInfo"));
            if (a.title.isEmpty()) a.title = t1; if (a.text.isEmpty()) a.text = t2;
        }
        if (a.title.isEmpty()) { a.title = a.text.isEmpty() ? a.app : a.text; a.text = ""; }
        a.icon = ui ? small(n) : icon(pkg); a.color = ui ? 0xFF9FC6FF : Act.accent(a.icon); a.chip = chip; a.open = n.contentIntent;
        a.call = Notification.CATEGORY_CALL.equals(n.category); if (a.call) a.color = Act.GREEN; a.ring = a.call && x.getInt("android.callType") == 1;
        // входящий звонок или сработавший будильник сразу раскрываем
        boolean urgent = live && s.isOngoing() && (a.call && x.getInt("android.callType") == 1 || Notification.CATEGORY_ALARM.equals(n.category) && n.fullScreenIntent != null);
        a.chrono = chrono; a.down = x.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN); a.when = n.when; a.max = max; a.prog = prog; a.indet = ind;
        if (samsung && !chrono) samsungClock(a, n, x);
        if (chip.isEmpty() && max > 0 && !ind) a.chip = Math.round(100f * prog / max) + "%";
        if (n.actions != null) for (Notification.Action t : n.actions) if (t.actionIntent != null && t.getRemoteInputs() == null && a.btns.size() < 3) a.btns.add(btn(t, a));
        if (live) { Act was = Hub.ongoing.put(a.key, a); boolean first = was == null; if (first || was.ring != a.ring) Journal.add(kind(a) + ": началось, кнопок " + a.btns.size()); if (was != null && was.ring && !a.ring && Hub.island != null) Hub.island.answered(a.key); if (first && urgent && Hub.island != null) Hub.island.urgent(a); } else { Journal.add("уведомление показано"); Hub.flash(a, 4500); if (Hub.island != null && Hub.island.sp.getBoolean("peek", false)) Hub.island.peek(a); }
    }
    /** Вид события для журнала, без текста и названия приложения. */
    static String kind(Act a) { return a.ring ? "входящий звонок" : a.call ? "звонок" : a.max > 0 || a.indet ? "загрузка" : a.chrono ? "таймер" : "событие"; }
    final Map<String, Long> totals = new HashMap<>();
    /** Часы Samsung кладут время в свой блок RemoteViews: достаём из него Chronometer. */
    void samsungClock(Act a, Notification n, Bundle x) {
        try {
            android.widget.RemoteViews rv = x.getParcelable("android.ongoingActivityNoti.chronometerRemoteView", android.widget.RemoteViews.class);
            if (rv == null) return;
            android.widget.Chronometer c = find(rv.apply(this, new android.widget.FrameLayout(this))); if (c == null) return;
            long left = c.getBase() - SystemClock.elapsedRealtime(); a.down = c.isCountDown() || left > 0;
            boolean paused = false;
            if (n.actions != null) for (Notification.Action t : n.actions) { String l = str(t.title).toLowerCase(Locale.ROOT); for (String w : new String[]{"возобнов", "продолж", "resume", "continue"}) paused |= l.contains(w); }
            if (paused) { a.chip = Act.time(Math.abs(left)); if (a.text.isEmpty()) a.text = "Пауза"; }
            else { a.chrono = true; a.when = System.currentTimeMillis() + left; if (a.down) { a.total = Math.max(left, totals.getOrDefault(a.key, 0L)); totals.put(a.key, a.total); } }
            int col = x.getInt("android.ongoingActivityNoti.chipBgColor"); if (col != 0) { float[] h = new float[3]; Color.colorToHSV(col, h); h[2] = Math.max(h[2], .95f); a.color = Color.HSVToColor(h); }
        } catch (Exception e) { android.util.Log.w("Island", "Часы: " + e); Journal.error("часы Samsung", e); }
    }
    static android.widget.Chronometer find(android.view.View v) {
        if (v instanceof android.widget.Chronometer) return (android.widget.Chronometer) v;
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) { android.widget.Chronometer c = find(((android.view.ViewGroup) v).getChildAt(i)); if (c != null) return c; }
        return null;
    }
    static Act.Btn btn(Notification.Action t, Act a) {
        String s = str(t.title), l = s.toLowerCase(Locale.ROOT); int c = a.color;
        if (a.call) for (String w : new String[]{"отклон", "заверш", "сброс", "decline", "hang", "end", "reject"}) if (l.contains(w)) c = Act.RED;
        PendingIntent pi = t.actionIntent;
        return new Act.Btn(s, c, () -> { try { pi.send(null, 0, null, null, null, null, IslandService.launch()); Journal.add(kind(a) + ": нажата кнопка"); } catch (Exception e) { Journal.error("кнопка события", e); } });
    }
    final Set<String> seen = Collections.newSetFromMap(new LinkedHashMap<String, Boolean>() { @Override protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) { return size() > 200; } });
    String label(String pkg) { try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { return ""; } }
    /** Значок самого уведомления: у системных событий он понятнее значка приложения. */
    Bitmap small(Notification n) {
        try {
            Drawable dr = n.getSmallIcon().loadDrawable(this).mutate(); Bitmap b = Bitmap.createBitmap(168, 168, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
            c.drawColor(0xFF26324A); dr.setTint(0xFFFFFFFF); dr.setBounds(38, 38, 130, 130); dr.draw(c); return b;
        } catch (Exception e) { return icon("com.android.systemui"); }
    }
    Bitmap icon(String pkg) {
        Bitmap b = icons.get(pkg); if (b != null) return b;
        try {
            Drawable dr = getPackageManager().getApplicationIcon(pkg); b = Bitmap.createBitmap(168, 168, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
            if (dr instanceof AdaptiveIconDrawable) { // рисуем слои без системной маски: форму задаёт остров
                AdaptiveIconDrawable ad = (AdaptiveIconDrawable) dr;
                for (Drawable l : new Drawable[]{ad.getBackground(), ad.getForeground()}) if (l != null) { l.setBounds(-42, -42, 210, 210); l.draw(c); }
            } else { dr.setBounds(0, 0, 168, 168); dr.draw(c); }
            icons.put(pkg, b);
        } catch (Exception e) { return null; }
        return b;
    }
}
