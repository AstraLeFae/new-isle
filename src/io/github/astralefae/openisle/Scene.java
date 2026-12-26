package io.github.astralefae.openisle;
import java.util.Arrays;

/** Пиксельные сценки для покоя. Всё нарисовано кодом, без Android, поэтому кадры можно смотреть и на компьютере. */
final class Scene {
    static final int W = 96, H = 62, N = 5; static final String[] NAMES = {"Волшебница Искра", "Кот и светлячок", "Космос", "Аквариум", "Костёр"};
    final int[] px = new int[W * H];

    // ---------- кисти ----------
    static float s(double v) { return (float) Math.sin(v); }
    static float cl(float v) { return Math.max(0, Math.min(1, v)); }
    static float in(float t, float a, float b) { float v = cl((t - a) / (b - a)); return v * v * (3 - 2 * v); }
    static float rnd(int i) { double v = Math.sin(i * 127.1 + 311.7) * 43758.5453; return (float) (v - Math.floor(v)); }
    void dot(float x, float y, int c, float a) {
        int i = Math.round(x), j = Math.round(y); if (i < 0 || j < 0 || i >= W || j >= H || a <= 0) return;
        int o = px[j * W + i]; a = Math.min(1, a); int r = 0;
        for (int k = 0; k < 24; k += 8) r |= (int) ((o >> k & 255) * (1 - a) + (c >> k & 255) * a) << k;
        px[j * W + i] = 0xFF000000 | r;
    }
    void dot(float x, float y, int c) { dot(x, y, c, 1); }
    void rect(float x, float y, float w, float h, int c) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) dot(x + i, y + j, c); }
    void oval(float x, float y, float rx, float ry, int c) { oval(x, y, rx, ry, c, 1); }
    void oval(float x, float y, float rx, float ry, int c, float a) {
        for (int j = (int) Math.floor(y - ry); j <= y + ry; j++) for (int i = (int) Math.floor(x - rx); i <= x + rx; i++) { float u = (i - x) / rx, v = (j - y) / ry; if (u * u + v * v <= 1) dot(i, j, c, a); }
    }
    void line(float x0, float y0, float x1, float y1, float w, int c) {
        int n = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) + 1; for (int i = 0; i <= n; i++) { float x = x0 + (x1 - x0) * i / n, y = y0 + (y1 - y0) * i / n; if (w <= 1.2f) dot(x, y, c); else oval(x, y, w / 2, w / 2, c); }
    }
    void poly(int c, float... p) {
        int n = p.length / 2; float a = 99, b = 0; for (int i = 0; i < n; i++) { a = Math.min(a, p[2 * i + 1]); b = Math.max(b, p[2 * i + 1]); }
        for (int y = (int) Math.floor(a); y <= b; y++) for (int x = 0; x < W; x++) {
            boolean in = false; float cy = y + .01f;
            for (int i = 0, j = n - 1; i < n; j = i++) if (p[2 * i + 1] > cy != p[2 * j + 1] > cy && x < (p[2 * j] - p[2 * i]) * (cy - p[2 * i + 1]) / (p[2 * j + 1] - p[2 * i + 1]) + p[2 * i]) in = !in;
            if (in) dot(x, y, c);
        }
    }
    void glow(float x, float y, float r, int c, float a) { for (int j = (int) (y - r); j <= y + r; j++) for (int i = (int) (x - r); i <= x + r; i++) { float q = (float) Math.hypot(i - x, j - y) / r; if (q < 1) dot(i, j, c, a * (1 - q) * (1 - q)); } }
    void spark(float x, float y, int c, float a) { dot(x, y, 0xFFFFFF, a); dot(x - 1, y, c, a * .6f); dot(x + 1, y, c, a * .6f); dot(x, y - 1, c, a * .6f); dot(x, y + 1, c, a * .6f); }
    void zzz(float x, float y, float t, int c) { for (int k = 0; k < 2; k++) { float u = (t * .35f + k * .5f) % 1, a = s(u * Math.PI); int zx = Math.round(x + u * 8 + s(u * 6)), zy = Math.round(y - u * 13); for (int i = 0; i < 3; i++) { dot(zx + i, zy, c, a); dot(zx + i, zy + 2, c, a); } dot(zx + 1, zy + 1, c, a); } }
    void stars(int n, int h, float t) { for (int i = 0; i < n; i++) dot(rnd(i) * W, rnd(i + 90) * h, 0xBFC8E8, .25f + .5f * cl(.5f + .5f * s(t * (.6 + rnd(i + 40)) + i))); }

    void draw(int n, float t) {
        Arrays.fill(px, 0xFF000000);
        switch (n) { case 0: mage(t % 40); break; case 1: cat(t % 32); break; case 2: space(t); break; case 3: fish(t); break; default: fire(t); }
    }

    // ---------- волшебница ----------
    static final int SKIN = 0xFFDCC4, HAIR = 0xF0763A, HAIR2 = 0xC9552A, HAT = 0x4453B8, HAT2 = 0x323D8C, CLOAK = 0x5A6AD6, GOLD = 0xFFD166;
    void mage(float t) {
        stars(16, 34, t); float g = 57;
        for (int x = 0; x < W; x++) { dot(x, 58, 0x2F6B4A); dot(x, 59, 0x24543B); dot(x, 60, 0x1B4030); if (rnd(x + 7) > .7f) dot(x, 57, 0x3C8560); }
        // цветы из искр вырастают после заклинания и гаснут к концу
        float grow = in(t, 15, 19) * (1 - in(t, 37, 39.5f));
        for (int i = 0; i < 9; i++) { float k = cl(grow * 2 - rnd(i + 3)); if (k <= 0) continue; float fx = 6 + i * 10.4f, h = 3 + rnd(i) * 5; int c = new int[]{0x7CF5C4, 0xFFD166, 0xFF8FB1, 0x8FC7FF}[i % 4];
            line(fx, 57, fx, 57 - h * k, 1, 0x3C8560); if (k > .6f) { float y = 57 - h * k; glow(fx, y, 5, c, .3f + .12f * s(t * 2 + i)); dot(fx, y, 0xFFFFFF); dot(fx - 1, y, c); dot(fx + 1, y, c); dot(fx, y - 1, c); dot(fx, y + 1, c); } }
        float out = in(t, 37, 40), x = -12 + 58 * in(t, 0, 4.5f) + 66 * out; boolean walk = t < 4.3f || t > 37.2f;
        boolean tea = t > 6 && t < 12, cast = t > 13 && t < 19, sleep = t > 22 && t < 34;
        float bob = walk ? Math.abs(s(t * 7)) * 1.5f : sleep ? .7f + .7f * s(t * 1.6) : .5f + .5f * s(t * 2.4), up = cast ? in(t, 13, 14) * (1 - in(t, 18, 19)) : 0;
        float sit = in(t, 21, 22) * (1 - in(t, 34, 35)) * 4, y = g - bob * .8f + sit * .6f, hy = y - 24 + sit * .7f;
        // ноги
        if (sit < 1) { float st = walk ? s(t * 7) * 2.5f : 0; rect(x - 4 + st, g - 5, 3, 4, 0x3A2F4F); rect(x + 2 - st, g - 5, 3, 4, 0x3A2F4F); rect(x - 5 + st, g - 1, 5, 2, 0x8A5A3C); rect(x + 1 - st, g - 1, 5, 2, 0x8A5A3C); }
        else { rect(x - 7, g - 1, 5, 2, 0x8A5A3C); rect(x + 3, g - 1, 5, 2, 0x8A5A3C); }
        // посох-фонарик
        float sx = x + 14, sy = y - 26 - up * 6; if (sleep || sit > 1) sy += 3;
        line(sx, sy + 3, sx, g - up * 5, 1, 0x9A6B45); line(sx + 1, sy + 3, sx + 1, g - up * 5, 1, 0x6E4A30);
        float lit = .5f + .15f * s(t * 3) + up; glow(sx + .5f, sy, 9 + 6 * up, GOLD, lit * .55f); rect(sx - 2, sy - 3, 6, 6, 0x6E4A30); rect(sx - 1, sy - 2, 4, 4, sleep ? 0xC99A3C : GOLD); dot(sx, sy - 1, 0xFFFFFF); rect(sx - 1, sy - 4, 4, 1, 0x9A6B45);
        // плащ
        poly(CLOAK, x - 4, y - 17, x + 5, y - 17, x + 10, y - 4 - 0, x - 9, y - 4); poly(0x4453B8, x + 1, y - 17, x + 5, y - 17, x + 10, y - 4, x + 5, y - 4);
        line(x - 9, y - 4, x + 9, y - 4, 1, GOLD); rect(x - 1, y - 16, 2, 2, GOLD);
        // руки
        line(x + 5, y - 13, sx - 1, y - 14 - up * 6, 2.4f, CLOAK); oval(sx, y - 14 - up * 6, 1.6f, 1.6f, SKIN);
        if (tea) { float d = in(t % 3, .8f, 1.3f) * (1 - in(t % 3, 2, 2.5f)) * 3; line(x - 6, y - 13, x - 4, y - 11 - d, 2.4f, CLOAK); rect(x - 5, y - 13 - d, 5, 4, 0xF2EFE6); dot(x - 6, y - 12 - d, 0xF2EFE6); dot(x - 4 + s(t * 3), y - 16 - d, 0xFFFFFF, .5f); dot(x - 2 + s(t * 3 + 1), y - 18 - d, 0xFFFFFF, .3f); }
        else line(x - 6, y - 13, x - 9 - up * 4, y - 8 - up * 7, 2.4f, CLOAK);
        // голова: каре, лицо, чёлка
        oval(x, hy, 11, 9.5f, HAIR); rect(x - 11, hy, 4, 8, HAIR); rect(x + 7, hy, 4, 8, HAIR); rect(x - 11, hy + 7, 3, 2, HAIR2); rect(x + 8, hy + 7, 3, 2, HAIR2);
        oval(x, hy + 2, 8, 7, SKIN); poly(HAIR, x - 9, hy - 6, x + 9, hy - 6, x + 9, hy, x + 5, hy - 2, x + 2, hy + 1, x - 2, hy - 2, x - 6, hy + 1, x - 9, hy);
        boolean shut = sleep || t % 3.7f < .13f || tea && t % 3 > 1 && t % 3 < 2.2f;
        for (int k = -1; k < 2; k += 2) { float ex = x + k * 4; if (shut) { dot(ex - 1, hy + 4, 0x7A4030); dot(ex, hy + 5, 0x7A4030); dot(ex + 1, hy + 4, 0x7A4030); } else { rect(ex - 1, hy + 2, 3, 4, 0x3B2A4A); rect(ex - 1, hy + 4, 3, 2, 0x7A5AC8); dot(ex, hy + 2, 0xFFFFFF); } dot(ex + k * 2, hy + 6, 0xFF9E8A); dot(ex + k * 3, hy + 6, 0xFF9E8A); }
        if (cast) rect(x - 1, hy + 7, 2, 1, 0xB5483A); else dot(x, hy + 7, 0xB5483A);
        // шляпа со звездой, кончик качается
        float w = s(t * (walk ? 7 : 2)) * 1.2f, slip = sleep ? 2 : 0, ty = hy - 5 + slip; oval(x, ty, 15, 2.6f, HAT2); poly(HAT, x - 9, ty, x + 9, ty, x + 5, ty - 8, x + 9 + w, ty - 15, x + 1, ty - 13, x - 5, ty - 7); rect(x - 8, ty - 2, 17, 2, GOLD); spark(x + 1, ty - 7, GOLD, 1); dot(x + 9 + w, ty - 15, GOLD);
        if (sleep) zzz(x + 12, hy - 8, t, 0x9FB4FF);
        if (up > 0) for (int i = 0; i < 16; i++) { float u = (t * .55f + rnd(i)) % 1, an = rnd(i + 20) * 6.28f; spark(sx + s(an) * u * 34, sy + (float) Math.cos(an) * u * 16 + u * u * 24, i % 2 == 0 ? GOLD : 0x7CF5C4, up * (1 - u)); }
    }

    // ---------- кот ----------
    void cat(float t) {
        stars(12, 26, t); int F = 0xE8944A, F2 = 0xC26F30, L = 0xFFE3C2; float g = 57, br = s(t * 1.7) * .6f;
        oval(48, 57, 30, 4, 0x5B3E8C); oval(48, 55.5f, 28, 3, 0x7A56B8);
        boolean up = t > 12 && t < 27; float a = in(t, 11.5f, 13) * (1 - in(t, 26, 28));
        // светлячок
        float fx = 48 + 34 * s(t * .9), fy = 20 + 8 * s(t * 1.7) + a * 4, fa = in(t, 8, 10) * (1 - in(t, 25, 27)); glow(fx, fy, 8, 0xD8FF7A, fa * .6f); spark(fx, fy, 0xD8FF7A, fa);
        // хвост
        float px0 = 66, py0 = 52; for (int i = 0; i < 20; i++) { float u = i / 19f, q = s(t * 1.5 - u * 2.4) * 5 * u; oval(px0 + u * 13 - u * u * 3, py0 - u * (6 + 13 * a) + q * .6f, 2.2f, 2.2f, i % 6 > 3 ? F2 : F); }
        oval(51, 49 - a * 1.5f, 18, 7.5f + br + a, F); for (int i = 0; i < 3; i++) line(50 + i * 5, 42 - a * 2.4f - br + Math.abs(i - 1), 51 + i * 5, 46 - a * 2, 1.6f, F2); oval(50, 53, 13, 3, L);
        float hx = 33 + a * 2, hy = 47 - a * 13; if (a > .3f) oval(37, 47, 7, 8, F);
        float dir = cl(fa) * Math.max(-1, Math.min(1, (fx - hx) / 26)) * a; hx += dir * 1.5f;
        poly(F, hx - 9, hy - 3, hx - 8, hy - 13, hx - 2, hy - 7); poly(F, hx + 9, hy - 3, hx + 8, hy - 13, hx + 2, hy - 7); poly(0xFFB6A0, hx - 7, hy - 6, hx - 7, hy - 10, hx - 4, hy - 7); poly(0xFFB6A0, hx + 7, hy - 6, hx + 7, hy - 10, hx + 4, hy - 7);
        oval(hx, hy, 10, 8, F); oval(hx, hy + 3.5f, 5, 3.6f, L); for (int i = -1; i < 2; i++) line(hx + i * 3, hy - 7, hx + i * 3, hy - 5, 1, F2);
        for (int k = -1; k < 2; k += 2) { float ex = hx + k * 5; if (a > .5f && t % 4.1f > .14f) { oval(ex, hy, 2.2f, 2.4f, 0xE9FFB0); rect(ex + Math.round(dir * 1.2f), hy - 1, 1, 3, 0x1A2A18); } else { dot(ex - 1, hy, 0x5A2F14); dot(ex, hy + 1, 0x5A2F14); dot(ex + 1, hy, 0x5A2F14); }
            line(hx + k * 6, hy + 3, hx + k * 13, hy + 2, 1, 0xBFA78C); line(hx + k * 6, hy + 4, hx + k * 12, hy + 6, 1, 0xBFA78C); }
        dot(hx, hy + 2, 0xE0607A); dot(hx - 1, hy + 2, 0xE0607A); dot(hx, hy + 4, 0x5A2F14);
        float paw = up ? Math.max(0, s(t * 2.2)) * a : 0; if (a > .5f) { line(33, 50, 33 - 3 * paw + dir * 5 * paw, 56 - paw * 21, 4, F); oval(33 - 3 * paw + dir * 5 * paw, 56 - paw * 21, 2.6f, 2.2f, L); line(40, 50, 40, 55, 4, F); oval(40, 56, 2.6f, 1.8f, L); } else { oval(29, 55, 4, 2, L); oval(39, 55, 4, 2, L); }
        if (a < .1f) zzz(hx + 6, hy - 12, t, 0xC9B4FF);
    }

    // ---------- космос ----------
    void space(float t) {
        for (int i = 0; i < 60; i++) { float v = 1 + rnd(i + 200) * 5, x = W - (rnd(i) * W + t * v) % W; dot(x, rnd(i + 70) * H, i % 7 == 0 ? 0x9FC3FF : 0xFFFFFF, (.2f + v * .12f) * (.75f + .25f * s(t * 2 + i))); }
        float X = 26, Y = 34; glow(X, Y, 24, 0x6A5CFF, .35f); // планета с полосами и кольцом
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 260; i++) { double an = i * Math.PI / 130; boolean front = Math.sin(an) > 0; if (front == (pass == 0)) continue; for (int k = 0; k < 3; k++) { float rr = 20 + k * 1.6f; float x = X + rr * (float) Math.cos(an), y = Y + rr * .26f * (float) Math.sin(an) - (x - X) * .22f; dot(x, y, k == 1 ? 0xFFE0A8 : 0xC79A6B, .8f); } }
            if (pass == 0) for (int j = -13; j <= 13; j++) for (int i = -13; i <= 13; i++) if (i * i + j * j <= 169) { float b = s(j * .8 + s(i * .25 + t * .5) * .8 + 2) * .5f + .5f, l = cl(.35f + .75f * (float) (-i * .6 - j * .7 + 9) / 18f); int r = (int) ((150 + 70 * b) * l), gg = (int) ((110 + 60 * b) * l), bb = (int) ((200 + 40 * b) * l); dot(X + i, Y + j, Math.min(255, r) << 16 | Math.min(255, gg) << 8 | Math.min(255, bb)); }
        }
        // спутник летит по дуге и мигает
        float u = (t % 18) / 18, x = -10 + u * 116, y = 22 - 12 * s(u * Math.PI) + 4; rect(x - 3, y - 2, 6, 5, 0xD9DEE8); rect(x - 2, y - 1, 2, 3, 0xFFD166); line(x - 12, y + 1, x - 4, y, 1, 0x8894A8); line(x + 4, y, x + 12, y - 1, 1, 0x8894A8);
        for (int k = -1; k < 2; k += 2) for (int i = 0; i < 3; i++) rect(x + (k < 0 ? -12 : 5) + i * 3, y - 2, 2, 5, i % 2 == 0 ? 0x3F7BE0 : 0x5A96FF); line(x, y - 3, x + 1, y - 6, 1, 0xD9DEE8); if (t % 1.2f < .3f) { dot(x + 1, y - 7, 0xFF5F57); glow(x + 1, y - 7, 4, 0xFF5F57, .7f); }
        // комета
        float c = t % 11; if (c < 1.6f) { float k = c / 1.6f, cx = 92 - k * 60, cy = 4 + k * 40; for (int i = 0; i < 26; i++) dot(cx + i * .9f, cy - i * .6f, 0xBFE4FF, (1 - i / 26f) * s(k * Math.PI)); spark(cx, cy, 0xBFE4FF, s(k * Math.PI)); }
    }

    // ---------- аквариум ----------
    void fish(float t) {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { float k = y / (float) H, r = cl(s(x * .11 + y * .05 + t * .5) * s(x * .05 - t * .3) - .25f) * (1 - k) * .5f, b = 1 - .55f * k; if (y < 5) b *= y / 5f; px[y * W + x] = 0xFF000000 | (int) (10 * b + 60 * r) << 16 | (int) (62 * b + 110 * r) << 8 | (int) (104 * b + 110 * r); }
        for (int x = 0; x < W; x++) { int h = Math.round(56 - s(x * .09) * 1.6f); for (int y = h; y < H; y++) dot(x, y, rnd(x * 7 + y) > .75f ? 0xC9A56A : 0xE3C487); }
        int[] wx = {8, 13, 80, 86, 90}; for (int i = 0; i < 5; i++) { int n = 14 + (int) (rnd(i + 5) * 16); for (int k = 0; k < n; k++) { float q = s(t * 1.3 - k * .22 + i) * k * .16f; dot(wx[i] + q, 56 - k, 0x2FA36B); dot(wx[i] + q + 1, 56 - k, 0x24855A); if (k % 4 == 2) dot(wx[i] + q + (k % 8 == 2 ? 2 : -1), 56 - k, 0x4CC98A); } }
        oval(64, 56, 6, 3.5f, 0x8790A3); oval(62, 55, 3, 1.6f, 0xA5AEC2); oval(26, 57, 4, 2.5f, 0x6E7688);
        swim(t, 11, 30, 1.35f, 0xFF8A3D, 0xFFFFFF, 0); swim(t, 7.5f, 17, .9f, 0xFFD94D, 0x2A3A6A, 40); swim(t, -9, 41, 1, 0xB07CFF, 0x7CF5E4, 70); swim(t, -6, 24, .7f, 0xFF6F91, 0xFFC2D1, 15);
        for (int i = 0; i < 9; i++) { float u = (t * (.1f + rnd(i) * .07f) + rnd(i + 30)) % 1, bx = i < 5 ? 65 + rnd(i) * 3 : rnd(i + 11) * W; float x = bx + s(t * 2 + i) * 1.4f, y = 54 - u * 50; dot(x, y, 0xDDF6FF, .8f); if (i % 2 == 0) { dot(x + 1, y, 0xBFEAFF, .5f); dot(x, y + 1, 0xBFEAFF, .5f); dot(x + 1, y + 1, 0x8FD0F0, .5f); } }
    }
    void swim(float t, float v, float y, float z, int c, int c2, float off) {
        float L = W + 30, x = ((off + t * v) % L + L) % L - 15; int d = v > 0 ? 1 : -1; y += s(t * 1.1 + off) * 3; float w = s(t * 7 + off) * 2 * z;
        poly(c, x - d * 5 * z, y, x - d * 11 * z, y - 4 * z + w, x - d * 9 * z, y, x - d * 11 * z, y + 4 * z + w); poly(c, x - 3 * z, y - 3 * z, x + 2 * z, y - 3 * z, x - d * 2 * z, y - 7 * z);
        oval(x, y, 7 * z, 4.4f * z, c); for (int j = (int) (-4 * z); j <= 4 * z; j++) if (Math.abs(j) < 3.8f * z) { dot(x + d * z, y + j, c2); if (z > 1) { dot(x + d * z + 1, y + j, c2); dot(x - d * 4 * z, y + j * .7f, c2); } }
        dot(x + d * 4 * z, y - 1, 0xFFFFFF); dot(x + d * 4 * z + d, y - 1, 0x10131C);
    }

    // ---------- костёр ----------
    void fire(float t) {
        stars(26, 36, t); oval(80, 11, 6, 6, 0xF4EBCB); oval(83, 9, 5, 5, 0x05060A);
        for (int l = 0; l < 2; l++) for (int i = 0; i < 9; i++) { float x = i * 13 - 4 + l * 6, h = 14 + rnd(i + l * 20) * 12, b = 50 + l * 3; int c = l == 0 ? 0x10231F : 0x173229; if (l == 1 && x > 26 && x < 72) continue; for (int k = 0; k < 3; k++) poly(c, x - 6 + k, b - k * h / 4, x + 6 - k, b - k * h / 4, x, b - h * .55f - k * h / 4); }
        float fl = .85f + .1f * s(t * 9) + .05f * s(t * 17); for (int x = 0; x < W; x++) for (int y = 52; y < H; y++) { float q = cl(1 - Math.abs(x - 48) / 42f) * fl; dot(x, y, (int) (22 + 90 * q * q) << 16 | (int) (30 + 42 * q * q) << 8 | 24); }
        glow(48, 44, 32 * fl, 0xFF7A2E, .42f);
        line(38, 57, 58, 53, 3.6f, 0x6B4226); line(38, 53, 58, 57, 3.6f, 0x85532F); oval(58, 57, 1.8f, 1.8f, 0xC99A6B); oval(38, 57, 1.8f, 1.8f, 0xC99A6B);
        int[] C = {0xE8432A, 0xFF8A2B, 0xFFC93F, 0xFFF3B8};
        for (int k = 0; k < 4; k++) for (int y = 0; y < 30; y++) { float hh = (28 - k * 6) * (.88f + .12f * s(t * 8 + k)), u = y / hh; if (u > 1) break; float w = (10.5f - k * 2.4f) * (float) Math.sqrt(1 - u) * (.72f + .5f * s(u * 2.6 + .35)), o = s(t * 6.5 - y * .28 + k * .7) * u * 3.2f; for (float x = -w; x <= w; x++) dot(48 + x + o, 54 - y, C[k]); }
        for (int i = 0; i < 14; i++) { float u = (t * (.28f + rnd(i) * .25f) + rnd(i + 50)) % 1; dot(48 + (rnd(i + 8) - .5f) * 16 + s(t * 2 + i) * 6 * u, 40 - u * 40, i % 3 == 0 ? 0xFFE08A : 0xFF9A3D, (1 - u) * .95f); }
        // ёжик греется у огня
        float x = 20, y = 53, b = s(t * 2) * .4f; oval(x, y - b, 8, 6 + b, 0x5A4636); for (int i = 0; i < 9; i++) { double an = Math.PI * (.95 + i * .085); line(x + 6 * (float) Math.cos(an), y + 5 * (float) Math.sin(an), x + 10 * (float) Math.cos(an), y + 8.5f * (float) Math.sin(an) - b, 1, i % 2 == 0 ? 0x8A6E55 : 0x6E5542); }
        oval(x + 6, y + 1.5f, 5, 3.6f, 0xE0B98C); dot(x + 11, y + 1, 0x20140F); dot(x + 12, y + 1, 0x20140F); if (t % 5 > .2f) { dot(x + 7, y, 0x20140F); dot(x + 7, y + 1, 0x20140F); } else dot(x + 7, y + 1, 0x20140F); dot(x + 7, y + 3, 0xFF9E7A); rect(x - 3, 58, 3, 1, 0xC99A6B); rect(x + 4, 58, 3, 1, 0xC99A6B); oval(x + 2, y - 5, 1.6f, 1.6f, 0xE0B98C);
    }
}
