package io.github.astralefae.openisle;
/** Пружина: даёт плавное движение с лёгким перелётом. */
final class Spring {
    float x, v, t; final float k, z, eps;
    Spring(float start, float k, float z, float eps) { x = t = start; this.k = k; this.z = z; this.eps = eps; }
    boolean step(float dt) {
        if (x == t && v == 0) return false;
        int n = Math.max(1, (int) Math.ceil(dt / .004f)); float h = dt / n, c = 2 * z * (float) Math.sqrt(k);
        for (int i = 0; i < n; i++) { v += (-k * (x - t) - c * v) * h; x += v * h; }
        if (Math.abs(x - t) < eps && Math.abs(v) < eps * 20) { x = t; v = 0; return false; }
        return true;
    }
    void snap(float to) { x = t = to; v = 0; }
}
