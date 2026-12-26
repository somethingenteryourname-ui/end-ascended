package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** The hall under the arena: the ten obsidian pillars run through it, and the crystal heart hangs in the middle. */
public final class Heart {
    private Heart() {}

    static final double CY = 30, RX = 59, RY = 17;

    /** True where the rock is hollowed out. */
    public static boolean open(int x, int y, int z) {
        if (y < 11 || y > 60 || x < -64 || x > 100 || z < -64 || z > 64) return false;
        double r = Math.sqrt((double) x * x + (double) z * z);
        if (r < 64) {
            double w = 1 + 0.10 * n3(x / 9.0, y / 7.0, z / 9.0, 101);
            double k = (r / RX) * (r / RX) + ((y - CY) / RY) * ((y - CY) / RY);
            if (k < w && y > floor(x, z)) return true;
        }
        return tunnel(x, y, z);
    }

    static double floor(int x, int z) {
        return 17 + 1.6 * n2(x / 10.0, z / 10.0, 102);
    }

    /** Two stairways from the arrival canyon down into the hall. */
    static boolean tunnel(int x, int y, int z) {
        int az = Math.abs(z);
        if (x < 48 || x > 93 || az < 14 || az > 22) return false;
        double f = stairY(x);
        double half = 3.4;
        double dz = Math.abs(az - 18);
        double h = y - f;
        return h > 0 && dz <= half && h <= 5.5 - 0.35 * dz * dz + 1.5;
    }

    static double stairY(int x) {
        return Math.max(19, Math.min(48, 48 - (88 - x) * 1.0));
    }

    static void build(Store s) {
        // stairs and lights in the tunnels, and openings into the canyon
        for (int side = -1; side <= 1; side += 2) {
            for (int x = 50; x <= 97; x++) {
                int f = (int) stairY(x);
                for (int k = -3; k <= 3; k++) {
                    int z = side * (18 + k);
                    boolean step = x <= 88 && x > 59;
                    if (x > 93) continue;
                    s.set(x, f, z, step ? B.BRICK_STAIR_E : Math.abs(k) == 3 ? B.OBSIDIAN : B.BRICK);
                    s.set(x, f - 1, z, B.BRICK);
                    if (Math.abs(k) == 3 && x % 6 == 0) {
                        s.set(x, f, z, B.CRYING);
                    }
                }
                if (x % 6 == 3 && x < 92) {
                    s.set(x, f + 5, side * 18, B.LANTERN);
                    s.set(x, f + 6, side * 18, B.CHAIN);
                }
            }
            // doorway from the canyon floor
            for (int x = 88; x <= 94; x++) {
                for (int z = 10; z <= 22; z++) {
                    for (int y = 49; y <= 54; y++) {
                        boolean arch = Math.abs(x - 91) == 3 || y == 54;
                        if (z <= 13 && arch) s.set(x, y, side * z, y == 54 && Math.abs(x - 91) < 2 ? B.FROG : B.DTILE);
                        else if (!arch) s.set(x, y, side * z, B.AIR);
                    }
                    s.set(x, 48, side * z, B.BRICK);
                }
            }
        }
        // the heart: a cut gem, glowing core, purple shell
        for (int y = -13; y <= 13; y++) {
            double half = 10.5 * (1 - Math.pow(Math.abs(y) / 13.5, 1.15));
            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    double q = Math.max(Math.abs(x), Math.abs(z)) * 0.62 + (Math.abs(x) + Math.abs(z)) * 0.38;
                    if (q > half) continue;
                    B b = q > half - 1.2 ? ((x + y + z) % 5 == 0 ? B.AMETHYST : (y > 0 ? B.MGLASS : B.PGLASS)) : q > half - 2.6 ? B.MGLASS : B.FROG;
                    s.set(x, 32 + y, z, b);
                }
            }
        }
        // chains from the roof
        for (int[] p : new int[][]{{6, 6}, {-6, 6}, {6, -6}, {-6, -6}}) {
            for (int y = 36; y < 50; y++) s.set(p[0], y, p[1], B.CHAIN);
        }
        // three orbiting rings
        Shapes.ring(s, 0, 32, 0, 17, 0.9, new double[]{0.25, 1, 0.1}, (x, y, z) -> rand(x, y, z, 5) < 0.3 ? B.CRYING : B.OBSIDIAN, null);
        Shapes.ring(s, 0, 32, 0, 21, 0.8, new double[]{-0.35, 1, -0.2}, (x, y, z) -> rand(x, y, z, 5) < 0.25 ? B.FROG : B.PURPUR, null);
        // pool of light under it
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                double r = Math.hypot(x, z);
                if (r > 16) continue;
                for (int y = 13; y <= 20; y++) s.set(x, y, z, y > 17 ? B.AIR : r > 14.5 ? B.BRICK : y == 17 ? B.PGLASS : y == 16 ? (r < 5 || (int) r % 4 == 0 ? B.FROG : B.OBSIDIAN) : B.OBSIDIAN);
                if (r > 14.5) s.set(x, 18, z, B.BRICK_SLAB);
            }
        }
        // crystals all over floor and roof
        for (int i = 0; i < 150; i++) {
            double a = rand(i, 1, 0, 111) * Math.PI * 2, r = 20 + 36 * Math.sqrt(rand(i, 2, 0, 111));
            int x = (int) Math.round(r * Math.cos(a)), z = (int) Math.round(r * Math.sin(a));
            if (x > 40 && Math.abs(Math.abs(z) - 18) < 7) continue;
            boolean roof = rand(i, 3, 0, 111) < 0.5;
            double k = 1 - (r / RX) * (r / RX);
            if (k < 0.04) continue;
            double yy = roof ? CY + RY * Math.sqrt(k) : Math.max(floor(x, z), CY - RY * Math.sqrt(k));
            double len = 3 + 8 * rand(i, 4, 0, 111) * Math.sqrt(k);
            double tx = (rand(i, 5, 0, 111) - 0.5) * 0.9, tz = (rand(i, 6, 0, 111) - 0.5) * 0.9;
            Crystals.shard(s, x, yy, z, tx, roof ? -1 : 1, tz, len, 0.8 + len * 0.11, i % 3);
        }
    }
}
