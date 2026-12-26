package dev.endascended.design;

import static dev.endascended.design.Noise.*;

import java.util.ArrayList;
import java.util.List;

/** Trees, crystals, bones, ruins and bridges of the outer islands. */
final class OuterDecor {
    private final Outer o;
    private final Outer.Island i;
    private final Store s = new Store();
    private final List<int[]> cities = new ArrayList<>();
    private final List<double[]> taken = new ArrayList<>();
    private int salt;

    private OuterDecor(Outer o, Outer.Island i, long worldSeed) {
        this.o = o;
        this.i = i;
        for (int[] c : Outer.citySpots(worldSeed, (int) i.x, (int) i.z, 480)) {
            // the game wants high ground in the inner part of an island
            if (o.inland(c[0], c[1]) > 0 && o.top(c[0], c[1]) >= 58) cities.add(c);
        }
    }

    static boolean reaches(Outer o, Outer.Island i, int x, int z) {
        if (Math.hypot(x - i.x, z - i.z) < i.r * 1.45 + 95) return true;
        for (int side = 0; side < 2; side++) {
            Outer.Island b = neighbour(o, i, side);
            if (b != null && Terrain.seg(x, z, i.x, i.z, b.x, b.z) < 26) return true;
        }
        return false;
    }

    static Store draw(Outer o, Outer.Island i, long worldSeed) {
        OuterDecor d = new OuterDecor(o, i, worldSeed);
        d.all();
        return d.s;
    }

    private double r() {
        return rand(i.id, ++salt, 77, o.seed);
    }

    private boolean nearCity(double x, double z, double dist) {
        for (int[] c : cities) if (Math.hypot(c[0] - x, c[1] - z) < dist) return true;
        return false;
    }

    /** A free place on this island, or null. keep: how much room it needs; city: distance from end cities. */
    private int[] spot(double nMin, double nMax, double keep, double city, double maxSlope) {
        for (int t = 0; t < 40; t++) {
            double a = r() * Math.PI * 2, q = i.r * 1.25 * Math.sqrt(r());
            int x = (int) (i.x + Math.cos(a) * q), z = (int) (i.z + Math.sin(a) * q);
            Outer.Col c = o.col(x, z);
            if (c.isle != i || c.top < 0 || c.n < nMin || c.n > nMax) continue;
            int top = c.top;
            if (nearCity(x, z, city)) continue;
            boolean ok = true;
            for (double[] p : taken) if (Math.hypot(p[0] - x, p[1] - z) < p[2] + keep) ok = false;
            if (!ok) continue;
            int m = (int) Math.max(2, keep * 0.4);
            for (int k = 0; k < 4 && ok; k++) {
                int h = o.top(x + (k == 0 ? m : k == 1 ? -m : 0), z + (k == 2 ? m : k == 3 ? -m : 0));
                if (h < 0 || Math.abs(h - top) > maxSlope) ok = false;
            }
            if (!ok) continue;
            taken.add(new double[]{x, z, keep});
            return new int[]{x, top, z};
        }
        return null;
    }

    private void note(String what, int[] p) {
        s.notes.add(what + " " + p[0] + " " + p[1] + " " + p[2]);
    }

    private void all() {
        double k = i.r * i.r / 22500.0;                        // 1 for an island of radius 150
        satellites();
        for (int side = 0; side < 2; side++) bridge(side);
        voidfalls();
        underside();
        switch (i.realm) {
            case Outer.BLOSSOM -> {
                times(1.3 * k + 0.4, () -> tree(56 + 14 * r(), 26));
                times(26 * k, () -> tree(17 + 20 * r(), 9));
                if (r() < 0.6) moonGate();
                times(2 * k, this::temple);
                times(5 * k, () -> cluster(7 + 6 * r()));
                times(70 * k, this::bush);
            }
            case Outer.CRYSTAL -> {
                monolith();
                times(6 * k, () -> cluster(26 + 16 * r()));
                times(30 * k, () -> cluster(7 + 11 * r()));
                times(2 * k, () -> tree(16 + 12 * r(), 10));
                if (r() < 0.45) hand();
                times(1.5 * k, this::obelisk);
            }
            case Outer.UMBRAL -> {
                times(0.7 * k + 0.5, this::skeleton);
                if (r() < 0.5) hand();
                claws();
                times(26 * k, this::lamp);
                times(7 * k, () -> cluster(8 + 12 * r()));
                times(10 * k, this::columns);
            }
            case Outer.SHATTERED -> {
                shelves(9);
                times(16 * k, this::columns);
                times(10 * k, () -> cluster(7 + 12 * r()));
                times(5 * k, () -> tree(14 + 12 * r(), 9));
                moonGate();
                if (r() < 0.35) sword();
            }
            default -> {
                sword();
                times(3.6 * k, this::temple);
                moonGate();
                times(9 * k, this::obelisk);
                times(10 * k, this::wall);
                times(26 * k, this::rubble);
                if (r() < 0.4) skeleton();
                times(12 * k, () -> tree(15 + 14 * r(), 10));
                times(7 * k, () -> cluster(7 + 8 * r()));
                times(24 * k, this::bush);
            }
        }
        if (i.realm != Outer.SHATTERED) shelves(3);
        times(80 * k, this::sprout);
    }

    private void times(double n, Runnable what) {
        int c = (int) n + (r() < n - (int) n ? 1 : 0);
        for (int q = 0; q < c; q++) what.run();
    }

    // ---- growing things

