package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** What hangs in the air: the broken ring around the island, floating islets and shards. */
public final class Sky {
    private Sky() {}

    static final double R = 206, RING_Y = 170, TILT = 56;

    static double ringY(double a) {
        return RING_Y - TILT * Math.cos(a);
    }

    /** 1 = whole ring, 0 = gone. */
    private static double whole(double a) {
        double q = Citadel.wrap(a);
        double g = 1;
        double[][] gaps = {{0.42, 0.17}, {-0.55, 0.23}, {1.28, 0.10}, {-1.75, 0.15}, {2.25, 0.07}};
        for (double[] p : gaps) {
            double d = Math.abs(Citadel.wrap(q - p[0]));
            g = Math.min(g, (d - p[1]) / 0.05);
        }
        return g;
    }

    static void ring(Store s) {
        int steps = (int) (R * 2 * Math.PI * 2.1);
        for (int i = 0; i < steps; i++) {
            double a = i * 2 * Math.PI / steps;
            double g = whole(a);
            double c = Math.cos(a), d = Math.sin(a);
            double cy = ringY(a);
            double arc = a * R;
            int block = (int) Math.floor(arc / 9);
            double in = arc - block * 9.0;
            for (double w = -6; w <= 6; w += 0.5) {
                for (int h = -5; h <= 5; h++) {
                    double ah = Math.abs(h), aw = Math.abs(w);
                    if (aw > 6 - Math.max(0, ah - 3)) continue;
                    boolean skin = ah >= 4 || aw > 4.6 - Math.max(0, ah - 3);
                    if (!skin) continue;                            // hollow, saves a lot of blocks
                    double x = c * (R + w), z = d * (R + w), y = cy + h - (w * TILT / R) * -c * -1;
                    int ix = (int) Math.round(x), iy = (int) Math.round(y), iz = (int) Math.round(z);
                    if (g < 1) {
                        double crumble = 0.5 + 0.8 * n3(ix / 4.5, iy / 4.5, iz / 4.5, 181);
                        if (g < crumble) {
                            // pieces that broke off hang near the gap
                            if (g > -1.4 && n3(ix / 7.0, iy / 7.0, iz / 7.0, 182) > 0.36) {
                                int push = (int) (5 + 9 * n3(ix / 30.0, 0.5, iz / 30.0, 183));
                                s.set(ix, iy + push, iz, rand(ix, iy, iz, 184) < 0.2 ? B.CRYING : B.OBSIDIAN);
                            }
                            continue;
                        }
                    }
                    B b;
                    if (aw >= 5 - Math.max(0, ah - 3) && ah <= 3) {        // inner and outer face: runes
                        int u = (int) in, v = h + 3;
                        int uu = u > 4 ? 8 - u : u;
                        boolean rune = uu >= 1 && v >= 1 && v <= 5 && rand(block, uu, v, 185) < 0.5;
                        b = ah == 3 ? B.OBSIDIAN : rune ? B.FROG : B.DTILE;
                        if (rune && w > 0) b = B.CRYING;
                    } else if (ah >= 4) {
                        b = aw < 1 ? (h < 0 ? B.FROG : B.CRYING) : aw < 2 ? B.OBSIDIAN : in < 1 ? B.OBSIDIAN : ((int) (aw + in) & 3) == 0 ? B.PURPUR : B.BRICK;
                    } else b = B.OBSIDIAN;
                    s.set(ix, iy, iz, b);
                }
            }
        }
        // spires and hanging lights every few degrees
        for (int i = 0; i < 48; i++) {
            double a = i * 2 * Math.PI / 48;
            if (whole(a) < 1.6) continue;
            double x = Math.cos(a) * R, z = Math.sin(a) * R, y = ringY(a);
            double ox = Math.cos(a), oz = Math.sin(a);
            if (i % 4 == 0) {
                Shapes.limb(s, x + ox * 5, y, z + oz * 5, 2.6, x + ox * 20, Math.min(250, y + 9), z + oz * 20, 0.6, (px, py, pz) -> rand(px, py, pz, 186) < 0.15 ? B.CRYING : B.OBSIDIAN);
                Crystals.shard(s, x, y + 4, z, ox * 0.2, 1, oz * 0.2, Math.min(17, 252 - y - 4), 2.4, i % 8 == 0 ? 0 : 1);
            } else {
                int n = 5 + (int) (13 * rand(i, 0, 0, 187));
                int ix = (int) Math.round(x), iz = (int) Math.round(z), iy = (int) Math.round(y) - 6;
                for (int q = 0; q < n; q++) if (!s.solid(ix, iy - q, iz)) s.set(ix, iy - q, iz, B.CHAIN);
                s.set(ix, iy - n, iz, B.OBSIDIAN);
                s.set(ix, iy - n - 1, iz, B.FROG);
                s.set(ix, iy - n - 2, iz, B.CLUSTER_DOWN);
            }
        }
    }

