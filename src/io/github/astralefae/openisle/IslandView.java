package io.github.astralefae.openisle;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import java.util.*;

/** Рисует таблетку и все её анимации. */
final class IslandView extends View {
    interface Host { void layoutNeeded(); void openAct(Act a); void nextAct(); void shade(); void select(String key); void restore(); void touched(); boolean sticky(Act a); }
    final Host host; float d;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Path clip = new Path(), path = new Path(); final RectF r = new RectF(), q = new RectF();
    final Typeface bold = Typeface.create(Typeface.DEFAULT, 700, false), med = Typeface.create(Typeface.DEFAULT, 500, false);

    // настройки, в пикселях
    float cy, ch, cwBase, idleW, cam, expW; boolean idle = true, awake = true, iphone, mic, cams;

    final Spring e = new Spring(0, 260, .74f, .001f);      // раскрытие
    final Spring w, h;                                     // ширина свёрнутой, высота раскрытой
    final Spring vis = new Spring(0, 300, .68f, .002f);    // появление из камеры
    final Spring mix = new Spring(1, 190, 1f, .003f);      // смена события
    final Spring press = new Spring(1, 600, .55f, .001f);  // нажатие
    final Spring pp = new Spring(0, 420, .7f, .003f);      // пауза / воспроизведение
    final Spring art = new Spring(1, 220, .65f, .003f);    // смена обложки
    final Spring btn = new Spring(1, 520, .5f, .002f); int btnId = -1;
    final Spring eq = new Spring(0, 90, 1f, .003f);        // громкость эквалайзера
    final Spring bub = new Spring(0, 230, .7f, .003f);     // второй пузырёк
    final Spring fx = new Spring(0, 170, .8f, .002f);      // экранчик со сценкой под островом
    int scene = -1, drawn; long sceneAt; Scene art2; Bitmap frame; final Paint pix = new Paint(); final Runnable frameTick = this::invalidate;
    int cellPx = 4; float cell() { return cellPx; }
    float fxW() { return Scene.W * cell(); } float fxH() { return Scene.H * cell(); }
    void setScene(int n) {
        if (n == scene) return;
        if (n >= 0) { drawn = n; sceneAt = SystemClock.uptimeMillis(); if (art2 == null) { art2 = new Scene(); frame = Bitmap.createBitmap(Scene.W, Scene.H, Bitmap.Config.ARGB_8888); } }
        scene = n; retarget(); kick();
    }
    int lock; long lockAt;                                 // 0 нет, 1 закрыт, 2 открыт
    Act second, bubAct; float bubX;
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
    void setAct(Act a, Act sec) {
        second = sec; if (sec != null) bubAct = sec;
        boolean same = a != null && cur != null && a.key.equals(cur.key);
        if (same) {
            if (a.type == Act.MEDIA && (!a.title.equals(cur.title) || (cur.icon != a.icon && a.icon != null))) { oldArt = cur.icon; art.snap(0); art.t = 1; }
        } else if (a != cur) {
            prev = cur; mix.snap(0); mix.t = 1; oldArt = null; art.snap(1); seek = -1;
            pp.snap(a != null && a.playing ? 1 : 0);
            chargeAt = SystemClock.uptimeMillis();
            if (a == null) want = false;
        }
        cur = a; retarget(); kick();
    }
    void setLock(int s, boolean anim) {
        if (s == lock) return;
        if (s > 0) lockAt = anim ? SystemClock.uptimeMillis() : 0;
        lock = s; kick();
    }
    float lockT() { return lock == 1 ? 0 : lockAt == 0 ? 9 : (SystemClock.uptimeMillis() - lockAt) / 1000f + .2f; }
    void retarget() {
        if (cur != null) {
            pp.t = cur.playing ? 1 : 0; eq.t = cur.type == Act.MEDIA && cur.playing ? 1 : 0;
            h.t = expH(cur); if (e.x == 0 && !want) h.snap(h.t);
        }
        w.t = cur == null || cur.key.equals("lock") ? Math.min(idleW, cwBase) : second != null ? Math.max(dp(90), cwBase - dp(8)) : cwBase; // с пузырьком чуть уже
        e.t = want && cur != null ? 1 : 0;
        vis.t = (cur != null || idle || !Hub.hidden.isEmpty()) && awake ? 1 : 0;
        bub.t = second != null && !want && awake && scene < 0 ? 1 : 0; fx.t = scene >= 0 && !want && awake ? 1 : 0;
        host.layoutNeeded();
    }
    void expand(boolean on) { expand(on, 9000); }
    void expand(boolean on, long ms) {
        if (on && cur == null) return;
        want = on; seek = -1; ui.removeCallbacks(autoClose);
        if (on) ui.postDelayed(autoClose, ms);
        retarget(); kick();
    }
    boolean big() { return want || e.x > .004f || e.t > 0; }
    float collapsedW() { return Math.max(w.x, w.t) * 1.12f + dp(10) + (second != null || bub.x > 0 ? 2 * (ch + dp(8)) : 0); }
    float top() { return Math.max(0, cy - ch / 2); }
    void kick() { if (last == 0) last = System.nanoTime(); setVisibility(VISIBLE); invalidate(); }
    float expH(Act a) {
        if (a.type == Act.MEDIA) return dp(196);
        float v = dp(48 + 54 + 18);
        if (a.max > 0 || a.indet) v += dp(22);
        if (!a.btns.isEmpty()) v += dp(48);
        return v;
    }

