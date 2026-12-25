package local.island;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import java.util.*;

/** Рисует таблетку и все её анимации. */
final class IslandView extends View {
    interface Host { void layoutNeeded(); void openAct(Act a); void nextAct(); void shade(); }
    final Host host; float d;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Path clip = new Path(), path = new Path(); final RectF r = new RectF(), q = new RectF();
    final Typeface bold = Typeface.create(Typeface.DEFAULT, 700, false), med = Typeface.create(Typeface.DEFAULT, 500, false);

    // настройки, в пикселях
    float cy, ch, cwBase, cam, expW; boolean idle = true, awake = true;

    final Spring e = new Spring(0, 260, .74f, .001f);      // раскрытие
    final Spring w, h;                                     // ширина свёрнутой, высота раскрытой
    final Spring vis = new Spring(0, 300, .68f, .002f);    // появление из камеры
    final Spring mix = new Spring(1, 190, 1f, .003f);      // смена события
    final Spring press = new Spring(1, 600, .55f, .001f);  // нажатие
    final Spring pp = new Spring(0, 420, .7f, .003f);      // пауза / воспроизведение
    final Spring art = new Spring(1, 220, .65f, .003f);    // смена обложки
    final Spring btn = new Spring(1, 520, .5f, .002f); int btnId = -1;
    final Spring eq = new Spring(0, 90, 1f, .003f);        // громкость эквалайзера
    int lastW, lastH, lastX;
    Act cur, prev; Bitmap oldArt; float seek = -1; boolean want;
    long last, chargeAt; final Handler ui = new Handler(Looper.getMainLooper());
    final List<Hit> hits = new ArrayList<>();
    static final class Hit { RectF r; int id; Hit(RectF r, int id) { this.r = r; this.id = id; } }
    final Runnable autoClose = () -> expand(false), tick = this::invalidate;

    IslandView(Context c, Host host) {
        super(c); this.host = host; d = getResources().getDisplayMetrics().density;
        w = new Spring(60 * d, 280, .86f, .3f); h = new Spring(120 * d, 260, .8f, .3f);
    }
    float dp(float v) { return v * d; }
    static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    static float sat(float v) { return Math.max(0, Math.min(1, v)); }
    static float smooth(float v) { v = sat(v); return v * v * (3 - 2 * v); }

    // ---------- состояние ----------
    void setAct(Act a) {
        boolean same = a != null && cur != null && a.key.equals(cur.key);
        if (same) {
            if (a.type == Act.MEDIA && (!a.title.equals(cur.title) || (cur.icon != a.icon && a.icon != null))) { oldArt = cur.icon; art.snap(0); art.t = 1; }
        } else if (a != cur) {
            prev = cur; mix.snap(0); mix.t = 1; oldArt = null; art.snap(1); seek = -1;
            pp.snap(a != null && a.playing ? 1 : 0);
            if (a != null && a.type == Act.CHARGE) chargeAt = SystemClock.uptimeMillis();
            if (a == null || a.type == Act.CHARGE) want = false;
        }
        cur = a; retarget(); kick();
    }
    void retarget() {
        if (cur != null) {
            pp.t = cur.playing ? 1 : 0; eq.t = cur.type == Act.MEDIA && cur.playing ? 1 : 0;
            h.t = expH(cur); if (e.x == 0 && !want) h.snap(h.t);
        }
        w.t = cur == null ? Math.max(ch * 1.75f, cam + dp(24)) : cwBase;
        e.t = want && cur != null ? 1 : 0;
        vis.t = (cur != null || idle) && awake ? 1 : 0;
        host.layoutNeeded();
    }
    void expand(boolean on) {
        if (on && (cur == null || cur.type == Act.CHARGE)) return;
        want = on; seek = -1; ui.removeCallbacks(autoClose);
        if (on) ui.postDelayed(autoClose, 9000);
        retarget(); kick();
    }
    boolean big() { return want || e.x > .004f || e.t > 0; }
    float collapsedW() { return Math.max(w.x, w.t) * 1.12f + dp(10); }
    float top() { return Math.max(0, cy - ch / 2); }
    void kick() { if (last == 0) last = System.nanoTime(); setVisibility(VISIBLE); invalidate(); }
    float expH(Act a) {
        if (a.type == Act.MEDIA) return dp(196);
        float v = dp(48 + 54 + 18);
        if (a.max > 0 || a.indet) v += dp(22);
        if (!a.actions.isEmpty()) v += dp(48);
        return v;
    }

