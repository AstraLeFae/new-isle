package io.github.astralefae.openisle;

/** Размеры и место острова на любом экране. Без Android, чтобы проверять на компьютере (test/GeoTest.java). Всё в пикселях. */
final class Geo {
    static final int W0 = 122, IW0 = 92, H0 = 34; // значения по умолчанию: их можно ужать под экран, выбор человека не трогаем
    float cam, cy, ch, idleW, cwBase, expW, x; int cell; String kind;

    /** Верхний вырез: cl, cr, cb (cb = 0, если его нет); sb: высота строки состояния; w, iw, h в dp; x, y в половинах dp. */
    static Geo of(int W, int H, float d, int cl, int cr, int cb, int sb, int w, int iw, int h, int x, int y) {
        Geo g = new Geo(); float cw = cr - cl, mid = (cl + cr) / 2f;
        boolean has = cb > 0 && cw > 0, central = has && Math.abs(mid - W / 2f) <= .12f * W, wide = central && cw > 72 * d;
        g.kind = !has ? "нет" : !central ? "сбоку" : wide ? "чёлка" : "центр";
        float dia = Math.min(cw, cb); // отверстие круглое, вырез считается от края экрана
        g.cy = central && !wide ? (sb > 0 ? Math.min(cb - dia / 2, sb / 2f) : cb - dia / 2) : // вырез бывает с запасом снизу, строка состояния точнее
            sb > 0 ? sb / 2f : 22 * d;
        g.ch = h * d; if (h == H0) g.ch = Math.max(24 * d, Math.min(g.ch, 2 * g.cy - 2 * d));
        if (central && !wide) g.ch = Math.max(g.ch, Math.min(dia + 6 * d, 40 * d)); // система часто сообщает вырез с запасом
        if (wide) { g.ch = Math.max(g.ch, cb + 4 * d); g.cy = g.ch / 2; } // продолжает чёлку от самого края
        g.cam = central ? cw : 8 * d; // камера сбоку: остров стоит посередине, разрыв под неё не нужен
        float ww = Math.min(140, w) * d; if (w == W0) ww = Math.max(Math.min(ww, .34f * W), g.cam + 2 * (g.ch * .32f + (wide ? 31 : 35) * d)); // справа от камеры должны влезать «100%» и «12:34»
        g.cwBase = Math.max(ww, g.cam + 2 * g.ch);
        g.idleW = Math.min(g.cwBase, Math.max(iw * d, central ? g.cam + (wide ? 16 : 10) * d : 0));
        g.x = (central ? mid - W / 2f : 0) + x * d / 2; float room = Math.max(0, W / 2f - g.cwBase / 2 - 4 * d - g.ch); g.x = Math.max(-room, Math.min(room, g.x)); g.cy += y * d / 2;
        float c = W / 2f + g.x; g.expW = Math.min(Math.min(Math.min(W, H) - 8 * d, 420 * d), 2 * Math.min(c, W - c) - 8 * d);
        g.cell = Math.max(1, Math.min(Math.round(d * 1.42f), (int) (.6f * W / Scene.W)));
        return g;
    }
    float top() { return Math.max(0, cy - ch / 2); }
}
