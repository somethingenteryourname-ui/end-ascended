package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** Void-bloom trees with glowing crowns, and chorus fields. */
public final class Flora {
    private Flora() {}

    static void tree(Store s, double x, double y, double z, double h, int seed) {
        double a = rand(seed, 0, 0, 221) * Math.PI * 2;
        double lx = Math.cos(a) * h * 0.28, lz = Math.sin(a) * h * 0.28;
        double r = Math.max(1.2, h * 0.075);
        double[][] t = {{x, y - 3, z, r * 1.7}, {x + lx * 0.5, y + h * 0.3, z + lz * 0.5, r * 1.1}, {x - lx * 0.35, y + h * 0.65, z - lz * 0.35, r * 0.9}, {x + lx * 0.4, y + h, z + lz * 0.4, r * 0.6}};
        Shapes.tube(s, Shapes.curve(t), (px, py, pz) -> rand(px, py, pz, 222) < 0.05 ? B.CRYING : B.TRUNK);
        for (int i = 0; i < 4; i++) {
            double b = a + i * 1.57 + rand(seed, i, 1, 223);
            Shapes.limb(s, x, y + 1, z, r, x + Math.cos(b) * r * 4, y - 2, z + Math.sin(b) * r * 4, 0.6, (px, py, pz) -> B.TRUNK);
        }
        int n = 5 + (int) (h / 7);
        for (int i = 0; i < n; i++) {
            double b = a + i * 2 * Math.PI / n + rand(seed, i, 2, 223) * 0.7;
            double q = h * (0.30 + 0.22 * rand(seed, i, 3, 223));
            double ey = y + h * (0.86 + 0.32 * rand(seed, i, 4, 223));
            double ex = x + Math.cos(b) * q, ez = z + Math.sin(b) * q;
            Shapes.tube(s, Shapes.curve(new double[][]{{x - lx * 0.2, y + h * 0.7, z - lz * 0.2, r * 0.7}, {x + Math.cos(b) * q * 0.6, y + h * 0.80, z + Math.sin(b) * q * 0.6, r * 0.55}, {ex, ey, ez, 0.7}}), (px, py, pz) -> B.TRUNK);
            crown(s, ex, ey + 1, ez, h * 0.21, seed * 31 + i);
        }
        crown(s, x + lx * 0.4, y + h * 1.12, z + lz * 0.4, h * 0.27, seed * 31 + 77);
    }

    private static void crown(Store s, double x, double y, double z, double r, int seed) {
        int q = (int) Math.ceil(r + 1);
        for (int dx = -q; dx <= q; dx++) for (int dz = -q; dz <= q; dz++) for (int dy = -q; dy <= q; dy++) {
            int ix = (int) Math.round(x) + dx, iy = (int) Math.round(y) + dy, iz = (int) Math.round(z) + dz;
            double d = Math.sqrt(dx * dx + dz * dz + (dy > 0 ? 3.2 : 5.5) * dy * dy) / (r * (1 + 0.35 * n3(ix / 3.0, iy / 3.0, iz / 3.0, seed)));
            if (d > 1) continue;
            if (s.get(ix, iy, iz) == B.TRUNK) continue;
            double p = rand(ix, iy, iz, 224);
            s.set(ix, iy, iz, d < 0.62 && p < 0.10 ? B.FROG : p < 0.08 ? B.MGLASS : B.LEAVES);
        }
        // trailing vines of light
        for (int i = 0; i < r * 1.4; i++) {
            double a = rand(seed, i, 0, 225) * Math.PI * 2, d = r * (0.5 + 0.4 * rand(seed, i, 1, 225));
            int ix = (int) Math.round(x + Math.cos(a) * d), iz = (int) Math.round(z + Math.sin(a) * d);
            int iy = (int) Math.round(y);
            while (iy > y - r && s.solid(ix, iy, iz)) iy--;
            if (!s.solid(ix, iy + 1, iz)) continue;
            int n = 2 + (int) (r * 0.7 * rand(seed, i, 2, 225));
            for (int k = 0; k < n && !s.solid(ix, iy - k, iz); k++) s.set(ix, iy - k, iz, k == n - 1 ? B.LANTERN : B.CHAIN);
        }
    }

    static void scatter(Store s) {
        for (int gx = -8; gx <= 8; gx++) {
            for (int gz = -8; gz <= 8; gz++) {
                int cell = 40;
                int x = gx * cell + (int) (rand(gx, 1, gz, 231) * cell), z = gz * cell + (int) (rand(gx, 2, gz, 231) * cell);
                double r = Math.hypot(x, z);
                if (r < 124 || r > Terrain.edge(x, z) * 0.92 || Terrain.inCitadel(x - 14, z) || Terrain.inCitadel(x + 14, z) || (x > 60 && x < 165 && Math.abs(z) < 38)) continue;
                if (rand(gx, 3, gz, 231) > 0.62) continue;
                int top = Terrain.top(x, z);
                if (top < 0) continue;
                tree(s, x, top, z, 17 + 19 * rand(gx, 4, gz, 231), gx * 31 + gz);
            }
        }
        for (int i = 0; i < 1500; i++) {
            double a = rand(i, 1, 0, 232) * Math.PI * 2, r = 108 + 150 * Math.sqrt(rand(i, 2, 0, 232));
            int x = (int) (Math.cos(a) * r), z = (int) (Math.sin(a) * r);
            if (Terrain.inCitadel(x, z) || (x > 60 && x < 160 && Math.abs(z) < 30) || fbm2(x / 30.0, z / 30.0, 233, 2) < 0.02) continue;
            int top = Terrain.top(x, z);
            if (top < 0 || s.solid(x, top + 1, z)) continue;
            s.set(x, top, z, B.END_STONE);
            s.set(x, top + 1, z, i % 5 == 0 ? B.CLUSTER : B.CHORUS);
            if (i % 5 == 0) s.set(x, top, z, B.AMETHYST);
        }
    }
}