    // ---------- рисование ----------
    @Override protected void onDraw(Canvas c) {
        long now = System.nanoTime(); float dt = last == 0 ? .008f : Math.min(.032f, (now - last) / 1e9f); last = now;
        boolean wasBig = big(), move = false;
        for (Spring s : new Spring[]{e, w, h, vis, mix, press, pp, art, btn, eq, bub, fx}) move |= s.step(dt);
        hits.clear();
        if (vis.x > .02f) paint(c);
        if (move) postInvalidateOnAnimation();
        else {
            last = 0; prev = null; oldArt = null; if (bub.x == 0) bubAct = null;
            if (vis.x == 0) { post(() -> { if (vis.x == 0 && vis.t == 0) setVisibility(GONE); }); }
            else if (awake && lock == 2 && SystemClock.uptimeMillis() - lockAt < 1200) { last = now; postInvalidateOnAnimation(); }
            else if (awake && cur != null) {
                ui.removeCallbacks(tick);
                boolean live = cur.type == Act.CHARGE || cur.glyph > 0 && SystemClock.uptimeMillis() - chargeAt < 1800 || cur.type == Act.MEDIA && cur.playing || cur.indet && e.x > 0;
                if (live) { last = now; postInvalidateDelayed(e.x > 0 || cur.glyph > 0 ? 16 : 33); }
                else if (cur.chrono || second != null && second.chrono) ui.postDelayed(tick, 500);
            }
        }
        ui.removeCallbacks(frameTick); if (!move && fx.x > 0 && last == 0) ui.postDelayed(frameTick, 50); // 20 кадров в секунду, чтобы не тратить батарею
        if (wasBig != big() || !move) post(host::layoutNeeded);
    }

