package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** The shape and ground cover of the main island: a pure function of the position. */
public final class Terrain {
    private Terrain() {}

    /** Nothing of the design reaches further out than this. */
    public static final int REACH = 400;
    /** Top solid layer of the fight arena. The vanilla dragon fight expects ground around here. */
    public static final int ARENA = 62;
    /** Ground level of the citadel terrace. */
    public static final int TERRACE = 78;

    public static double edge(double x, double z) {
        double r = Math.sqrt(x * x + z * z) + 1e-6;
        double cx = x / r, cz = z / r;
        double e = 236 + 46 * fbm2(cx * 1.7 + 5, cz * 1.7 - 3, 11, 2) + 16 * fbm2(cx * 6, cz * 6, 12, 2);
        // ragged coast
        return e + 9 * fbm2(x / 22, z / 22, 13, 2);
    }

    /** Vertical open canyon the player arrives in (the game always drops you at 100, 49, 0). */
    public static double riftHalfWidth(double x) {
        if (x < 62 || x > 146) return 0;
        double w = 8.5 + 6.5 * smooth(80, 100, x) - 9 * smooth(118, 146, x);
        return w;
    }

    public static double riftFloor(double x) {
        return x >= 91 ? 48 : 48 + Math.floor((92 - x) / 2);
    }

    /** Highest solid block of the ground, or -1 where there is only void. */
    public static int top(int x, int z) {
        double r = Math.sqrt((double) x * x + (double) z * z);
        if (r > 330) return -1;
        double e = edge(x, z);
        double n = r / e;
        if (n >= 1) return -1;
        double h = heightNoRift(x, z, r, n);
        return (int) Math.floor(h);
    }

    private static double heightNoRift(int x, int z, double r, double n) {
        double h = ARENA;
        h += 3.5 * smooth(74, 92, r);
        double rim = smooth(106, 158, r);
        if (rim > 0) {
            double ang = Math.abs(z) / (r + 1e-6);                 // 1 toward north and south, 0 along the approach
            double big = 0.35 + 0.9 * smooth(0.25, 0.85, ang);
            double m = ridged(x / 105.0 + 3.1, z / 105.0 - 1.7, 21, 3);
            double hill = 6 + 54 * big * m * m + 9 * fbm2(x / 34.0, z / 34.0, 22, 3);
            // mesa steps with sheer sides
            double step = 11;
            double q = Math.floor(hill / step) * step + step * smooth(0.55, 0.95, hill / step - Math.floor(hill / step));
            hill = lerp(0.65, hill, q);
            double shore = 1 - smooth(0.80, 1.0, n);
            h += rim * (hill * (0.25 + 0.75 * shore)) - 7 * smooth(0.86, 1.0, n);
        }
        // the citadel terrace in the west
        double tx = Math.max(0, Math.max(-206 - x, x + 114)), tz = Math.max(0, Math.abs(z) - 80);
        double td = Math.sqrt(tx * tx + tz * tz);
        double k = 1 - smooth(0, 26, td + 5 * n2(x / 13.0, z / 13.0, 24));
        if (n < 0.985) h = lerp(k, h, TERRACE + 0.5);
        // grand approach from the arena to the terrace
        if (x < -72 && x > -118 && Math.abs(z) < 24) {
            double ramp = ARENA + 0.5 + Math.max(0, Math.min(TERRACE - ARENA, (-98.0 - x) * 1.0));
            if (x > -100) ramp = ARENA + 0.5 + 3 * smooth(-74, -88, x);
            double kk = 1 - smooth(12, 23, Math.abs(z));
            h = lerp(kk, h, Math.max(ramp, ARENA + 0.5));
        }
        if (r <= 74) h = ARENA;
        return h;
    }

    /** Lowest solid block under the island. */
    public static double bottom(int x, int z, double n) {
        double body = Math.pow(Math.max(0, 1 - n * n), 0.75);
        double depth = 7 + 44 * body + 7 * fbm2(x / 28.0, z / 28.0, 31, 3) * (0.4 + body);
        depth += cones(x, z, 19, 32) * (9 + 20 * (1 - body)) + cones(x, z, 9, 33) * 7;
        return Math.max(3 + 2 * n2(x / 7.0, z / 7.0, 35), ARENA + 2 - depth);
    }

