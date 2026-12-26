package dev.endascended.design;

import static dev.endascended.design.Noise.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The endless outer islands. The world seed picks where they are, how big they
 * are and which of the five kinds each one is. Only this class decides what is
 * ground; {@link OuterDecor} adds everything that stands on it.
 */
public final class Outer {
    /** Nothing of ours is closer to the middle than this. */
    public static final int START = 880;
    static final int CELL = 600;
    private static final int RING = 1140;

    static final int BLOSSOM = 0, CRYSTAL = 1, UMBRAL = 2, SHATTERED = 3, RUINS = 4;

    /** One island. */
    static final class Island {
        final long key;
        final int id;
        final double x, z, r;
        final int base, realm;

        Island(long key, int id, double x, double z, double r, int base, int realm) {
            this.key = key;
            this.id = id;
            this.x = x;
            this.z = z;
            this.r = r;
            this.base = base;
            this.realm = realm;
        }
    }

    /** Everything known about one block column. */
    static final class Col {
        int x = Integer.MIN_VALUE, z;
        Island isle;
        double n = 9;       // 0 in the middle of the island, 1 on its coast
        int top = -1, bot;
    }

    private static final Island NOTHING = new Island(0, 0, 0, 0, 0, 0, 0);
    private static final Map<Integer, Outer> ALL = new ConcurrentHashMap<>();

    public static Outer of(int seed) {
        return ALL.computeIfAbsent(seed, Outer::new);
    }

    final int seed;
    private final Map<Long, Island> islands = new ConcurrentHashMap<>();
    private final Island[] ring = new Island[20];
    private final ThreadLocal<Col[]> cache = ThreadLocal.withInitial(() -> new Col[4096]);

    private Outer(int seed) {
        this.seed = seed;
        // one island behind each of the twenty gateways, so nobody comes out over nothing
        for (int i = 0; i < 20; i++) {
            double a = 2 * (-Math.PI + 0.15707963267948966 * i);
            double r = 94 + 34 * rand(i, 1, 0, seed);
            double d = RING + (i % 2 == 0 ? 0 : 46) + 20 * rand(i, 2, 0, seed);
            ring[i] = new Island(Long.MIN_VALUE + i, hash(i, 3, 0, seed), Math.cos(a) * d, Math.sin(a) * d, r, 62 + (int) (8 * rand(i, 4, 0, seed)), (int) (5 * rand(i, 5, 0, seed)));
        }
    }

    Island island(int gx, int gz) {
        long key = Store.key(gx, gz);
        Island i = islands.get(key);
        if (i == null) {
            if (islands.size() > 20000) islands.clear();
            islands.put(key, i = make(key, gx, gz));
        }
        return i == NOTHING ? null : i;
    }

    private Island make(long key, int gx, int gz) {
        double x = (gx + 0.5 + 0.26 * (rand(gx, 1, gz, seed) - 0.5)) * CELL, z = (gz + 0.5 + 0.26 * (rand(gx, 2, gz, seed) - 0.5)) * CELL;
        double q = rand(gx, 3, gz, seed);
        double r = 128 + 84 * q * q + 24 * q;
        if (Math.hypot(x, z) - r * 1.3 < RING + 190 || rand(gx, 4, gz, seed) > 0.94) return NOTHING;
        return new Island(key, hash(gx, 5, gz, seed), x, z, r, 63 + (int) (13 * rand(gx, 6, gz, seed)), (int) (5 * rand(gx, 7, gz, seed)));
    }

