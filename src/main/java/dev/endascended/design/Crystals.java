package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** Glowing crystal shards and clusters. */
public final class Crystals {
    private Crystals() {}

    /** One faceted shard. tint 0 magenta, 1 violet, 2 ice blue. */
    static void shard(Store s, double x, double y, double z, double dx, double dy, double dz, double len, double rad, int tint) {
        double[] n = Shapes.norm(dx, dy, dz);
        double[] u = Math.abs(n[1]) > 0.9 ? Shapes.cross(n, new double[]{1, 0, 0}) : Shapes.cross(n, new double[]{0, 1, 0});
        u = Shapes.norm(u[0], u[1], u[2]);
        double[] v = Shapes.cross(n, u);
        B shell = tint == 0 ? B.MGLASS : tint == 1 ? B.PGLASS : B.LGLASS;
        B inner = tint == 2 ? B.SEA : B.FROG;
        int q = (int) Math.ceil(len + rad + 1);
        double mx = x + n[0] * len / 2, my = y + n[1] * len / 2, mz = z + n[2] * len / 2;
        int ex = (int) Math.ceil(Math.abs(n[0]) * len / 2 + rad + 1), ey = (int) Math.ceil(Math.abs(n[1]) * len / 2 + rad + 1), ez = (int) Math.ceil(Math.abs(n[2]) * len / 2 + rad + 1);
        for (int iy = (int) my - ey; iy <= my + ey; iy++) {
            for (int iz = (int) mz - ez; iz <= mz + ez; iz++) {
                for (int ix = (int) mx - ex; ix <= mx + ex; ix++) {
                    double px = ix - x, py = iy - y, pz = iz - z;
                    double t = (px * n[0] + py * n[1] + pz * n[2]) / len;
                    if (t < -0.12 || t > 1) continue;
                    double a = px * u[0] + py * u[1] + pz * u[2], b = px * v[0] + py * v[1] + pz * v[2];
                    double hex = Math.max(Math.abs(a), Math.abs(a) * 0.5 + Math.abs(b) * 0.866);
                    double r = t > 0.62 ? rad * (1 - t) / 0.38 : rad * (0.78 + 0.22 * t / 0.62);
                    if (hex > Math.max(r, 0.45)) continue;
                    B m = hex > r - 1.0 || t > 0.9 ? (rand(ix, iy, iz, 121) < 0.16 ? B.AMETHYST : shell) : hex > r - 2.1 ? B.PGLASS : inner;
                    if (rad < 1.7 && hex < 0.6 && t < 0.75) m = inner;
                    s.set(ix, iy, iz, m);
                }
            }
        }
    }

    /** Several shards bursting out of the ground. */
    static void cluster(Store s, double x, double y, double z, double size, int seed, boolean down) {
        int n = 5 + (int) (size / 5);
        int tint = rand(seed, 0, 0, 131) < 0.24 ? 2 : (int) (rand(seed, 1, 0, 131) * 2);
        for (int i = 0; i < n; i++) {
            double a = rand(seed, i, 1, 132) * Math.PI * 2;
            double lean = i == 0 ? 0.12 : 0.35 + 0.75 * rand(seed, i, 2, 132);
            double len = i == 0 ? size : size * (0.35 + 0.4 * rand(seed, i, 3, 132));
            double off = i == 0 ? 0 : size * 0.12;
            double ox = Math.cos(a) * off, oz = Math.sin(a) * off;
            shard(s, x + ox, y - (down ? -2 : 2), z + oz, Math.cos(a) * lean, down ? -1 : 1, Math.sin(a) * lean, len, Math.max(1, len * 0.115), i % 4 == 3 ? 1 : tint);
        }
    }

    static void scatter(Store s) {
        // fields of crystals on the high ground
        for (int gx = -13; gx <= 13; gx++) {
            for (int gz = -13; gz <= 13; gz++) {
                int cell = 24;
                int x = gx * cell + (int) (rand(gx, 1, gz, 141) * cell), z = gz * cell + (int) (rand(gx, 2, gz, 141) * cell);
                double r = Math.hypot(x, z);
                if (r < 122 || Terrain.inCitadel(x, z) || (x > 60 && x < 160 && Math.abs(z) < 34)) continue;
                double p = rand(gx, 3, gz, 141);
                int top = Terrain.top(x, z);
                if (top < 0) continue;
                if (p < 0.42) {
                    double size = 6 + 10 * rand(gx, 4, gz, 141);
                    if (p < 0.07) size = 24 + 14 * rand(gx, 5, gz, 141);
                    cluster(s, x, top, z, size, gx * 97 + gz * 13, false);
                }
            }
        }
        // giants on the rim and under the island
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2 / 16 + (rand(i, 0, 0, 142) - 0.5) * 0.3;
            double c = Math.cos(a), q = Math.sin(a);
            double e = Terrain.edge(c * 230, q * 230);
            double r = e * 0.93;
            int x = (int) (c * r), z = (int) (q * r);
            int top = Terrain.top(x, z);
            if (top > 0 && !Terrain.inCitadel(x, z)) {
                double len = 26 + 20 * rand(i, 1, 0, 142);
                shard(s, x, top - 4, z, c * 0.75, 1, q * 0.75, len, 2.6 + len * 0.07, i % 3);
                shard(s, x + 4 * q, top - 3, z - 4 * c, c * 1.3 - 0.4 * q, 1, q * 1.3 + 0.4 * c, len * 0.55, 2.4, 1);
            }
            double rr = e * (0.35 + 0.45 * rand(i, 2, 0, 142));
            int ux = (int) (c * rr), uz = (int) (q * rr);
            double b = Terrain.bottom(ux, uz, rr / e);
            shard(s, ux, b + 5, uz, c * 0.25, -1, q * 0.25, Math.min(26, b + 1), 2.6, (i + 1) % 3);
        }
    }
}