    void paint(Canvas c) {
        float cx = getWidth() / 2f, ee = e.x, E = sat(ee), top = top();
        float W = Math.min(lerp(w.x, expW, ee), expW * 1.012f), H = lerp(ch, h.x, ee), R = Math.min(H / 2, lerp(ch / 2, dp(38), E));
        float F = Math.max(0, fx.x) * (1 - E); if (F > 0) { W = lerp(W, Math.max(W, fxW() + dp(6)), Math.min(1, F)); H += fxH() * F + dp(6) * Math.min(1, F); R = lerp(R, dp(24), Math.min(1, F)); }
        float sc = press.x;
        c.save();
        c.scale(sc * vis.x, sc * vis.x, cx, cy);
        r.set(cx - W / 2, top, cx + W / 2, top + H);
        paintBubble(c, cx, W, E);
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
        float Rt = Math.min(R, lerp(R, F > 0 ? ch / 2 : dp(22), Math.max(E, sat(F))));
        clip.rewind(); clip.addRoundRect(r, new float[]{Rt, Rt, Rt, Rt, R, R, R, R}, Path.Direction.CW); c.drawPath(clip, p);
        c.save(); c.clipPath(clip);
        if (E > .01f && cur != null) {   // мягкий цветной отсвет от обложки
            p.setShader(new RadialGradient(r.left + W * .2f, r.bottom, Math.max(1, W * .8f), alpha(col, .30f * E), alpha(col, 0), Shader.TileMode.CLAMP));
            c.drawRect(r, p); p.setShader(null);
        }
        if (F > .01f && art2 != null) {
            art2.draw(drawn, (SystemClock.uptimeMillis() - sceneAt) / 1000f); frame.setPixels(art2.px, 0, Scene.W, 0, 0, Scene.W, Scene.H);
            float fw = fxW(), y0 = top + ch + dp(1); q.set(cx - fw / 2, y0, cx + fw / 2, y0 + fxH());
            c.save(); path.rewind(); path.addRoundRect(q, dp(19), dp(19), Path.Direction.CW); c.clipPath(path); pix.setAlpha((int) (255 * smooth(F * 1.6f - .6f) * smooth((SystemClock.uptimeMillis() - sceneAt) / 700f))); c.drawBitmap(frame, null, q, pix); c.restore();
        }
        float m = sat(mix.x);
        if (prev != null && m < 1) layer(c, prev, 1 - smooth(m * 2), 1 - .15f * m, W, H, cx, false);
        if (cur != null) layer(c, cur, smooth(prev == null ? m : m * 1.6f - .6f), lerp(.8f, 1, m), W, H, cx, true);
        if ((mic || cams) && E < .5f) { // камера или микрофон заняты: точка у объектива
            p.setColor(alpha(cams ? Act.GREEN : Act.AMBER, 1 - E * 2)); c.drawCircle(cx - cam / 2 - dp(6), cy, dp(2.6f), p);
        }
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
        if (a.glyph > 0) {
            q.set(ix - S / 2, iy - S / 2, ix + S / 2, iy + S / 2); p.setColor(alpha(a.color, .2f * E)); c.drawRoundRect(q, dp(16), dp(16), p);
            boolean lk = a.key.equals("lock"); float lt = lockT(), z = lk && lock == 2 ? 1 + .18f * (float) Math.sin(Math.min(lt, 1) * Math.PI) : 1;
            glyph(c, a.glyph, ix, iy, lerp(ch * .54f, dp(32), e.x) * z, a.color, lk ? lt : live ? (SystemClock.uptimeMillis() - chargeAt) / 1000f : 9);
        }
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
            if (a.type >= Act.CHARGE && a.chip.equals("✓")) glyph(c, Act.CHECK, Rr - ch * .54f, T + ch / 2, ch * .46f, alpha(a.color, col), live ? (SystemClock.uptimeMillis() - chargeAt) / 1000f - .25f : 9);
            else if (a.type >= Act.CHARGE) text(c, a.chip, right, T + ch / 2, 13, bold, alpha(a.color, col), Paint.Align.RIGHT, room, true);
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
            wave(c, x, rr, y, sat(f), a.color, al, live, a.title.hashCode() & 0xFFFF);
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
        int n = Math.min(3, a.btns.size());
        for (int i = 0; i < n; i++) {
            float g = dp(8), bw = (rr - x - g * (n - 1)) / n, bx = x + i * (bw + g), k = live && btnId == 20 + i ? btn.x : 1;
            q.set(bx, y - dp(6), bx + bw, y + dp(30));
            RectF hit = new RectF(q);
            c.save(); c.scale(k, k, q.centerX(), q.centerY());
            Act.Btn b = a.btns.get(i); boolean solid = a.call; // кнопки звонка яркие, как у iPhone
            p.setColor(alpha(b.color, (solid ? 1 : .2f) * al)); c.drawRoundRect(q, dp(18), dp(18), p);
            text(c, b.title, q.centerX(), q.centerY(), 13, med, alpha(solid ? 0xFF000000 : b.color, al), Paint.Align.CENTER, bw - dp(14), true);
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
    /** Полоса трека, вид выбирается в настройках: 0 переливы как в шторке One UI, 1 как у iPhone, 2 столбики, 3 прежняя волна, 4 волна с чёрточкой. */
    int bar;
    void wave(Canvas c, float x0, float x1, float y, float f, int color, float al, boolean live, int seed) {
        boolean drag = live && seek >= 0; float xs = lerp(x0, x1, f), on = sat(eq.x) * (drag ? .3f : 1); int rest = alpha(0xFFFFFFFF, .22f * al), done = alpha(color, al);
        if (bar == 0) { flow(c, x0, x1, xs, y, color, al, on, drag); return; }
        if (bar == 1) {
            float hh = dp(drag ? 5.5f : 3.5f);
            q.set(x0, y - hh, x1, y + hh); p.setColor(rest); c.drawRoundRect(q, hh, hh, p);
            c.save(); path.rewind(); path.addRoundRect(q, hh, hh, Path.Direction.CW); c.clipPath(path); p.setColor(done); c.drawRect(x0, y - hh, xs, y + hh, p); c.restore();
            return;
        }
        if (bar == 2) {
            float step = dp(5), bw = dp(2.8f), t = SystemClock.uptimeMillis() / 1000f; int n = (int) ((x1 - x0) / step);
            step = (x1 - x0 - bw) / (n - 1);
            for (int i = 0; i < n; i++) {
                float z = (float) Math.abs(Math.sin(i * 12.9898 + seed % 997) * 43758.5453) % 1, bx = x0 + bw / 2 + i * step, k = 1 + .22f * on * (float) Math.sin(t * 5 + i * .8f);
                float hh = dp(2 + 7 * z * (.55f + .45f * (float) Math.sin(i * .37f + seed % 31)) ) * (bx <= xs ? k : 1) * (drag ? 1.15f : 1); hh = Math.max(bw / 2, Math.min(dp(10), hh));
                q.set(bx - bw / 2, y - hh, bx + bw / 2, y + hh); p.setColor(bx <= xs ? done : rest); c.drawRoundRect(q, bw / 2, bw / 2, p);
            }
            return;
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); path.rewind();
        if (bar == 4) {
            // волна затухает по обе стороны от бегунка, сам бегунок: вертикальная чёрточка
            float len = dp(20), amp = dp(2) * on, ph = SystemClock.uptimeMillis() / 1000f * dp(12) % len, half = len * .75f; p.setStrokeWidth(dp(2.4f));
            for (float x = x0; x <= x1; x += dp(1)) {
                float yy = y + amp * sat((xs + half - x) / (2 * half)) * (float) Math.cos((x - x0 - ph) / len * 2 * Math.PI);
                if (x == x0) path.moveTo(x, yy); else path.lineTo(x, yy);
            }
            c.save(); c.clipRect(xs, y - dp(8), x1 + dp(3), y + dp(8)); p.setColor(rest); c.drawPath(path, p); c.restore();
            c.save(); c.clipRect(x0 - dp(3), y - dp(8), xs, y + dp(8)); p.setColor(done); c.drawPath(path, p); c.restore();
            p.setStyle(Paint.Style.FILL); float tw = dp(drag ? 3 : 2), th = dp(drag ? 10 : 8); q.set(xs - tw, y - th, xs + tw, y + th); c.drawRoundRect(q, tw, tw, p);
            return;
        }
        float amp = dp(2.6f) * on, t = SystemClock.uptimeMillis() / 170f, len = dp(5.2f);
        p.setStrokeWidth(dp(3.4f)); p.setColor(rest); c.drawLine(Math.min(x1, xs + dp(5)), y, x1, y, p);
        path.moveTo(x0, y + amp * (float) Math.sin(-t));
        for (float x = x0; x < xs; x += dp(1.5f)) path.lineTo(x, y + amp * (float) Math.sin((x - x0) / len - t) * sat((xs - x) / dp(10)));
        path.lineTo(xs, y); p.setColor(done); c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL); c.drawCircle(xs, y, dp(drag ? 8 : 5.5f), p);
    }
    static int tone(int c, float hue, float white) {
        float[] z = new float[3]; Color.colorToHSV(c, z); z[0] = (z[0] + hue + 360) % 360; int k = Color.HSVToColor(z);
        return Color.rgb((int) lerp(Color.red(k), 255, white), (int) lerp(Color.green(k), 255, white), (int) lerp(Color.blue(k), 255, white));
    }
    // горбы переливов: скорость, сдвиг, ширина, высота, оттенок, доля белого, плотность
    static final float[][] FLOW = {{.105f, .10f, .17f, 1f, 0, 0, .95f}, {.150f, .55f, .12f, .72f, -18, .1f, .8f}, {.125f, .80f, .15f, .8f, 14, .15f, .55f},
        {.170f, .30f, .13f, .62f, -24, .5f, .7f}, {.115f, .02f, .15f, .74f, 0, .68f, .75f}, {.140f, .47f, .14f, .6f, 8, .75f, .6f}};
    void flow(Canvas c, float x0, float x1, float xs, float y, int color, float al, float on, boolean drag) {
        float hh = dp(2.5f), rad = dp(drag ? 9.5f : 8), t = SystemClock.uptimeMillis() / 1000f, len = xs - x0;
        p.setStyle(Paint.Style.FILL);
        if (xs + rad + dp(3) < x1) { p.setColor(alpha(0xFFFFFFFF, .32f * al)); q.set(xs + rad + dp(3), y - hh, x1, y + hh); c.drawRoundRect(q, hh, hh, p); }
        if (on > .01f && len > dp(12)) {
            float high = dp(11) * on * Math.min(1, len / dp(90)), step = Math.max(dp(1.5f), len / 90);
            for (float[] w : FLOW) {
                float u0 = (t * w[0] + w[1]) % 1, a = high * w[3] * (float) Math.sin(Math.PI * u0);
                path.rewind(); path.moveTo(x0, y);
                for (float x = x0; x < xs; x += step) {
                    float u = (x - x0) / len, z = (u - u0) / w[2], edge = Math.min(1, Math.min(u, 1 - u) * 5);
                    path.lineTo(x, y - hh * .8f * Math.min(1, u * 12) - a * edge * edge * (3 - 2 * edge) * (float) Math.exp(-z * z));
                }
                path.lineTo(xs, y); path.close(); p.setColor(alpha(tone(color, w[4], w[5]), w[6] * al)); c.drawPath(path, p);
            }
        }
        p.setColor(alpha(color, al)); q.set(x0, y - hh, Math.max(x0 + 2 * hh, xs), y + hh); c.drawRoundRect(q, hh, hh, p);
        float gl = rad * (1.75f + .1f * on * (float) Math.sin(t * 2.4f));
        p.setShader(new RadialGradient(xs, y, gl, new int[]{alpha(color, .85f * al), alpha(color, .6f * al), alpha(color, 0)}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP)); c.drawCircle(xs, y, gl, p); p.setShader(null);
        p.setColor(alpha(0xFFFFFFFF, al)); c.drawCircle(xs, y, rad, p); p.setColor(alpha(color, al)); c.drawCircle(xs, y, rad - dp(2), p);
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
    /** Второе событие: капля, которая отделяется от острова справа. */
    void paintBubble(Canvas c, float cx, float W, float E) {
        float B = bub.x * (1 - sat(E * 4)); Act a = second != null ? second : bubAct; bubX = 0;
        if (B < .02f || a == null) return;
        float edge = cx + W / 2, br = ch * .45f * lerp(.6f, 1, sat(B)), bx = lerp(edge - ch / 2, edge + dp(4) + ch * .45f, B);
        p.setColor(0xFF000000); c.drawCircle(bx, cy, br, p);
        float n = ch * .36f * (1 - sat(B / .9f)); if (n > 0) c.drawRect(edge - ch / 2, cy - n, bx, cy + n, p);
        float s = ch * .6f * sat(B);
        float part = a.part(); if (part >= 0) { ring(c, bx, cy, br - dp(3.5f), part, a.color, 1); s *= .72f; }
        if (a.glyph > 0) glyph(c, a.glyph, bx, cy, s * .85f, a.color, a.key.equals("lock") ? lockT() : 9); else bmp(c, a.icon, bx, cy, s, s / 2, a.color);
        if (second != null) bubX = bx;
    }
    /** Значки нарисованы в квадрате от -0,5 до 0,5; t: секунды с появления. */
    void glyph(Canvas c, int g, float x, float y, float s, int color, float t) {
        if (g == Act.BOLT) { bolt(c, x, y, s, color); return; }
        float in = smooth(t / .4f), fade = Math.max(0, 1 - t);
        c.save(); c.translate(x, y); c.scale(s, s); p.setColor(color); p.setStrokeWidth(.1f); p.setStrokeCap(Paint.Cap.ROUND); path.rewind();
        if (g == Act.BELL || g == Act.MUTE) {
            c.save(); c.rotate((float) Math.sin(t * 24) * 20 * fade, 0, -.4f);
            path.moveTo(-.38f, .24f); path.lineTo(.38f, .24f); path.cubicTo(.27f, .12f, .28f, 0, .28f, -.1f); path.cubicTo(.28f, -.52f, -.28f, -.52f, -.28f, -.1f); path.cubicTo(-.28f, 0, -.27f, .12f, -.38f, .24f); path.close();
            c.drawPath(path, p); c.drawCircle(0, .36f, .1f, p); c.restore();
            if (g == Act.MUTE) { float k = smooth((t - .15f) / .3f), z = lerp(-.42f, .42f, k); int a0 = p.getColor(); if (k > 0) { p.setStrokeWidth(.24f); p.setColor(0xFF000000); c.drawLine(-.42f, -.42f, z, z, p); p.setStrokeWidth(.1f); p.setColor(a0); c.drawLine(-.42f, -.42f, z, z, p); } }
        } else if (g == Act.VIBE) {
            c.translate((float) Math.sin(t * 70) * .06f * fade, 0); q.set(-.18f, -.36f, .18f, .36f); c.drawRoundRect(q, .08f, .08f, p);
            for (int i = -1; i < 2; i += 2) { c.drawLine(i * .32f, -.2f, i * .32f, .2f, p); c.drawLine(i * .47f, -.1f, i * .47f, .1f, p); }
        } else if (g == Act.MOON) {
            c.rotate(-70 * (1 - in)); path.addCircle(0, 0, .44f, Path.Direction.CW); Path cut = new Path(); cut.addCircle(.22f, -.18f, .37f, Path.Direction.CW); path.op(cut, Path.Op.DIFFERENCE); c.drawPath(path, p);
        } else if (g == Act.PHONES) {
            float k = 1 + .18f * (float) Math.sin(t * 14) * fade; c.scale(k, k);
            p.setStyle(Paint.Style.STROKE); q.set(-.36f, -.38f, .36f, .36f); c.drawArc(q, 180, 180, false, p); p.setStyle(Paint.Style.FILL);
            for (int i = -1; i < 2; i += 2) { q.set(i * .35f - .11f, 0, i * .35f + .11f, .4f); c.drawRoundRect(q, .1f, .1f, p); }
        } else if (g == Act.LOW) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(.07f); q.set(-.46f, -.24f, .34f, .24f); c.drawRoundRect(q, .1f, .1f, p); p.setStyle(Paint.Style.FILL);
            q.set(.41f, -.09f, .48f, .09f); c.drawRoundRect(q, .03f, .03f, p); q.set(-.37f, -.15f, lerp(.25f, -.2f, in), .15f); c.drawRoundRect(q, .04f, .04f, p);
        } else if (g == Act.LEAF) {
            c.rotate(-40 * (1 - in)); path.moveTo(-.3f, .32f); path.cubicTo(-.55f, -.3f, .1f, -.44f, .42f, -.4f); path.cubicTo(.46f, .12f, .2f, .46f, -.3f, .32f); path.close(); c.drawPath(path, p);
            p.setColor(0xFF000000); p.setStrokeWidth(.06f); c.drawLine(-.3f, .32f, .16f, -.14f, p); p.setColor(color); c.drawLine(-.42f, .44f, -.28f, .3f, p);
        } else if (g == Act.LOCK) {
            float k = smooth((t - .3f) / .3f); q.set(-.3f, -.02f, .3f, .44f); c.drawRoundRect(q, .1f, .1f, p);
            c.translate(0, -.08f * k); c.rotate(-28 * k, -.18f, 0); path.moveTo(-.18f, .02f); path.lineTo(-.18f, -.18f); q.set(-.18f, -.38f, .18f, -.02f); path.arcTo(q, 180, 180); path.lineTo(.18f, .02f - .1f * k);
            p.setStyle(Paint.Style.STROKE); c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
        } else if (g == Act.TORCH) {
            path.moveTo(-.24f, -.44f); path.lineTo(.24f, -.44f); path.lineTo(.24f, -.24f); path.lineTo(.12f, -.06f); path.lineTo(.12f, .44f); path.lineTo(-.12f, .44f); path.lineTo(-.12f, -.06f); path.lineTo(-.24f, -.24f); path.close(); c.drawPath(path, p);
            p.setColor(0xFF000000); c.drawCircle(0, .1f, .05f, p);
        } else if (g == Act.PLANE) {
            c.translate(-.5f * (1 - in), .5f * (1 - in)); c.rotate(45); float[] v = {.08f, -.34f, .08f, -.1f, .46f, .14f, .46f, .24f, .08f, .12f, .06f, .32f, .17f, .41f, .17f, .48f};
            path.moveTo(0, -.48f); for (int i = 0; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]); path.lineTo(0, .42f); for (int i = v.length - 2; i >= 0; i -= 2) path.lineTo(-v[i], v[i + 1]); path.close(); c.drawPath(path, p);
        } else if (g == Act.CHECK && t > 0) {
            float a1 = sat(in * 2.5f), a2 = sat((in - .4f) / .6f); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(.14f); p.setStrokeJoin(Paint.Join.ROUND);
            path.moveTo(-.32f, .02f); path.lineTo(lerp(-.32f, -.08f, a1), lerp(.02f, .26f, a1)); if (a2 > 0) path.lineTo(lerp(-.08f, .36f, a2), lerp(.26f, -.24f, a2)); c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
        }
        c.restore();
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
        if (iphone && !want) { expand(true); return; }
        Act a = cur; expand(false); host.openAct(a); kick();
    }
    boolean skipTap;
    int hit(float x, float y) { for (Hit t : hits) if (t.r.contains(x, y)) return t.id; return -1; }
    @Override public boolean onTouchEvent(MotionEvent ev) {
        float x = ev.getX(), y = ev.getY(); if (skipTap && ev.getActionMasked() != MotionEvent.ACTION_DOWN && ev.getActionMasked() != MotionEvent.ACTION_OUTSIDE) return true;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_OUTSIDE: host.touched(); if (want && !host.sticky(cur)) expand(false); return true;
            case MotionEvent.ACTION_DOWN:
                skipTap = scene >= 0; host.touched(); if (skipTap) return true; // первое касание только убирает сценку
                dx = x; dy = y; moved = longDone = false; down = e.x > .8f ? hit(x, y) : bubX > 0 && x > bubX - ch / 2 - dp(3) ? 99 : -1;
                ui.removeCallbacks(autoClose);
                if (down == 99) { kick(); return true; }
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
                if (want) ui.postDelayed(autoClose, cur != null && cur.ring ? 180000 : 9000);
                if (ev.getActionMasked() == MotionEvent.ACTION_UP && !longDone) { if (cur != null) up(x, y); else host.restore(); }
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
        if (down == 99) { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); if (second != null) host.select(second.key); return; }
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
        } else if (down >= 20 && down - 20 < a.btns.size()) {
            a.btns.get(down - 20).run.run(); if (a.type != Act.MEDIA) expand(false);
        } else if (down < 0) {
            if (!want && iphone && (a.open != null || a.mc != null)) host.openAct(a); else if (!want) expand(true); else { expand(false); host.openAct(a); }
        }
    }
}