    static void islets(Store s) {
        int made = 0;
        for (int i = 0; i < 90 && made < 30; i++) {
            double a = i * 2.399963;
            double r = 268 + 105 * rand(i, 1, 0, 191);
            double size = 7 + 19 * Math.pow(rand(i, 2, 0, 191), 1.6);
            int x = (int) (Math.cos(a) * r), z = (int) (Math.sin(a) * r);
            if (r - size * 1.3 - 14 < Terrain.edge(x, z)) continue;
            int y = 52 + (int) (74 * rand(i, 3, 0, 191));
            islet(s, x, y, z, size, i);
            made++;
        }
        // small ones drifting over the outer hills
        for (int i = 0; i < 26; i++) {
            double a = i * 2.399963 + 0.7;
            double r = 124 + 100 * rand(i, 4, 0, 191);
            int x = (int) (Math.cos(a) * r), z = (int) (Math.sin(a) * r);
            if (Terrain.inCitadel(x - 6, z) || (x < -90 && Math.abs(z) < 135) || (x > 60 && Math.abs(z) < 40)) continue;
            islet(s, x, 128 + (int) (40 * rand(i, 5, 0, 191)), z, 4 + 5 * rand(i, 6, 0, 191), 200 + i);
        }
    }

    private static void islet(Store s, int cx, int cy, int cz, double size, int seed) {
        int q = (int) Math.ceil(size * 1.3);
        double depth = size * (1.0 + 0.6 * rand(seed, 1, 0, 192));
        for (int dx = -q; dx <= q; dx++) {
            for (int dz = -q; dz <= q; dz++) {
                double r = Math.hypot(dx, dz);
                double n = r / (size * (1 + 0.32 * n3((cx + dx) / 11.0, seed, (cz + dz) / 11.0, 193)));
                if (n >= 1) continue;
                int up = (int) Math.round(size * 0.13 * (1 - n) + 1.4 * n3((cx + dx) / 6.0, seed, (cz + dz) / 6.0, 194));
                double down = depth * Math.pow(1 - n, 0.85) * (0.75 + 0.5 * Math.abs(n3((cx + dx) / 4.5, seed, (cz + dz) / 4.5, 195))) + 1;
                for (int y = -(int) down; y <= up; y++) {
                    int d = up - y;
                    double f = (down + y) / (down + 1) + 0.12 * (rand(cx + dx, y, cz + dz, 196) - 0.5);
                    B b = d == 0 ? (seed % 3 == 0 ? B.SCULK : B.END_STONE) : f > 0.62 ? B.END_STONE : f > 0.42 ? B.PURPUR : f > 0.2 ? B.AMETHYST : rand(cx + dx, y, cz + dz, 197) < 0.12 ? B.CRYING : B.OBSIDIAN;
                    s.set(cx + dx, cy + y, cz + dz, b);
                }
            }
        }
        int top = cy + (int) Math.round(size * 0.13);
        int kind = seed % 4;
        if (size > 13 && kind == 0) Flora.tree(s, cx, top, cz, size * 0.75, seed);
        else if (kind == 1 || kind == 0) Crystals.cluster(s, cx, top, cz, size * 1.05, seed, false);
        else if (kind == 2 && size > 11) ruin(s, cx, top, cz, seed);
        else for (int i = 0; i < 5; i++) {
                int x = cx + (int) ((rand(seed, i, 5, 198) - 0.5) * size), z = cz + (int) ((rand(seed, i, 6, 198) - 0.5) * size);
                for (int y = top + 4; y > top - 5; y--) if (s.get(x, y, z) == B.END_STONE) {
                    s.set(x, y + 1, z, B.CHORUS);
                    break;
                }
            }
        Crystals.shard(s, cx, cy - depth * 0.55, cz, 0.1, -1, 0.05, size * 0.75, Math.max(1.2, size * 0.1), seed % 3);
    }