    private void tree(double h, double keep) {
        int[] p = spot(0.05, 0.88, keep, 30 + keep, 8);
        if (p == null) return;
        if (h > 50) note("giant_tree", p);
        h = Math.min(h, (248 - p[1]) / 1.5);
        Flora.tree(s, p[0], p[1], p[2], h, i.id ^ salt * 7919);
        for (int q = 0; q < h * 3; q++) {                       // fallen petals
            double a = r() * Math.PI * 2, d = h * 0.62 * Math.sqrt(r());
            int x = (int) (p[0] + Math.cos(a) * d), z = (int) (p[2] + Math.sin(a) * d), y = o.top(x, z);
            if (y > 0 && s.get(x, y + 1, z) == B.NONE && s.get(x, y, z) == B.NONE) s.set(x, y + 1, z, B.PINK_CARPET);
        }
    }

    private void bush() {
        int[] p = spot(0.05, 0.95, 3, 22, 4);
        if (p == null) return;
        double r = 1.6 + 1.6 * r();
        Shapes.ellipsoid(s, p[0], p[1] + r * 0.5, p[2], r, r * 0.8, r, (x, y, z) -> rand(x, y, z, 5) < 0.06 ? B.FROG : B.LEAVES);
    }

    private void sprout() {
        int[] p = spot(0.05, 0.93, 1, 18, 3);
        if (p == null || s.solid(p[0], p[1] + 1, p[2])) return;
        boolean gem = i.realm == Outer.CRYSTAL || r() < 0.2;
        s.set(p[0], p[1], p[2], gem ? B.AMETHYST : B.END_STONE);
        s.set(p[0], p[1] + 1, p[2], gem ? B.CLUSTER : B.CHORUS);
    }

    /** Tall stalks with a glowing cap that light up the dark islands. */
    private void lamp() {
        int[] p = spot(0.30, 0.94, 6, 28, 5);
        if (p == null) return;
        double h = 7 + 15 * r(), a = r() * Math.PI * 2, l = h * 0.22;
        double tx = p[0] + Math.cos(a) * l, tz = p[2] + Math.sin(a) * l, ty = p[1] + h;
        Shapes.tube(s, Shapes.curve(new double[][]{{p[0], p[1] - 1, p[2], 1.5}, {p[0] + Math.cos(a) * l * 0.2, p[1] + h * 0.5, p[2] + Math.sin(a) * l * 0.2, 0.9}, {tx, ty, tz, 0.8}}), (x, y, z) -> B.TRUNK);
        double r = 2.4 + h * 0.13;
        Shapes.ellipsoid(s, tx, ty, tz, r, r * 0.62, r, (x, y, z) -> y < ty - 0.5 ? null : Math.hypot(x - tx, z - tz) > r - 1.3 || y > ty + r * 0.3 ? (rand(x, y, z, 5) < 0.18 ? B.LGLASS : B.SCULK) : B.SEA);
        for (int q = 0; q < 5; q++) {
            double b = q * 1.257 + a;
            int x = (int) Math.round(tx + Math.cos(b) * (r - 1)), z = (int) Math.round(tz + Math.sin(b) * (r - 1)), y = (int) Math.round(ty) - 1;
            int n = 1 + (int) (3 * r());
            for (int w = 0; w < n; w++) if (!s.solid(x, y - w, z)) s.set(x, y - w, z, w == n - 1 ? B.LANTERN : B.CHAIN);
        }
    }

    private void cluster(double size) {
        int[] p = spot(0.12, 0.95, size * 0.45, 30 + size * 0.6, 12);
        if (p != null) Crystals.cluster(s, p[0], p[1], p[2], size, i.id ^ salt * 31, false);
    }

    private void monolith() {
        int[] p = spot(0, 0.45, 20, 58, 26);
        if (p == null) return;
        note("monolith", p);
        double h = Math.min(92, 246 - p[1]);
        int tint = i.id & 1;
        Crystals.shard(s, p[0], p[1] - 6, p[2], 0.10, 1, 0.06, h, 8.5, tint);
        for (int q = 0; q < 6; q++) {
            double a = q * 1.047 + 0.3;
            Crystals.shard(s, p[0] + Math.cos(a) * 7, p[1] - 5, p[2] + Math.sin(a) * 7, Math.cos(a) * 0.55, 1, Math.sin(a) * 0.55, h * (0.28 + 0.24 * r()), 4, q % 3 == 0 ? 2 : 1 - tint);
        }
        for (int q = 0; q < 2; q++) {
            double cy = p[1] + h * (0.42 + 0.28 * q), rad = 21 - q * 6;
            Shapes.ring(s, p[0] + (cy - p[1]) * 0.1, cy, p[2] + (cy - p[1]) * 0.06, rad, 1.7, new double[]{0.35 - 0.6 * q, 1, 0.15}, (x, y, z) -> {
                double a = Math.atan2(z - p[2], x - p[0]) * 9;
                return a - Math.floor(a) < 0.35 ? B.FROG : rand(x, y, z, 5) < 0.2 ? B.CRYING : B.OBSIDIAN;
            }, a -> Math.floorMod((int) (a * 2.2), 5) != 1);
        }
    }

    // ---- stone and bone