    /** 0..1, hanging spikes: one random cone per cell. */
    private static double cones(int x, int z, int cell, int seed) {
        int gx = Math.floorDiv(x, cell), gz = Math.floorDiv(z, cell);
        double best = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                double px = (gx + i + rand(gx + i, 1, gz + j, seed)) * cell, pz = (gz + j + rand(gx + i, 2, gz + j, seed)) * cell;
                double size = 0.3 + 0.7 * rand(gx + i, 3, gz + j, seed);
                double d = Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz)) / (cell * 0.62 * size);
                if (d < 1) best = Math.max(best, (1 - d) * size);
            }
        }
        return best;
    }

    /** Fills one chunk's ground. out index: y*256 + z*16 + x. */
    public static void fill(int cx, int cz, byte[] out) {
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = (cx << 4) + dx, z = (cz << 4) + dz;
                column(x, z, out, (dz << 4) | dx);
            }
        }
    }

    private static void column(int x, int z, byte[] out, int idx) {
        double r = Math.sqrt((double) x * x + (double) z * z);
        if (r > 330) return;
        double e = edge(x, z);
        double n = r / e;
        if (n >= 1) return;
        int top = (int) Math.floor(heightNoRift(x, z, r, n));
        double bot = bottom(x, z, n);
        int b0 = (int) Math.ceil(bot);
        double rift = riftHalfWidth(x);
        double wob = 2.2 * n2(x / 6.0, z / 6.0, 41);
        double crackA = Math.abs(fbm2(x / 46.0, z / 46.0, 51, 2));
        boolean crack = r > 82 && n < 0.95 && crackA < 0.012 + 0.006 * n2(x / 9.0, z / 9.0, 52);
        boolean crackLip = r > 82 && n < 0.96 && crackA < 0.034;
        double cover = fbm2(x / 40.0 + 9, z / 40.0, 53, 3);
        for (int y = b0; y <= top; y++) {
            // the arrival canyon
            if (rift > 0) {
                double f = riftFloor(x);
                double half = x < 76 ? rift : rift + wob * smooth(76, 86, x) + Math.max(0, y - 58) * 0.22;
                if (y > f && Math.abs(z) < half) continue;
            }
            if (Heart.open(x, y, z)) continue;
            // a few arches and overhang bites in the cliffs
            if (r > 112 && y > 64 && y < top - 4) {
                double c = n3(x / 17.0, y / 13.0, z / 17.0, 61);
                if (c > 0.47 && !inCitadel(x, z)) continue;
            }
            out[(y << 8) | idx] = (byte) material(x, y, z, r, n, top, bot, crack, crackLip, cover).ordinal();
        }
    }

    public static boolean inCitadel(int x, int z) {
        return x > -212 && x < -96 && Math.abs(z) < 86;
    }

    private static B material(int x, int y, int z, double r, double n, int top, double bot, boolean crack, boolean lip, double cover) {
        int d = top - y;
        if (crack && !inCitadel(x, z)) {
            if (d == 0) return B.MGLASS;
            if (d == 1) return B.PGLASS;
            if (d == 2) return B.FROG;
            if (d == 3) return B.CRYING;
        }
        if (lip && d <= 1 && !inCitadel(x, z)) return rand(x, y, z, 5) < 0.55 ? B.OBSIDIAN : B.CRYING;
        double jit = rand(x, y, z, 71) * 2.6 + 9 * n3(x / 19.0, y / 19.0, z / 19.0, 72);
        double up = y - bot + jit;                  // height above the underside
        double lvl = y + jit;
        // the underside fades from pale stone through purple into black glass, with glowing tips
        if (d > 3) {
            if (lvl < 60 && (y - bot) < 2.2 && rand(x, y, z, 73) < 0.05) return B.CRYING;
            if (lvl < 60) {
                double g = Math.min(lvl - 4, up * 1.8 + (lvl - 20) * 0.5);
                if (g < 8) return B.OBSIDIAN;
                if (g < 15) return B.PURPLE;
                if (g < 23) return B.AMETHYST;
                if (g < 32) return B.PURPUR;
            }
            // strata bands in the cliffs
            double band = y + 3 * n2(x / 30.0, z / 30.0, 75);
            int bi = Math.floorMod((int) Math.floor(band), 17);
            if (top > 70 && bi == 4) return B.PURPUR;
            if (top > 70 && (bi == 5 || bi == 11)) return bi == 5 ? B.AMETHYST : B.PURPUR;
            return B.END_STONE;
        }
        if (r <= 74) return arena(x, z, r, d);
        if (d == 0 && !inCitadel(x, z)) {
            double j = 0.10 * (rand(x, 0, z, 76) - 0.5);
            if (cover + j > 0.20) return rand(x, 1, z, 77) < 0.92 ? B.SCULK : B.AMETHYST;
            if (cover + j < -0.27) return B.PURPUR;
            if (cover + j < -0.23) return B.AMETHYST;
        }
        return B.END_STONE;
    }

    private static final double[][] STAR = new double[10][2];

    static {
        for (int i = 0; i < 10; i++) {
            double a = 2 * (-Math.PI + Math.PI / 10 * i);
            STAR[i][0] = 42 * Math.cos(a);
            STAR[i][1] = 42 * Math.sin(a);
        }
    }

    /** A giant summoning circle under the ten crystal pillars. */
    private static B arena(int x, int z, double r, int d) {
        if (d > 1) return B.END_STONE;
        boolean topLayer = d == 0;
        double glow = 9;
        for (double ring : new double[]{13, 28, 58, 69}) {
            double q = Math.abs(r - ring);
            if (q < 0.6) return topLayer ? B.PGLASS : B.FROG;
            if (q < 1.7) return B.OBSIDIAN;
        }
        for (int i = 0; i < 10; i++) {
            double s = Math.hypot(x - STAR[i][0], z - STAR[i][1]);
            if (s < 8.4 && s > 7.4) return topLayer ? B.PGLASS : B.FROG;
            if (s <= 7.4) return B.OBSIDIAN;
            if (s < 9.4) return B.OBSIDIAN;
        }
        if (r > 13 && r < 58) {
            for (int i = 0; i < 10; i++) {
                double[] a = STAR[i], b = STAR[(i + 3) % 10];
                double q = seg(x, z, a[0], a[1], b[0], b[1]);
                glow = Math.min(glow, q);
            }
            if (glow < 0.55) return topLayer ? B.AMETHYST : B.OBSIDIAN;
            if (glow < 1.5) return B.OBSIDIAN;
        }
        if (r > 59.5 && r < 67.4) {                  // band of runes
            double a = Math.atan2(z, x) * 40 / Math.PI;
            int cell = (int) Math.floor(a);
            int u = (int) Math.floor((a - cell) * 7), v = (int) Math.floor(r - 60.4);
            if (u >= 1 && u <= 5 && v >= 0 && v <= 5) {
                int uu = u > 3 ? 6 - u : u;            // mirrored, so it reads like writing
                if (rand(cell, uu, v, 91) < 0.48) return topLayer ? B.CRYING : B.OBSIDIAN;
            }
            return B.BLACKSTONE;
        }
        if (r < 11.4) return ((x ^ z) & 1) == 0 || r > 10 ? B.PURPUR : B.OBSIDIAN;
        double p = rand(x, 2, z, 92);
        double wear = fbm2(x / 12.0, z / 12.0, 93, 2);
        if (wear > 0.05) return p < 0.8 ? B.BRICK : B.END_STONE;
        return p < 0.12 ? B.BRICK : B.END_STONE;
    }

    static double seg(double px, double pz, double ax, double az, double bx, double bz) {
        double vx = bx - ax, vz = bz - az;
        double t = ((px - ax) * vx + (pz - az) * vz) / (vx * vx + vz * vz);
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(px - ax - t * vx, pz - az - t * vz);
    }
}