    /** Islands whose ground or decoration could reach this spot. */
    List<Island> near(int x, int z) {
        List<Island> out = new ArrayList<>(12);
        double d = Math.hypot(x, z);
        if (d < RING + 640) for (Island i : ring) if (Math.hypot(x - i.x, z - i.z) < 420) out.add(i);
        if (d > RING - 260) {
            int gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                Island i = island(gx + a, gz + b);
                if (i != null) out.add(i);
            }
        }
        return out;
    }

    Col col(int x, int z) {
        Col[] c = cache.get();
        int k = (x & 63) << 6 | z & 63;
        Col v = c[k];
        if (v == null) v = c[k] = new Col();
        if (v.x != x || v.z != z || v.x == Integer.MIN_VALUE) compute(v, x, z);
        return v;
    }

    int top(int x, int z) {
        return col(x, z).top;
    }

    private void compute(Col v, int x, int z) {
        v.x = x;
        v.z = z;
        v.isle = null;
        v.n = 9;
        v.top = -1;
        if ((double) x * x + (double) z * z < (double) START * START) return;
        double wx = 0, wz = 0;
        boolean warped = false;
        for (Island i : near(x, z)) {
            double dx = x - i.x, dz = z - i.z;
            if (dx * dx + dz * dz > i.r * i.r * 2.6) continue;
            if (!warped) {
                wx = 30 * n2(x / 78.0, z / 78.0, seed + 1) + 8 * n2(x / 21.0, z / 21.0, seed + 2);
                wz = 30 * n2(x / 78.0, z / 78.0, seed + 3) + 8 * n2(x / 21.0, z / 21.0, seed + 4);
                warped = true;
            }
            dx += wx;
            dz += wz;
            double d = Math.sqrt(dx * dx + dz * dz) + 1e-6;
            double e = i.r * (1 + 0.42 * fbm2(dx / d * 1.6 + 7, dz / d * 1.6, i.id & 0xffff, 2));
            double n = d / e;
            if (n < v.n) {
                v.n = n;
                v.isle = i;
            }
        }
        if (v.isle == null || v.n >= 1) return;
        shape(v);
    }

    private void shape(Col v) {
        Island i = v.isle;
        int x = v.x, z = v.z;
        double n = v.n;
        double inland = 1 - smooth(0.66, 1.0, n);
        double roll = fbm2(x / 52.0, z / 52.0, seed + 11, 3), fine = fbm2(x / 17.0, z / 17.0, seed + 12, 2);
        double ridge = ridged(x / 88.0, z / 88.0, seed + 13, 3);
        double hill;
        double step = 8, hard = 0.7;
        switch (i.realm) {
            case BLOSSOM -> hill = 13 + 22 * roll + 14 * ridge * ridge;
            case CRYSTAL -> hill = 6 + 44 * ridge * ridge * ridge + 10 * roll + 26 * Math.pow(Math.max(0, 1 - n / 0.5), 1.4);
            case UMBRAL -> {
                // a dead volcano with a glowing lake in it
                double c = n / 0.27;
                double cone = c < 1 ? 44 * smooth(0.42, 1.0, c) - 6 * (1 - smooth(0.42, 0.5, c)) : 44 * Math.pow(Math.max(0, 1 - (c - 1) / 1.7), 1.6);
                hill = 5 + 9 * roll + cone + (c > 0.5 ? 5 * fine : 0);
                hard = c < 2.2 ? 0.15 : 0.7;
            }
            case SHATTERED -> {
                hill = 2 + 42 * cellHeight(x, z) + 6 * roll;
                hard = 0;
            }
            default -> {
                hill = 9 + 15 * roll + 5 * ridge;
                step = 6;
                hard = 0.92;
            }
        }
        double q = Math.floor(hill / step) * step + step * smooth(0.6, 0.95, hill / step - Math.floor(hill / step));
        hill = lerp(hard, hill, q) + 1.2 * fine;
        v.top = (int) Math.floor(i.base + hill * (0.12 + 0.88 * inland) - 6 * smooth(0.9, 1.0, n));
        if (v.top > 125) v.top = 125;
        double body = Math.pow(Math.max(0, 1 - n * n), 0.72);
        double depth = 6 + (26 + i.r * 0.17) * body + 8 * fine * (0.3 + body);
        depth += cones(x, z, 23, seed + 21) * (10 + 24 * (1 - body)) + cones(x, z, 10, seed + 22) * 8;
        v.bot = (int) Math.ceil(Math.max(4 + 2 * fine, i.base - depth));
        // great holes straight through to the void, and split ground on the shattered islands
        double hole = n2(x / 47.0, z / 47.0, seed + 31);
        if (i.realm != UMBRAL && n < 0.8 && n > 0.25 && hole > 0.50) v.top = -1;
        else if (hole > 0.44 && i.realm != UMBRAL && n < 0.85 && n > 0.2) v.top -= (int) (90 * (hole - 0.44));
        if (i.realm == SHATTERED && n > 0.16 && gap(x, z) < 2.2 + 11 * n * n) v.top = -1;
        if (v.top >= 0 && v.top - v.bot < 3) v.bot = v.top - 3;
    }

    // ---- the cells the shattered islands are split into

    private double cellHeight(int x, int z) {
        double[] c = worley(x, z);
        return rand((int) c[2], 9, (int) c[3], seed + 41);
    }

    private double gap(int x, int z) {
        double[] c = worley(x, z);
        return c[1] - c[0];
    }

    private double[] worley(int x, int z) {
        double px = x + 6 * n2(x / 15.0, z / 15.0, seed + 42), pz = z + 6 * n2(x / 15.0, z / 15.0, seed + 43);
        int cell = 44, gx = (int) Math.floor(px / cell), gz = (int) Math.floor(pz / cell);
        double a = 1e9, b = 1e9;
        int ax = 0, az = 0;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            double qx = (gx + i + rand(gx + i, 1, gz + j, seed + 44)) * cell, qz = (gz + j + rand(gx + i, 2, gz + j, seed + 44)) * cell;
            double d = Math.hypot(px - qx, pz - qz);
            if (d < a) {
                b = a;
                a = d;
                ax = gx + i;
                az = gz + j;
            } else if (d < b) b = d;
        }
        return new double[]{a, b, ax, az};
    }

    private static double cones(int x, int z, int cell, int seed) {
        int gx = Math.floorDiv(x, cell), gz = Math.floorDiv(z, cell);
        double best = 0;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            double px = (gx + i + rand(gx + i, 1, gz + j, seed)) * cell, pz = (gz + j + rand(gx + i, 2, gz + j, seed)) * cell;
            double size = 0.3 + 0.7 * rand(gx + i, 3, gz + j, seed);
            double d = Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz)) / (cell * 0.62 * size);
            if (d < 1) best = Math.max(best, (1 - d) * size);
        }
        return best;
    }

    // ---- what the game asks

    public boolean solid(int x, int y, int z) {
        if (y < 1 || y > 126) return false;
        Col c = col(x, z);
        if (y > c.top || y < c.bot) return false;
        // arches and hollows in the thick parts
        return c.top - c.bot <= 16 || y > c.top - 6 || y < c.bot + 4 || n3(x / 21.0, y / 13.0, z / 21.0, seed + 51) < 0.46;
    }

    /** Same scale as the game's own island value: high in the middle of islands, low near the coast. */
    public double inland(int x, int z) {
        Col c = col(x, z);
        if (c.isle == null || c.n >= 1) return -0.15;
        return c.n < 0.62 ? 0.5 : c.n < 0.86 ? 0.1 : -0.15;
    }

    // ---- painting

    private static B[] palette(int realm) {
        return switch (realm) {
            case BLOSSOM -> new B[]{B.PURPUR, B.AMETHYST, B.PURPLE, B.OBSIDIAN};
            case CRYSTAL -> new B[]{B.CALCITE, B.AMETHYST, B.PURPLE, B.BLACK};
            case UMBRAL -> new B[]{B.BASALT, B.BLACKSTONE, B.BLACK, B.OBSIDIAN};
            case SHATTERED -> new B[]{B.PURPUR, B.PURPUR, B.AMETHYST, B.PURPLE};
            default -> new B[]{B.BRICK, B.PURPUR, B.DTILE, B.OBSIDIAN};
        };
    }

    private B ground(Col c, int y) {
        int x = c.x, z = c.z, d = c.top - y;
        double r1 = rand(x, y, z, seed + 61);
        int realm = c.isle.realm;
        double vein = Math.abs(fbm2(x / 41.0, z / 41.0, seed + 62, 2));
        boolean inside = c.n < 0.93;
        boolean dark = realm == UMBRAL;
        if (dark && c.n < 0.27 * 0.46) {                                   // the crater lake
            if (d == 0) return r1 < 0.12 ? B.CGLASS : B.LGLASS;
            if (d <= 2) return B.SEA;
        }
        if (inside && vein < (dark ? 0.016 : 0.010) && realm != RUINS) {
            if (d == 0) return dark ? B.LGLASS : B.MGLASS;
            if (d == 1) return dark ? B.CGLASS : B.PGLASS;
            if (d == 2) return dark ? B.SEA : B.FROG;
        }
        if (inside && vein < 0.03 && d <= 1 && realm != RUINS) return r1 < 0.5 ? B.OBSIDIAN : dark ? B.BLACKSTONE : B.CRYING;
        if (d > 2) {
            double jit = 2.4 * r1 + 9 * n3(x / 19.0, y / 19.0, z / 19.0, seed + 63);
            double up = y - c.bot + jit, lvl = y - (c.isle.base - 62) + jit;
            B[] p = palette(realm);
            if (y - c.bot < 2 && r1 < 0.05) return dark ? B.SEA : B.CRYING;
            double g = Math.min(lvl - 4, up * 1.8 + (lvl - 20) * 0.5);
            if (lvl < 60) {
                if (g < 9) return p[3];
                if (g < 17) return p[2];
                if (g < 26) return p[1];
                if (g < 36) return p[0];
            }
            int band = Math.floorMod((int) Math.floor(y + 3 * n2(x / 30.0, z / 30.0, seed + 64)), realm == SHATTERED ? 9 : 17);
            if (band == 4) return p[0];
            if (band == 5) return dark ? B.BASALT : B.PURPUR;
            if (dark) return band < 9 ? B.BASALT : B.END_STONE;
            return B.END_STONE;
        }
        if (d == 0) {
            double cover = fbm2(x / 37.0, z / 37.0, seed + 65, 3) + 0.10 * (r1 - 0.5);
            switch (realm) {
                case BLOSSOM -> {
                    if (cover > 0.16) return r1 < 0.12 ? B.AMETHYST : B.PURPUR;
                    if (cover < -0.24) return r1 < 0.9 ? B.SCULK : B.AMETHYST;
                }
                case CRYSTAL -> {
                    if (cover > 0.10) return r1 < 0.75 ? B.CALCITE : B.AMETHYST;
                    if (cover < -0.18) return B.AMETHYST;
                }
                case UMBRAL -> {
                    if (cover > 0.12) return r1 < 0.96 ? B.SCULK : B.AMETHYST;
                    if (cover > -0.06 && c.n < 0.9) return r1 < 0.85 ? B.BLACKSTONE : B.BASALT;
                }
                case SHATTERED -> {
                    if (cover < -0.2) return B.PURPUR;
                }
                default -> {
                    if (cover > 0.02) {                                       // old paving
                        int a = Math.floorMod(x, 10), b = Math.floorMod(z, 10);
                        if ((a == 0 || b == 0) && r1 < 0.8) return a == b ? B.CRYING : B.OBSIDIAN;
                        return r1 < 0.72 ? B.BRICK : r1 < 0.88 ? B.PURPUR : B.END_STONE;
                    }
                    if (cover < -0.27) return B.PURPUR;
                }
            }
        }
        return dark && c.n < 0.93 - 0.06 * r1 && fbm2(x / 37.0, z / 37.0, seed + 65, 3) > -0.30 ? (r1 < 0.8 ? B.BASALT : B.BLACKSTONE) : B.END_STONE;
    }

    /** out as in {@link Design#chunk}: the ground with its real materials, then everything built on it. */
    public boolean chunk(int cx, int cz, long worldSeed, byte[] out) {
        Arrays.fill(out, (byte) 0);
        int x0 = cx << 4, z0 = cz << 4;
        if (Math.hypot(x0 + 8, z0 + 8) < START - 12) return false;
        boolean any = false;
        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            Col c = col(x0 + dx, z0 + dz);
            if (c.top < 0) continue;
            any = true;
            for (int y = Math.max(1, c.bot); y <= c.top; y++) {
                if (solid(c.x, y, c.z)) out[y << 8 | dz << 4 | dx] = (byte) ground(c, y).ordinal();
            }
        }
        byte air = (byte) B.AIR.ordinal();
        for (Island i : near(x0 + 8, z0 + 8)) {
            if (!OuterDecor.reaches(this, i, x0 + 8, z0 + 8)) continue;
            byte[][] sections = decor(i, worldSeed).chunk(cx, cz);
            if (sections == null) continue;
            any = true;
            for (int s = 0; s < 16; s++) {
                byte[] sec = sections[s];
                if (sec == null) continue;
                int base = s << 12;
                for (int k = 0; k < 4096; k++) if (sec[k] != 0) out[base + k] = sec[k] == air ? 0 : sec[k];
            }
        }
        return any;
    }

    // ---- decoration is drawn once per island and kept while players are around

    private static final class Slot {
        Store store;
    }

    private final Map<Long, Slot> drawn = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Slot> eldest) {
            return size() > 14;
        }
    };

    Store decor(Island i, long worldSeed) {
        Slot slot;
        synchronized (drawn) {
            slot = drawn.computeIfAbsent(i.key, k -> new Slot());
        }
        synchronized (slot) {
            if (slot.store == null) slot.store = OuterDecor.draw(this, i, worldSeed);
            return slot.store;
        }
    }

    /** The landmarks (and the middle) of the islands in the first few cells, as "name x y z". */
    public List<String> landmarks(long worldSeed, int cells) {
        String[] names = {"island blossom", "island crystal", "island dark", "island shattered", "island ruins"};
        List<String> out = new ArrayList<>();
        boolean[] had = new boolean[5];
        for (int gx = 2; gx < 2 + cells; gx++) for (int gz = -1; gz <= 1; gz++) {
            Island i = island(gx, gz);
            if (i == null) continue;
            if (!had[i.realm]) {
                had[i.realm] = true;
                out.add(names[i.realm].replace(' ', '_') + " " + (int) i.x + " " + i.base + " " + (int) i.z);
            }
            out.addAll(decor(i, worldSeed).notes);
        }
        return out;
    }

    // ---- end cities

    /** Where the game may start an end city near a spot (its random spread rule), so nothing big is put in the way. */
    public static List<int[]> citySpots(long worldSeed, int x, int z, int reach) {
        List<int[]> out = new ArrayList<>();
        int spacing = 20 * 16;
        for (int i = Math.floorDiv(x - reach, spacing); i <= Math.floorDiv(x + reach, spacing); i++) {
            for (int j = Math.floorDiv(z - reach, spacing); j <= Math.floorDiv(z + reach, spacing); j++) {
                Random r = new Random(i * 341873128712L + j * 132897987541L + worldSeed + 10387313L);
                int a = (r.nextInt(9) + r.nextInt(9)) / 2, b = (r.nextInt(9) + r.nextInt(9)) / 2;
                out.add(new int[]{(i * 20 + a) * 16 + 8, (j * 20 + b) * 16 + 8});
            }
        }
        return out;
    }
}