    /** Bundles of six-sided stone columns. */
    private void columns() {
        int[] p = spot(0.15, 0.95, 7, 32, 9);
        if (p == null) return;
        double tall = 8 + 20 * r();
        boolean dark = i.realm == Outer.UMBRAL;
        for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
            double cx = p[0] + a * 3.2 + (b & 1) * 1.6, cz = p[2] + b * 2.8;
            double d = Math.hypot(cx - p[0], cz - p[2]);
            double h = tall * (1 - d / 12) * (0.55 + 0.6 * rand(a, b, salt, i.id));
            if (h < 2) continue;
            for (int x = (int) cx - 2; x <= cx + 2; x++) for (int z = (int) cz - 2; z <= cz + 2; z++) {
                if (Math.hypot(x - cx, z - cz) > 1.75) continue;
                int g = o.top(x, z);
                if (g < 0) continue;
                for (int y = g - 1; y <= p[1] + h; y++) s.set(x, y, z, y + 1 > p[1] + h ? (dark ? B.SCULK : B.BRICK) : dark ? B.TRUNK : B.PILLAR);
            }
        }
    }

    private void claws() {
        int n = 7 + (int) (4 * r());
        double off = r();
        for (int q = 0; q < n; q++) {
            double a = (q + off) * 2 * Math.PI / n, c = Math.cos(a), d = Math.sin(a);
            double e = edge(c, d) * 0.92;
            if (e <= 0) continue;
            int x = (int) (i.x + c * e), z = (int) (i.z + d * e), y = o.top(x, z);
            if (y < 0 || nearCity(x, z, 55)) continue;
            double h = 34 + 34 * r();
            double top = y + h;
            Shapes.tube(s, Shapes.curve(new double[][]{{x, y - 7, z, 6}, {x + c * 10, y + h * 0.35, z + d * 10, 4.8}, {x + c * 5, y + h * 0.72, z + d * 5, 3.2}, {x - c * 14, top, z - d * 14, 0.6}}), (px, py, pz) -> {
                double t = (py - top + 16) / 16 + 0.35 * (rand(px, py, pz, 202) - 0.5);
                return t > 0.7 ? B.LGLASS : t > 0.35 ? B.CGLASS : Math.abs(n3(px / 9.0, py / 14.0, pz / 9.0, 203)) < 0.03 ? B.SEA : rand(px, py, pz, 6) < 0.3 ? B.OBSIDIAN : B.BLACKSTONE;
            });
        }
    }

    /** Bones of a dragon that never made it, half sunk in the ground. */
    private void skeleton() {
        int[] p = spot(0.40, 0.84, 34, 60, 11);
        if (p == null) return;
        note("skeleton", p);
        Shapes.Mat bone = (x, y, z) -> rand(x, y, z, 7) < 0.14 ? B.CALCITE : B.BONE;
        double a = Math.atan2(i.z - p[2], i.x - p[0]) + Math.PI / 2 + (r() - 0.5) * 0.7;
        double c = Math.cos(a), d = Math.sin(a);
        int n = 15;
        double[][] sp = new double[n][];
        double len = 96;
        double last = p[1];
        for (int q = 0; q < n; q++) {
            double t = q / (n - 1.0), u = (t - 0.42) * len, w = 9 * Math.sin(t * 5.4);
            double x = p[0] + c * u - d * w, z = p[2] + d * u + c * w;
            int g = o.top((int) x, (int) z);
            double ground = g < 0 ? last : last + Math.max(-7, Math.min(16, g - last));
            last = ground;
            double lift = 1 + 12 * Math.exp(-Math.pow((t - 0.62) / 0.2, 2)) + 3 * t;
            sp[q] = new double[]{x, ground + lift, z, t < 0.4 ? 0.8 + 2.4 * t : 2.0 - 0.6 * Math.max(0, t - 0.75) * 4};
        }
        List<double[]> line = Shapes.curve(sp);
        Shapes.tube(s, line, bone);
        for (int q = 4; q < line.size() - 5; q += 5) {
            double t = q / (double) line.size();
            double[] m = line.get(q), e = line.get(q + 1);
            double[] f = Shapes.norm(e[0] - m[0], 0, e[2] - m[2]);
            Shapes.limb(s, m[0], m[1] + 1, m[2], 1.3, m[0] - f[0] * 1.5, m[1] + 3 + 3 * Math.sin(Math.PI * t), m[2] - f[2] * 1.5, 0.5, bone);
            if (t < 0.46 || t > 0.80) continue;
            double w = 13 * Math.sin(Math.PI * (t - 0.40) / 0.44);
            for (int k = -1; k <= 1; k += 2) {
                if (rand(q, k, 1, i.id) < 0.13) continue;          // some ribs are gone
                double rx = -f[2] * k, rz = f[0] * k;
                Shapes.tube(s, Shapes.curve(new double[][]{{m[0], m[1], m[2], 1.3}, {m[0] + rx * w * 0.75, m[1] + 1, m[2] + rz * w * 0.75, 1.2}, {m[0] + rx * w, m[1] - 7, m[2] + rz * w, 1.1}, {m[0] + rx * w * 0.62, m[1] - 16, m[2] + rz * w * 0.62, 0.7}}), bone);
            }
        }
        // wing bones, one still standing
        double[] sh = line.get((int) (line.size() * 0.72));
        for (int k = -1; k <= 1; k += 2) {
            double rx = -d * k, rz = c * k, up = k > 0 ? 1 : 0.28;
            double[] elbow = {sh[0] + rx * 18 - c * 8, sh[1] + 20 * up, sh[2] + rz * 18 - d * 8}, wrist = {sh[0] + rx * 34 + c * 2, sh[1] + 34 * up, sh[2] + rz * 34 + d * 2};
            Shapes.tube(s, Shapes.curve(new double[][]{{sh[0], sh[1], sh[2], 2}, {elbow[0], elbow[1], elbow[2], 1.7}, {wrist[0], wrist[1], wrist[2], 1.6}}), bone);
            for (int f = 0; f < 4; f++) {
                double back = -8 - f * 13, out = 48 - f * 10;
                Shapes.tube(s, Shapes.curve(new double[][]{{wrist[0], wrist[1], wrist[2], 1.2}, {sh[0] + rx * (out + 2) + c * back * 0.5, sh[1] + (30 - f * 3) * up, sh[2] + rz * (out + 2) + d * back * 0.5, 0.9}, {sh[0] + rx * out + c * back, sh[1] + (14 - f * 3) * up - 4, sh[2] + rz * out + d * back, 0.5}}), bone);
            }
        }
        // skull
        double[] h = line.get(line.size() - 1);
        double hx = h[0] + c * 3, hy = h[1] + 1, hz = h[2] + d * 3;
        Shapes.ellipsoid(s, hx, hy, hz, 5.6, 4.4, 5.6, bone);
        Shapes.limb(s, hx + c * 3, hy, hz + d * 3, 3.7, hx + c * 15, hy - 2, hz + d * 15, 2.1, bone);
        Shapes.limb(s, hx + c * 1, hy - 4, hz + d * 1, 2, hx + c * 13, hy - 7, hz + d * 13, 1.2, bone);
        for (int k = -1; k <= 1; k += 2) {
            double rx = -d * k, rz = c * k;
            Shapes.ellipsoid(s, hx + c * 3.4 + rx * 4, hy + 1, hz + d * 3.4 + rz * 4, 1.9, 1.7, 1.9, (x, y, z) -> i.realm == Outer.UMBRAL ? B.SEA : B.FROG);
            Shapes.tube(s, Shapes.curve(new double[][]{{hx - c * 2 + rx * 3, hy + 3, hz - d * 2 + rz * 3, 1.7}, {hx - c * 9 + rx * 7, hy + 7, hz - d * 9 + rz * 7, 1.2}, {hx - c * 15 + rx * 7, hy + 14, hz - d * 15 + rz * 7, 0.5}}), bone);
            for (int q = 0; q < 5; q++) Shapes.limb(s, hx + c * (5 + q * 2.2) + rx * 2.4, hy - 2, hz + d * (5 + q * 2.2) + rz * 2.4, 0.7, hx + c * (5 + q * 2.2) + rx * 2.4, hy - 4.6, hz + d * (5 + q * 2.2) + rz * 2.4, 0.45, (x, y, z) -> B.CALCITE);
        }
    }

    /** A stone hand reaching out of the island, holding a captured star. */
    private void hand() {
        int[] p = spot(0.30, 0.86, 18, 54, 14);
        if (p == null) return;
        note("hand", p);
        double a = r() * Math.PI * 2, c = Math.cos(a), d = Math.sin(a);
        double x = p[0], y = p[1], z = p[2];
        Shapes.Mat m = (px, py, pz) -> Math.abs(n3(px / 8.0, py / 8.0, pz / 8.0, 301)) < 0.035 ? B.CRYING : n3(px / 5.0, py / 4.0, pz / 5.0, 302) > 0.15 ? B.DTILE : B.POLBLACK;
        Shapes.tube(s, Shapes.curve(new double[][]{{x - c * 5, y - 9, z - d * 5, 7.4}, {x - c * 2, y + 9, z - d * 2, 6}, {x, y + 20, z, 5.4}}), m);
        for (int w = -8; w <= 8; w++) {                           // palm: a slab facing (c, d)
            double px = x - d * w, pz = z + c * w;
            Shapes.limb(s, px, y + 21 + Math.abs(w) * 0.25, pz, 3.6, px + c * 1.5, y + 34 - Math.abs(w) * 0.2, pz + d * 1.5, 3.2, m);
        }
        for (int f = 0; f < 4; f++) {
            double w = -7.6 + f * 5.1, l = f == 0 ? 0.78 : f == 2 ? 1.08 : 0.98;
            double px = x - d * w, pz = z + c * w;
            Shapes.tube(s, Shapes.curve(new double[][]{{px + c * 1.5, y + 34, pz + d * 1.5, 2.9}, {px + c * 3, y + 34 + 11 * l, pz + d * 3, 2.6}, {px + c * 9, y + 34 + 19 * l, pz + d * 9, 2.2}, {px + c * 16, y + 34 + 18 * l, pz + d * 16, 1.4}}), m);
        }
        Shapes.tube(s, Shapes.curve(new double[][]{{x + d * 8, y + 25, z - c * 8, 3.2}, {x + d * 14 + c * 5, y + 31, z - c * 14 + d * 5, 2.7}, {x + d * 12 + c * 13, y + 39, z - c * 12 + d * 13, 1.7}}), m);
        double ox = x + c * 12, oz = z + d * 12, oy = y + 38;
        Shapes.ellipsoid(s, ox, oy, oz, 5.6, 5.6, 5.6, (px, py, pz) -> {
            double q = Math.sqrt(Shapes.sq(px - ox) + Shapes.sq(py - oy) + Shapes.sq(pz - oz));
            return q > 4.5 ? (rand(px, py, pz, 5) < 0.3 ? B.PGLASS : B.MGLASS) : q > 3.4 ? null : B.FROG;
        });
    }

    /** A sword the size of a tower, driven into the island. */
    private void sword() {
        int[] p = spot(0.08, 0.78, 20, 54, 12);
        if (p == null) return;
        note("sword", p);
        double a = r() * Math.PI * 2, tilt = 0.10 + 0.14 * r();
        double[] ax = Shapes.norm(Math.cos(a) * tilt, 1, Math.sin(a) * tilt);
        double b = a + 0.6;
        double[] side = Shapes.norm3(Shapes.cross(ax, new double[]{Math.cos(b), 0, Math.sin(b)}));
        double[] flat = Shapes.cross(ax, side);
        double L = 64;
        for (double t = -9; t < L + 26; t += 0.5) {
            double half, thick;
            boolean blade = t < L;
            if (blade) {
                half = 5.4 - 1.2 * (1 - t / L);
                thick = 1.5;
            } else if (t < L + 4) {
                half = 15 - Math.abs(t - L - 2) * 1.5;
                thick = 2.4;
            } else if (t < L + 21) {
                half = 1.7;
                thick = 1.7;
            } else {
                half = 3.4 - Math.abs(t - L - 23) * 0.6;
                thick = half;
            }
            for (double u = -half; u <= half; u += 0.5) for (double w = -thick; w <= thick; w += 0.5) {
                if (blade && Math.abs(w) > thick * (1.15 - Math.abs(u) / half)) continue;
                int x = (int) Math.round(p[0] + ax[0] * t + side[0] * u + flat[0] * w), y = (int) Math.round(p[1] + ax[1] * t + side[1] * u + flat[1] * w), z = (int) Math.round(p[2] + ax[2] * t + side[2] * u + flat[2] * w);
                B m;
                if (blade) {
                    boolean rune = Math.abs(u) < 1.3 && Math.floorMod((int) t, 7) < 5 && t < L - 6;
                    m = rune ? (Math.floorMod((int) t, 7) == 2 ? B.FROG : B.CRYING) : Math.abs(u) > half - 1.2 ? B.CALCITE : Math.abs(u) < 2.2 ? B.OBSIDIAN : B.DTILE;
                    if (rand(x, y, z, 311) < 0.05 && Math.abs(u) > half - 1.2) continue;       // nicked edge
                } else if (t < L + 4) m = Math.abs(u) > half - 2 ? B.AMETHYST : Math.abs(u) < 2 ? B.MGLASS : B.OBSIDIAN;
                else if (t < L + 21) m = Math.floorMod((int) t, 4) == 0 ? B.GILDED : B.PURPLE;
                else m = Math.abs(u) < 1.5 ? B.FROG : B.AMETHYST;
                s.set(x, y, z, m);
            }
        }
        // the ground burst open around it
        for (int q = 0; q < 14; q++) {
            double e = q * 0.449 + r() * 0.3, l = 4 + 7 * r();
            double gx = p[0] + Math.cos(e) * 9, gz = p[2] + Math.sin(e) * 9;
            Shapes.limb(s, gx, p[1] - 2, gz, 2.2, gx + Math.cos(e) * l * 0.7, p[1] + l * 0.8, gz + Math.sin(e) * l * 0.7, 0.7, (x, y, z) -> rand(x, y, z, 5) < 0.15 ? B.CRYING : B.END_STONE);
        }
    }

    // ---- ruins

    /** A great standing ring, tilted and sunk, with runes. */
    private void moonGate() {
        int[] p = spot(0.20, 0.90, 16, 48, 12);
        if (p == null) return;
        note("moonGate", p);
        double rad = 13 + 8 * r(), a = r() * Math.PI, cy = p[1] + rad * 0.72;
        double[] ax = {Math.cos(a), 0.18 * (r() - 0.5), Math.sin(a)};
        int hole = (int) (r() * 6);
        int px = p[0], pz = p[2];
        Shapes.ring(s, px, cy, pz, rad, 2.5, ax, (x, y, z) -> rand(x / 2, y / 2, z / 2, 5) < 0.22 ? B.OBSIDIAN : rand(x, y, z, 6) < 0.2 ? B.PURPUR : B.BRICK, q -> (int) q != hole);
        Shapes.ring(s, px, cy, pz, rad - 2.3, 0.75, ax, (x, y, z) -> rand(x, y, z, 8) < 0.45 ? B.FROG : B.CRYING, q -> (int) q != hole);
        for (int q = 0; q < 5; q++) {                               // fallen pieces
            double e = r() * 6.28, d = 6 + rad * r();
            int x = (int) (px + Math.cos(e) * d), z = (int) (pz + Math.sin(e) * d), y = o.top(x, z);
            if (y > 0) Shapes.ellipsoid(s, x, y + 0.6, z, 1 + 1.6 * r(), 1 + r(), 1 + 1.6 * r(), (xx, yy, zz) -> rand(xx, yy, zz, 5) < 0.2 ? B.CRYING : B.BRICK);
        }
    }

    private void temple() {
        int[] p = spot(0.08, 0.86, 21, 46, 9);
        if (p == null) return;
        note("temple", p);
        int cx = p[0], g = p[1] + 1, cz = p[2];
        boolean dome = r() < 0.5;
        int kind = salt;
        for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++) {
            double d = Math.hypot(x, z);
            if (d > 17.5) continue;
            int lvl = d > 15.8 ? 0 : d > 14.2 ? 1 : 2;
            int t = o.top(cx + x, cz + z);
            int from = Math.max(3, Math.min(t < 0 ? g - 7 : t, g) - 2);
            for (int y = from; y <= g + lvl; y++) s.set(cx + x, y, cz + z, y == g + lvl ? floor(x, z, d) : B.BRICK);
            for (int y = g + lvl + 1; y <= g + 15; y++) if (t >= y || s.solid(cx + x, y, cz + z)) s.set(cx + x, y, cz + z, B.AIR);
        }
        for (int q = 0; q < 12; q++) {
            double a = q * Math.PI / 6;
            double x = cx + 12 * Math.cos(a), z = cz + 12 * Math.sin(a);
            int h = rand(q, kind, 1, i.id) < 0.3 ? 2 + (int) (7 * rand(q, kind, 2, i.id)) : 13;
            for (int y = g + 3; y <= g + 2 + h; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) == 2 && y > g + 3 && y < g + 14) continue;
                s.set((int) Math.round(x) + dx, y, (int) Math.round(z) + dz, y == g + 3 || y == g + 15 ? B.OBSIDIAN : B.PILLAR);
            }
        }
        Shapes.ring(s, cx, g + 17, cz, 12, 1.6, new double[]{0, 1, 0}, (x, y, z) -> rand(x, y, z, 5) < 0.12 ? B.CRYING : B.BRICK, a -> rand((int) (a * 2), kind, 3, i.id) < 0.7);
        if (dome) for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) for (int y = 0; y <= 13; y++) {
            double d = Math.sqrt(x * x + z * z + y * y);
            if (d < 11.6 || d > 13) continue;
            double e = Math.atan2(z, x) * 6 / Math.PI;
            boolean rib = Math.abs(e - Math.round(e)) < 0.12;
            if (n3((cx + x) / 6.0, (g + y) / 6.0, (cz + z) / 6.0, 321) > 0.08 && !rib) continue;
            if (y > 11 || n3((cx + x) / 9.0, y / 9.0, (cz + z) / 9.0, 322) > 0.2) continue;
            s.set(cx + x, g + 17 + y, cz + z, rib ? B.OBSIDIAN : rand(x, y, z, 5) < 0.5 ? B.PGLASS : B.MGLASS);
        }
        // altar
        Shapes.box(s, cx - 2, g + 3, cz - 2, cx + 2, g + 3, cz + 2, B.OBSIDIAN);
        s.set(cx, g + 4, cz, B.CHEST_E);
        Crystals.shard(s, cx, g + 9, cz, 0, 1, 0, 6, 1.6, 0);
        Crystals.shard(s, cx, g + 10, cz, 0, -1, 0, 4, 1.6, 0);
        for (int k = 0; k < 4; k++) Citadel.brazier(s, cx + (k < 2 ? 6 : -6), g + 3, cz + (k % 2 == 0 ? 6 : -6), 3);
    }

    private static B floor(int x, int z, double d) {
        if (Math.abs(d - 9) < 0.6 || Math.abs(d - 4.5) < 0.5) return B.CRYING;
        if (x == 0 || z == 0 || Math.abs(x) == Math.abs(z)) return B.OBSIDIAN;
        return ((int) d & 1) == 0 ? B.PURPUR : B.BRICK;
    }

    private void obelisk() {
        int[] p = spot(0.10, 0.92, 6, 34, 7);
        if (p == null) return;
        int h = 16 + (int) (16 * r());
        for (int y = -3; y <= h; y++) {
            double half = y < 2 ? 3.4 : 2.4 - 1.1 * y / h;
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) > half) continue;
                boolean face = (x == 0 || z == 0) && y > 3 && y < h - 2;
                s.set(p[0] + x, p[1] + y, p[2] + z, y < 2 ? B.BRICK : face && rand(y, salt, 0, i.id) < 0.6 ? B.FROG : face ? B.CRYING : B.OBSIDIAN);
            }
        }
        Crystals.shard(s, p[0], p[1] + h + 2, p[2], 0, 1, 0, 6, 1.6, i.id & 1);
    }

    /** What is left of a wall, with pointed arches in it. */
    private void wall() {
        int[] p = spot(0.08, 0.92, 13, 40, 7);
        if (p == null) return;
        double a = r() * Math.PI, c = Math.cos(a), d = Math.sin(a);
        int half = 13 + (int) (8 * r());
        for (double t = -half; t <= half; t += 0.4) {
            double bay = t - Math.round(t / 9) * 9;
            for (double w = -1.3; w <= 1.3; w += 0.5) {
                int x = (int) Math.round(p[0] + c * t - d * w), z = (int) Math.round(p[2] + d * t + c * w), g = o.top(x, z);
                if (g < 0) continue;
                double top = 17 * (1 - Math.pow(Math.abs(t) / half, 3)) + 5 * n2(t / 4.0, salt, 331);
                for (int y = g - 1; y <= p[1] + top; y++) {
                    double up = y - p[1];
                    if (up > 0 && up < Citadel.pointed(Math.abs(bay), 3, 7)) continue;
                    s.set(x, y, z, up > 12 && up < 14 ? B.PURPUR : Math.abs(bay) > 4 ? B.PILLAR : rand(x, y, z, 5) < 0.12 ? B.END_STONE : B.BRICK);
                }
            }
        }
    }

    /** Lone and fallen columns. */
    private void rubble() {
        int[] p = spot(0.05, 0.93, 4, 24, 4);
        if (p == null) return;
        if (r() < 0.55) {
            int h = 3 + (int) (9 * r());
            for (int y = 0; y <= h; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                boolean corner = x != 0 && z != 0;
                if (corner && y > 0 && y < h || y == h && rand(p[0] + x, y, p[2] + z, 5) < 0.4) continue;
                s.set(p[0] + x, p[1] + y, p[2] + z, y == 0 ? B.OBSIDIAN : B.PILLAR);
            }
        } else {
            double a = r() * 6.28, l = 5 + 6 * r();
            for (double t = 0; t < l; t += 0.5) {
                int x = (int) Math.round(p[0] + Math.cos(a) * t), z = (int) Math.round(p[2] + Math.sin(a) * t), y = o.top(x, z);
                if (y < 0 || Math.abs(y - p[1]) > 2 || (int) t % 4 == 3) continue;
                Shapes.box(s, x, p[1] + 1, z, x + 1, p[1] + 2, z + 1, (int) t % 4 == 0 ? B.BRICK : B.PURPUR);
            }
        }
    }

    // ---- in the air and at the edges

    private void satellites() {
        int n = 5 + (int) (4 * r());
        double off = r() * 6.28;
        for (int q = 0; q < n; q++) {
            double a = off + q * 6.283 / n + 0.5 * r(), size = 7 + 15 * r() * r();
            double e = edge(Math.cos(a), Math.sin(a));
            double d = (e <= 0 ? i.r : e) + size * 1.4 + 10 + 34 * r();
            if (d > i.r * 1.4 + 70) continue;
            int x = (int) (i.x + Math.cos(a) * d), z = (int) (i.z + Math.sin(a) * d);
            if (o.col(x, z).n < 1.1) continue;
            Sky.islet(s, x, i.base - 14 + (int) (46 * r()), z, size, i.id >>> 8 ^ salt);
        }
    }

    /** Pieces of the island floating above it, higher and higher. */
    private void shelves(int n) {
        double off = r() * 6.28;
        for (int q = 0; q < n * 2; q++) {
            double a = off + q * 1.15, d = i.r * (0.25 + 0.55 * r());
            int x = (int) (i.x + Math.cos(a) * d), z = (int) (i.z + Math.sin(a) * d);
            if (nearCity(x, z, 75)) continue;
            double size = 6 + 10 * r();
            boolean clear = true;                                  // not into a tower or a giant tree
            for (double[] t : taken) if (t[2] >= 14 && Math.hypot(t[0] - x, t[1] - z) < t[2] + size + 12) clear = false;
            if (!clear) continue;
            int y = Math.max(o.top(x, z), i.base) + 30 + (int) (size * 1.6) + q * 4;
            if (y < 215) Sky.islet(s, x, y, z, size, i.id >>> 8 ^ salt);
        }
    }

    /** How far the coast is from the middle in a direction, 0 if it can't be told. */
    private double edge(double c, double d) {
        for (double q = i.r * 1.5; q > i.r * 0.3; q -= 3) {
            Outer.Col k = o.col((int) (i.x + c * q), (int) (i.z + d * q));
            if (k.isle == i && k.top >= 0) return q;
        }
        return 0;
    }

    private void voidfalls() {
        boolean dark = i.realm == Outer.UMBRAL;
        int n = 7 + (int) (i.r / 22);
        for (int q = 0; q < n; q++) {
            double a = (q + 0.6 * r()) * 6.283 / n, c = Math.cos(a), d = Math.sin(a), e = edge(c, d);
            if (e <= 0) continue;
            int wide = 2 + (int) (6 * r());
            double len0 = 24 + 20 * r();
            for (int w = -wide; w <= wide; w++) {
                double x = i.x + c * (e + 9) - d * w, z = i.z + d * (e + 9) + c * w;
                for (int k = 0; k < 22; k++) {
                    int ix = (int) Math.round(x - c * k), iz = (int) Math.round(z - d * k), t = o.top(ix, iz);
                    if (t < 0) continue;
                    int fx = (int) Math.round(x - c * (k - 1)), fz = (int) Math.round(z - d * (k - 1));
                    double len = len0 + 16 * n2(w / 2.5 + q * 9, 0.5, i.id & 0xfff) - Math.abs(w) * 1.6;
                    for (int y = 0; y < len; y++) {
                        double fade = y / len;
                        if (rand(w, y, q, i.id) < fade * fade * 0.8) continue;
                        boolean lit = fade < 0.18 && w % 3 == 0;
                        s.set(fx, t - y, fz, dark ? (lit ? B.SEA : Math.floorMod(w * 5 + y / 5, 7) < 3 ? B.LGLASS : B.CGLASS) : lit ? B.FROG : Math.floorMod(w * 5 + y / 5, 7) < 3 ? B.MGLASS : B.PGLASS);
                    }
                    for (int b = 0; b < 5; b++) {
                        int bx = (int) Math.round(x - c * (k + b)), bz = (int) Math.round(z - d * (k + b)), bt = o.top(bx, bz);
                        if (bt < 0 || Math.abs(bt - t) > 4) break;
                        s.set(bx, bt, bz, dark ? B.LGLASS : B.PGLASS);
                        s.set(bx, bt - 1, bz, dark ? B.SEA : B.FROG);
                    }
                    break;
                }
            }
        }
    }

    private void underside() {
        int n = 5 + (int) (i.r / 24);
        for (int q = 0; q < n; q++) {
            double a = r() * 6.283, d = i.r * 0.8 * Math.sqrt(r());
            int x = (int) (i.x + Math.cos(a) * d), z = (int) (i.z + Math.sin(a) * d);
            Outer.Col c = o.col(x, z);
            if (c.top < 0) continue;
            double l = Math.min(c.bot + 1, 12 + 16 * r());
            if (l > 6) Crystals.shard(s, x, c.bot + 4, z, 0.3 * (r() - 0.5), -1, 0.3 * (r() - 0.5), l, 1.4 + l * 0.06, i.realm == Outer.UMBRAL ? 2 : q % 3);
        }
    }

    // ---- bridges

    private static Outer.Island neighbour(Outer o, Outer.Island i, int side) {
        if (i.key <= Long.MIN_VALUE + 20) return null;                // the first ring has none
        int gx = (int) (i.key >> 32), gz = (int) i.key;
        // Store.key mixes z's sign into x, undo it by looking the cell up again
        gx = Math.floorDiv((int) Math.floor(i.x), Outer.CELL);
        gz = Math.floorDiv((int) Math.floor(i.z), Outer.CELL);
        if (rand(gx, side, gz, o.seed + 91) > 0.55) return null;
        return o.island(gx + (side == 0 ? 1 : 0), gz + (side == 1 ? 1 : 0));
    }

    private void bridge(int side) {
        Outer.Island b = neighbour(o, i, side);
        if (b == null) return;
        double len = Math.hypot(b.x - i.x, b.z - i.z), c = (b.x - i.x) / len, d = (b.z - i.z) / len;
        double t0 = -1, t1 = -1;
        for (double t = 0; t < len; t += 1) {                      // last ground of this island, first of the other
            Outer.Col k = o.col((int) Math.floor(i.x + c * t), (int) Math.floor(i.z + d * t));
            if (k.top >= 0 && k.isle == i && k.n < 0.93) t0 = t;
        }
        for (double t = len; t > 0; t -= 1) {
            Outer.Col k = o.col((int) Math.floor(i.x + c * t), (int) Math.floor(i.z + d * t));
            if (k.top >= 0 && k.isle == b && k.n < 0.93) t1 = t;
        }
        if (t0 < 0 || t1 < 0 || t1 - t0 < 24 || t1 - t0 > 330) return;
        double ya = o.top((int) Math.floor(i.x + c * t0), (int) Math.floor(i.z + d * t0)), yb = o.top((int) Math.floor(i.x + c * t1), (int) Math.floor(i.z + d * t1));
        double span = t1 - t0;
        boolean broken = rand(i.id, side, 3, o.seed) < 0.5;
        double gapAt = 0.3 + 0.4 * rand(i.id, side, 4, o.seed), gap = 0.05 + 0.05 * rand(i.id, side, 5, o.seed);
        double bay = 26;
        int bays = Math.max(1, (int) Math.round(span / bay));
        bay = span / bays;
        for (double t = -5; t <= span + 5; t += 0.45) {
            double u = Math.max(0, Math.min(1, t / span));
            double deck = lerp(u, ya, yb) + Math.min(16, span * 0.07) * Math.sin(Math.PI * u);
            double in = t - Math.floor(t / bay) * bay;             // 0 at a pier
            double pier = Math.min(in, bay - in);
            double under = 3 + 11 * Math.pow(Math.max(0, 1 - pier / (bay * 0.5)), 2.2) + (pier < 2.6 ? 9 - pier * 2 : 0);
            for (double w = -4.5; w <= 4.5; w += 0.45) {
                int x = (int) Math.round(i.x + c * (t0 + t) - d * w), z = (int) Math.round(i.z + d * (t0 + t) + c * w);
                double miss = broken ? Math.abs(u - gapAt) - gap : 1;
                if (miss < 0.035 * n3(x / 5.0, w / 3, z / 5.0, 341) + 0.012) continue;
                int y1 = (int) Math.round(deck), aw = (int) Math.round(Math.abs(w));
                for (int y = (int) Math.round(deck - under); y <= y1; y++) {
                    if (y < 2) continue;
                    s.set(x, y, z, y == y1 ? (aw == 0 ? B.CRYING : aw >= 4 ? B.OBSIDIAN : rand(x, y, z, 5) < 0.8 ? B.BRICK : B.PURPUR) : aw >= 4 && y == y1 - 2 ? B.PURPUR : y < y1 - under + 1.6 && pier < 0.9 && aw < 2 ? B.FROG : rand(x, y, z, 6) < 0.1 ? B.PURPUR : B.DBRICK);
                }
                if (aw >= 4 && t > 0 && t < span) {
                    s.set(x, y1 + 1, z, B.DTILE);
                    if (pier < 1.4) for (int y = 2; y <= 6; y++) s.set(x, y1 + y, z, y == 6 ? B.FROG : B.OBSIDIAN);
                }
                for (int y = y1 + 1; y < y1 + 6; y++) if (aw < 4 && o.solid(x, y, z)) s.set(x, y, z, B.AIR);
            }
        }
        note(broken ? "broken_bridge" : "bridge", new int[]{(int) (i.x + c * (t0 + span / 2)), (int) ((ya + yb) / 2 + 8), (int) (i.z + d * (t0 + span / 2))});
        if (broken) for (int q = 0; q < 9; q++) {                    // stones hanging where the middle was
            double t = t0 + span * (gapAt + gap * 2 * (r() - 0.5));
            Shapes.ellipsoid(s, i.x + c * t + 9 * (r() - 0.5), lerp(gapAt, ya, yb) + 6 - 16 * r(), i.z + d * t + 9 * (r() - 0.5), 1 + 1.6 * r(), 1 + 1.2 * r(), 1 + 1.6 * r(), (x, y, z) -> rand(x, y, z, 5) < 0.2 ? B.CRYING : B.DBRICK);
        }
    }
}