    // ---------- рисование ----------
    @Override protected void onDraw(Canvas c) {
        long now = System.nanoTime(); float dt = last == 0 ? .008f : Math.min(.032f, (now - last) / 1e9f); last = now;
        boolean wasBig = big(), move = false;
        for (Spring s : new Spring[]{e, w, h, vis, mix, press, pp, art, btn, eq}) move |= s.step(dt);
        hits.clear();
        if (vis.x > .02f) paint(c);
        if (move) postInvalidateOnAnimation();
        else {
            last = 0; prev = null; oldArt = null;
            if (vis.x == 0) { post(() -> { if (vis.x == 0 && vis.t == 0) setVisibility(GONE); }); }
            else if (awake && cur != null) {
                ui.removeCallbacks(tick);
                boolean live = cur.type == Act.CHARGE || cur.type == Act.MEDIA && cur.playing || cur.indet && e.x > 0;
                if (live) { last = now; postInvalidateDelayed(e.x > 0 || cur.type == Act.CHARGE ? 16 : 33); }
                else if (cur.chrono) ui.postDelayed(tick, 500);
            }
        }
        if (wasBig != big() || !move) post(host::layoutNeeded);
    }

    void paint(Canvas c) {
        float cx = getWidth() / 2f, ee = e.x, E = sat(ee), top = top();
        float W = Math.min(lerp(w.x, expW, ee), expW * 1.012f), H = lerp(ch, h.x, ee), R = Math.min(H / 2, lerp(ch / 2, dp(38), E));
        float sc = press.x;
        c.save();
        c.scale(sc * vis.x, sc * vis.x, cx, cy);
        r.set(cx - W / 2, top, cx + W / 2, top + H);
        int col = cur == null ? 0 : cur.color;
        // свечение вокруг при зарядке
        if (cur != null && cur.type == Act.CHARGE) {
            float t = (SystemClock.uptimeMillis() - chargeAt) / 1000f, pulse = .5f + .5f * (float) Math.sin(t * 4 - 1.5f);
            for (int i = 3; i > 0; i--) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.3f * i)); p.setColor(alpha(col, .22f * pulse * mix.x));
                c.drawRoundRect(r, R, R, p);
            }
        }
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); // сверху углы острее, чтобы карточка целиком закрывала часы и батарею
        float Rt = Math.min(R, lerp(R, dp(22), E));
        clip.rewind(); clip.addRoundRect(r, new float[]{Rt, Rt, Rt, Rt, R, R, R, R}, Path.Direction.CW); c.drawPath(clip, p);
        c.save(); c.clipPath(clip);
        if (E > .01f && cur != null) {   // мягкий цветной отсвет от обложки
            p.setShader(new RadialGradient(r.left + W * .2f, r.bottom, Math.max(1, W * .8f), alpha(col, .30f * E), alpha(col, 0), Shader.TileMode.CLAMP));
            c.drawRect(r, p); p.setShader(null);
        }
        float m = sat(mix.x);
        if (prev != null && m < 1) layer(c, prev, 1 - smooth(m * 2), 1 - .15f * m, W, H, cx, false);
        if (cur != null) layer(c, cur, smooth(prev == null ? m : m * 1.6f - .6f), lerp(.8f, 1, m), W, H, cx, true);
        c.restore();
        if (E > .01f) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(.8f)); p.setColor(alpha(0xFFFFFFFF, .13f * E)); c.drawPath(clip, p); p.setStyle(Paint.Style.FILL); }
        c.restore();
    }
    static int alpha(int c, float a) { return (c & 0xFFFFFF) | (int) (sat(a) * 255) << 24; }

    void layer(Canvas c, Act a, float al, float s, float W, float H, float cx, boolean live) {
        if (al < .01f) return;
        int n = c.saveLayerAlpha(r, (int) (al * 255));
        c.scale(s, s, cx, cy);
        float E = sat(e.x), col = 1 - smooth(E * 2.6f), ex = smooth((E - .35f) / .6f), L = r.left, Rr = r.right, T = r.top;
        // значок или обложка «перелетает» между свёрнутым и раскрытым видом
        float s0 = ch * .68f, s1 = dp(56), S = lerp(s0, s1, e.x);
        float ix = lerp(L + ch * .5f + dp(1), L + dp(20) + s1 / 2, E), iy = lerp(T + ch / 2, T + dp(46) + s1 / 2, E);
        if (a.type == Act.CHARGE) bolt(c, L + ch * .52f, T + ch / 2, ch * .5f, a.color);
        else {
            float rad = a.type == Act.MEDIA ? lerp(s0 * .3f, dp(14), E) : lerp(s0 / 2, dp(16), E);
            float k = live ? art.x : 1, g = a.type == Act.MEDIA && !a.playing ? lerp(1, .9f, E * (1 - sat(pp.x))) : 1;
            if (k < .5f && oldArt != null) bmp(c, oldArt, ix, iy, S * g * (1 - k), rad, a.color);
            else bmp(c, a.icon, ix, iy, S * g * lerp(.4f, 1, live && art.t == 1 && k < 1 ? k : 1), rad, a.color);
        }
        // правая часть
        if (a.type == Act.MEDIA) equalizer(c, lerp(Rr - ch * .5f - dp(3), Rr - dp(34), E), lerp(T + ch / 2, T + dp(24), E), lerp(ch * .5f, dp(20), E), a.color);
        if (col > 0) {
            float right = Rr - ch * .32f, room = W / 2 - cam / 2 - ch * .32f - dp(3);
            if (a.type == Act.CHARGE) text(c, a.chip, right, T + ch / 2, 13, bold, alpha(a.color, col), Paint.Align.RIGHT, room, true);
            else if (a.type == Act.NOTIF) {
                float k = live ? lerp(.3f, 1, mix.x) : 1; bubble(c, Rr - ch * .54f, T + ch / 2, ch * .5f * k, alpha(a.color, col));
            } else if (a.type == Act.ONGOING) {
                String t = a.chrono ? a.chronoText() : a.chip;
                if (!t.isEmpty()) text(c, t, right, T + ch / 2, 12.5f, bold, alpha(a.color, col), Paint.Align.RIGHT, room, true);
                else if (a.max > 0) ring(c, Rr - ch * .5f, T + ch / 2, ch * .26f, a.prog / (float) a.max, a.color, col);
                else { p.setColor(alpha(a.color, col)); c.drawCircle(Rr - ch * .5f, T + ch / 2, dp(3.5f), p); }
            }
        }
        if (ex > 0) {
            c.save(); c.translate(0, dp(10) * (1 - ex));
            expanded(c, a, ex, L, Rr, T, cx, live);
            c.restore();
        }
        c.restoreToCount(n);
    }

    void expanded(Canvas c, Act a, float al, float L, float R, float T, float cx, boolean live) {
        float x = L + dp(20), tx = x + dp(56 + 14), rr = R - dp(20);
        text(c, a.app, x, T + dp(24), 12, med, alpha(0xFF9AA0AE, al), Paint.Align.LEFT, cx - cam / 2 - x - dp(8), true);
        float tr = rr;
        if (a.chrono) {
            String t = a.chronoText(); tp.setTextSize(dp(24)); tp.setTypeface(bold); tr = rr - tp.measureText(t) - dp(10);
            text(c, t, rr, T + dp(74), 24, bold, alpha(a.color, al), Paint.Align.RIGHT, dp(130), false);
        }
        boolean one = a.text.isEmpty();
        text(c, a.title, tx, T + dp(one ? 74 : 63), 16, bold, alpha(0xFFFFFFFF, al), Paint.Align.LEFT, tr - tx, true);
        if (!one) text(c, a.text, tx, T + dp(85), 13.5f, Typeface.DEFAULT, alpha(0xFFB8BCC8, al), Paint.Align.LEFT, tr - tx, true);
        if (a.type == Act.MEDIA) {
            float y = T + dp(120), f = a.dur > 0 ? a.position() / (float) a.dur : 0;
            if (live && seek >= 0) f = seek;
            wave(c, x, rr, y, sat(f), a.color, al, live);
            if (a.dur > 0) {
                text(c, Act.time((long) (f * a.dur)), x, y + dp(15), 11, med, alpha(0xFF9AA0AE, al), Paint.Align.LEFT, dp(70), false);
                text(c, Act.time(a.dur), rr, y + dp(15), 11, med, alpha(0xFF9AA0AE, al), Paint.Align.RIGHT, dp(70), false);
                if (live) hits.add(new Hit(new RectF(x - dp(8), y - dp(14), rr + dp(8), y + dp(12)), 10));
            }
            float by = T + dp(164);
            for (int i = 0; i < 3; i++) {
                float bx = cx + (i - 1) * dp(78), k = live && btnId == i ? btn.x : 1;
                c.save(); c.scale(k, k, bx, by);
                if (i == 1) {
                    p.setColor(alpha(a.color, al)); c.drawCircle(bx, by, dp(23), p); playPause(c, bx, by, dp(9), alpha(0xFF000000, al));
                } else skip(c, bx, by, dp(9), i == 0 ? -1 : 1, alpha(0xFFFFFFFF, al));
                c.restore();
                if (live) hits.add(new Hit(new RectF(bx - dp(32), by - dp(25), bx + dp(32), by + dp(27)), i));
            }
            return;
        }
        float y = T + dp(120);
        if (a.max > 0 || a.indet) {
            float f = a.indet ? .35f + .25f * (float) Math.sin(SystemClock.uptimeMillis() / 500f) : sat(a.prog / (float) a.max);
            p.setColor(alpha(0xFFFFFFFF, .16f * al)); q.set(x, y - dp(3), rr, y + dp(3)); c.drawRoundRect(q, dp(3), dp(3), p);
            p.setColor(alpha(a.color, al)); q.right = lerp(x, rr, f); c.drawRoundRect(q, dp(3), dp(3), p);
            y += dp(22);
        }
        int n = Math.min(3, a.actions.size());
        for (int i = 0; i < n; i++) {
            float g = dp(8), bw = (rr - x - g * (n - 1)) / n, bx = x + i * (bw + g), k = live && btnId == 20 + i ? btn.x : 1;
            q.set(bx, y - dp(6), bx + bw, y + dp(30));
            RectF hit = new RectF(q);
            c.save(); c.scale(k, k, q.centerX(), q.centerY());
            p.setColor(alpha(a.color, .2f * al)); c.drawRoundRect(q, dp(18), dp(18), p);
            CharSequence t = a.actions.get(i).title;
            text(c, t == null ? "" : t.toString(), q.centerX(), q.centerY(), 13, med, alpha(a.color, al), Paint.Align.CENTER, bw - dp(14), true);
            c.restore();
            if (live) hits.add(new Hit(hit, 20 + i));
        }
    }

    void text(Canvas c, String s, float x, float y, float size, Typeface f, int color, Paint.Align al, float room, boolean cut) {
        if (s == null || s.isEmpty() || room < dp(6)) return;
        tp.setTypeface(f); tp.setTextSize(dp(size)); tp.setColor(color); tp.setTextAlign(al);
        // короткие подписи (время, проценты) сжимаем, длинные обрезаем многоточием
        if (cut && s.length() <= 8) { float mw = tp.measureText(s); if (mw > room) tp.setTextSize(dp(size) * Math.max(.72f, room / mw)); }
        CharSequence t = cut ? TextUtils.ellipsize(s, tp, room, TextUtils.TruncateAt.END) : s;
        c.drawText(t, 0, t.length(), x, y - (tp.ascent() + tp.descent()) / 2, tp);
    }
    void bmp(Canvas c, Bitmap b, float x, float y, float s, float rad, int color) {
        if (s < 1) return;
        q.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2);
        if (b == null) { p.setColor(alpha(color, .9f)); c.drawRoundRect(q, rad, rad, p); return; }
        BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix();
        float k = s / Math.min(b.getWidth(), b.getHeight());
        m.setScale(k, k); m.postTranslate(x - b.getWidth() * k / 2, y - b.getHeight() * k / 2);
        sh.setLocalMatrix(m); img.setShader(sh); c.drawRoundRect(q, rad, rad, img); img.setShader(null);
    }
    void equalizer(Canvas c, float x, float y, float size, int color) {
        float t = SystemClock.uptimeMillis() / 1000f, bw = size * .15f, gap = size * .12f; p.setColor(color);
        for (int i = 0; i < 4; i++) {
            float v = .5f + .3f * (float) Math.sin(t * (6.1f + i * 1.7f) + i * 1.9f) + .2f * (float) Math.sin(t * (11.3f - i * 1.3f) + i);
            float hh = Math.max(bw, size * (.16f + .84f * v) * sat(eq.x)), bx = x + (i - 1.5f) * (bw + gap);
            q.set(bx - bw / 2, y - hh / 2, bx + bw / 2, y + hh / 2); c.drawRoundRect(q, bw / 2, bw / 2, p);
        }
    }
    void ring(Canvas c, float x, float y, float rad, float f, int color, float al) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(dp(2.6f));
        p.setColor(alpha(0xFFFFFFFF, .2f * al)); c.drawCircle(x, y, rad, p);
        q.set(x - rad, y - rad, x + rad, y + rad); p.setColor(alpha(color, al)); c.drawArc(q, -90, 360 * sat(f), false, p);
        p.setStyle(Paint.Style.FILL);
    }
    /** Полоса трека: сыгранная часть бежит волной, на паузе выпрямляется. */
    void wave(Canvas c, float x0, float x1, float y, float f, int color, float al, boolean live) {
        float xs = lerp(x0, x1, f), amp = dp(2.6f) * sat(eq.x) * (live && seek >= 0 ? .3f : 1), t = SystemClock.uptimeMillis() / 170f, len = dp(5.2f);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(dp(3.4f));
        p.setColor(alpha(0xFFFFFFFF, .18f * al)); c.drawLine(Math.min(x1, xs + dp(5)), y, x1, y, p);
        path.rewind(); path.moveTo(x0, y + amp * (float) Math.sin(-t));
        for (float x = x0; x < xs; x += dp(1.5f)) path.lineTo(x, y + amp * (float) Math.sin((x - x0) / len - t) * sat((xs - x) / dp(10)));
        path.lineTo(xs, y); p.setColor(alpha(color, al)); c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL); c.drawCircle(xs, y, dp(live && seek >= 0 ? 8 : 5.5f), p);
    }
    /** Значок сообщения: облачко с тремя точками. */
    void bubble(Canvas c, float x, float y, float s, int color) {
        p.setColor(color); q.set(x - s * .5f, y - s * .42f, x + s * .5f, y + s * .3f); c.drawRoundRect(q, s * .26f, s * .26f, p);
        path.rewind(); path.moveTo(x - s * .28f, y + s * .2f); path.lineTo(x - s * .28f, y + s * .52f); path.lineTo(x + s * .06f, y + s * .28f); path.close(); c.drawPath(path, p);
        p.setColor(0xFF000000); for (int i = -1; i < 2; i++) c.drawCircle(x + i * s * .22f, y - s * .06f, s * .065f, p);
    }
    void bolt(Canvas c, float x, float y, float s, int color) {
        float t = (SystemClock.uptimeMillis() - chargeAt) / 1000f, k = 1 + .1f * (float) Math.sin(t * 5);
        c.save(); c.translate(x, y); c.scale(k * s, k * s); path.rewind();
        path.moveTo(.1f, -.5f); path.lineTo(-.32f, .08f); path.lineTo(-.04f, .08f); path.lineTo(-.1f, .5f); path.lineTo(.32f, -.1f); path.lineTo(.04f, -.1f); path.close();
        p.setColor(color); c.drawPath(path, p); c.restore();
    }
    void playPause(Canvas c, float x, float y, float s, int color) {
        float k = sat(pp.x); p.setColor(color);
        if (k > .01f) { c.save(); c.scale(k, k, x, y); for (int i = -1; i < 2; i += 2) { q.set(x + i * s * .5f - s * .24f, y - s * .85f, x + i * s * .5f + s * .24f, y + s * .85f); c.drawRoundRect(q, s * .2f, s * .2f, p); } c.restore(); }
        if (k < .99f) { c.save(); c.scale(1 - k, 1 - k, x, y); c.rotate(90 * k, x, y); tri(c, x + s * .12f, y, s, 1); c.restore(); }
    }
    void tri(Canvas c, float x, float y, float s, int dir) {
        path.rewind(); path.moveTo(x - dir * s * .7f, y - s * .85f); path.lineTo(x + dir * s * .8f, y); path.lineTo(x - dir * s * .7f, y + s * .85f); path.close(); c.drawPath(path, p);
    }
    void skip(Canvas c, float x, float y, float s, int dir, int color) {
        p.setColor(color); tri(c, x - dir * s * .55f, y, s * .85f, dir); tri(c, x + dir * s * .65f, y, s * .85f, dir);
    }

    // ---------- касания ----------
    float dx, dy; int down = -1; boolean moved, longDone;
    final Runnable longPress = this::longTap;
    void longTap() {
        if (cur == null || moved) return;
        longDone = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); press.t = 1;
        Act a = cur; expand(false); host.openAct(a); kick();
    }
    int hit(float x, float y) { for (Hit t : hits) if (t.r.contains(x, y)) return t.id; return -1; }
    @Override public boolean onTouchEvent(MotionEvent ev) {
        float x = ev.getX(), y = ev.getY();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_OUTSIDE: if (want) expand(false); return true;
            case MotionEvent.ACTION_DOWN:
                dx = x; dy = y; moved = longDone = false; down = e.x > .8f ? hit(x, y) : -1;
                ui.removeCallbacks(autoClose);
                if (down == 10) seekTo(x);
                else if (down >= 0) { btnId = down; btn.t = .82f; }
                else { press.t = want ? .98f : .92f; ui.postDelayed(longPress, 480); }
                kick(); return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(x - dx, y - dy) > dp(10)) { moved = true; ui.removeCallbacks(longPress); }
                if (down == 10) { seekTo(x); kick(); }
                return true;
            case MotionEvent.ACTION_CANCEL: case MotionEvent.ACTION_UP:
                ui.removeCallbacks(longPress); press.t = 1; btn.t = 1;
                if (want) ui.postDelayed(autoClose, 9000);
                if (ev.getActionMasked() == MotionEvent.ACTION_UP && !longDone && cur != null) up(x, y);
                seek = -1; down = -1; kick(); return true;
        }
        return true;
    }
    void seekTo(float x) { for (Hit t : hits) if (t.id == 10) seek = sat((x - t.r.left - dp(8)) / (t.r.width() - dp(16))); }
    void up(float x, float y) {
        Act a = cur;
        if (down == 10) {
            if (a.mc != null && seek >= 0) { a.pos = (long) (seek * a.dur); a.posAt = SystemClock.elapsedRealtime(); a.mc.getTransportControls().seekTo(a.pos); }
            return;
        }
        if (moved) {
            float mx = x - dx, my = y - dy;
            if (down >= 0) return;
            if (want) { if (my < -dp(20)) expand(false); }
            else if (Math.abs(mx) > Math.abs(my)) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); host.nextAct(); }
            else if (my > dp(16)) host.shade();
            return;
        }
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (down >= 0 && a.mc != null) {
            android.media.session.MediaController.TransportControls t = a.mc.getTransportControls();
            if (down == 0) t.skipToPrevious(); else if (down == 2) t.skipToNext(); else if (a.playing) t.pause(); else t.play();
        } else if (down >= 20 && down - 20 < a.actions.size()) {
            try { a.actions.get(down - 20).actionIntent.send(); } catch (Exception ignored) {}
            if (a.type == Act.NOTIF) expand(false);
        } else if (down < 0) {
            if (!want) expand(true); else { expand(false); host.openAct(a); }
        }
    }
}
