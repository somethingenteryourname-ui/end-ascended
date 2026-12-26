package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** Twenty standing rings around the arena, one on each spot where the game opens an end gateway. */
public final class Gates {
    private Gates() {}

    static void build(Store s) {
        for (int i = 0; i < 20; i++) {
            double a = 2 * (-Math.PI + 0.15707963267948966 * i);
            int x = (int) Math.floor(96 * Math.cos(a)), z = (int) Math.floor(96 * Math.sin(a));
            boolean west = x < -90, east = x > 90;
            double c = Math.cos(a), d = Math.sin(a);
            int seed = i;
            double rad = 6.3;
            for (int k = 0; k < 220; k++) {
                double t = k * 2 * Math.PI / 220;
                for (double w = -1.4; w <= 1.4; w += 0.35) {
                    for (double q = 0; q <= 2.0; q += 0.5) {
                        double u = Math.cos(t) * (rad + q), v = Math.sin(t) * (rad + q);
                        int px = (int) Math.round(x - d * u + c * w), py = (int) Math.round(75 + v), pz = (int) Math.round(z + c * u + d * w);
                        int seg = (int) Math.floor(t * 16 / (2 * Math.PI) + 0.25);
                        double in = t * 16 / (2 * Math.PI) + 0.25 - seg;
                        B b = q < 0.6 ? (in < 0.5 ? B.CRYING : B.OBSIDIAN) : in < 0.24 ? B.OBSIDIAN : rand(seg, seed, 0, 241) < 0.3 ? B.PURPUR : B.BRICK;
                        s.set(px, py, pz, b);
                    }
                }
            }
            // seven locks around the rim
            for (int k = 0; k < 7; k++) {
                double t = Math.PI / 2 + (k - 3) * 0.62;
                double u = Math.cos(t) * (rad + 2.6), v = Math.sin(t) * (rad + 2.6);
                Shapes.ellipsoid(s, x - d * u, 75 + v, z + c * u, 1.3, 1.3, 1.3, (px, py, pz) -> k3(px, py, pz) ? B.FROG : B.MGLASS);
            }
            // footing: two feet, or chains for the one floating over the canyon
            if (!east) {
                for (int side = -1; side <= 1; side += 2) {
                    double u = side * 7.6;
                    double fx = x - d * u, fz = z + c * u;
                    int g = (int) Math.min(Terrain.ARENA + 4, Math.max(Terrain.ARENA, Terrain.top((int) fx, (int) fz)));
                    if (west) g = Terrain.ARENA;
                    Shapes.limb(s, fx, g - 3, fz, 3.1, x - d * side * 7, 73, z + c * side * 7, 1.3, (px, py, pz) -> rand(px, py, pz, 242) < 0.2 ? B.OBSIDIAN : B.DBRICK);
                }
            }
            // keep the middle open for the gateway itself, and for walking through
            int lo = west ? Terrain.ARENA + 1 : 70;
            for (int k = -40; k <= 40; k++) for (int y = lo; y <= 80; y++) for (int w = -2; w <= 2; w++) {
                double u = k / 8.0;
                if (u * u + (y - 75.0) * (y - 75.0) > 26 && !(west && y < 74 && Math.abs(u) < 5)) continue;
                s.set((int) Math.round(x - d * u + c * w), y, (int) Math.round(z + c * u + d * w), B.AIR);
            }
        }
    }

    private static boolean k3(int x, int y, int z) {
        return rand(x, y, z, 243) < 0.5;
    }
}