    private static void ruin(Store s, int cx, int cy, int cz, int seed) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = cx + (int) Math.round(7 * Math.cos(a)), z = cz + (int) Math.round(7 * Math.sin(a));
            int h = 3 + (int) (9 * rand(seed, i, 0, 199));
            for (int y = cy - 3; y <= cy + h; y++) s.set(x, y, z, y == cy + h && h > 9 ? B.FROG : B.PILLAR);
        }
        Shapes.ring(s, cx, cy + 11, cz, 7, 0.9, new double[]{0, 1, 0}, (x, y, z) -> B.BRICK, a -> rand((int) (a * 4), seed, 0, 200) < 0.6);
        s.set(cx, cy + 1, cz, B.CHEST_E);
        s.set(cx, cy, cz, B.CRYING);
    }

    /** Colossal curved claws closing over the island from its rim. */
    static void claws(Store s) {
        for (int i = 0; i < 18; i++) {
            double a = (i + 0.5) * 2 * Math.PI / 18;
            double c = Math.cos(a), d = Math.sin(a);
            if (Math.abs(d) < (c < 0 ? 0.72 : 0.42)) continue;                       // keep the approach and the citadel clear
            double e = Terrain.edge(c * 230, d * 230) * 0.90;
            double h = 62 + 34 * rand(i, 0, 0, 201);
            double side = (rand(i, 1, 0, 201) - 0.5) * 16;
            double y = Terrain.top((int) (c * e), (int) (d * e));
            if (y < 0) continue;
            double[][] p = {{c * e, y - 8, d * e, 9}, {c * (e + 13), y + h * 0.35, d * (e + 13), 7}, {c * (e + 6) - d * side * 0.6, y + h * 0.72, d * (e + 6) + c * side * 0.6, 4.6}, {c * (e - 18) - d * side, y + h, d * (e - 18) + c * side, 0.7}};
            double top = y + h;
            Shapes.tube(s, Shapes.curve(p), (px, py, pz) -> {
                double t = (py - top + 26) / 26 + 0.35 * (rand(px, py, pz, 202) - 0.5);
                if (t > 0.72) return B.MGLASS;
                if (t > 0.30) return B.AMETHYST;
                double v = Math.abs(n3(px / 10.0, py / 16.0, pz / 10.0, 203));
                return v < 0.03 ? B.CRYING : n3(px / 6.0, py / 4.0, pz / 6.0, 204) > 0.2 ? B.BLACKSTONE : B.OBSIDIAN;
            });
        }
    }

    /** Light pouring over the edge of the island into the void. */
    static void voidfalls(Store s) {
        for (int i = 0; i < 26; i++) {
            double a = i * 2 * Math.PI / 26 + 0.2 * rand(i, 0, 0, 211);
            double c = Math.cos(a), d = Math.sin(a);
            double r = Terrain.edge(c * 240, d * 240);
            for (int q = 0; q < 6; q++) r = Terrain.edge(c * r, d * r);
            int wide = 3 + (int) (6 * rand(i, 1, 0, 211));
            for (int w = -wide; w <= wide; w++) {
                double x = c * r - d * w, z = d * r + c * w;
                for (int back = 5; back > -3; back--) {
                    int ix = (int) Math.round(x - c * back), iz = (int) Math.round(z - d * back);
                    int t = Terrain.top(ix, iz);
                    int nx = (int) Math.round(x - c * (back - 1)), nz = (int) Math.round(z - d * (back - 1));
                    if (t < 0) break;
                    s.set(ix, t, iz, B.PGLASS);
                    s.set(ix, t - 1, iz, B.FROG);
                    if (Terrain.top(nx, nz) < 0) {
                        int len = (int) (26 + 24 * n2(w / 2.5 + i * 9, 0.5, 212) + 14 * rand(i, 2, 0, 211) - Math.abs(w) * 1.5);
                        for (int k = 0; k < len; k++) {
                            double fade = k / (double) len;
                            if (rand(w, k, i, 213) < fade * fade * 0.8) continue;
                            int out = k < 2 ? 0 : 0;
                            s.set(nx + out, t - k, nz, fade < 0.18 && w % 3 == 0 ? B.FROG : Math.floorMod(w * 5 + k / 5, 7) < 3 ? B.MGLASS : B.PGLASS);
                        }
                        break;
                    }
                }
            }
        }
    }
}
