package dev.endascended.design;

import static dev.endascended.design.Noise.*;

import java.util.List;

/** The colossus: a dragon the size of a mountain, perched on the citadel and staring down into the arena. */
public final class Dragon {
    private Dragon() {}

    private static B scale(int x, int y, int z) {
        double ridge = n3(x / 5.0, y / 3.2, z / 5.0, 151);
        double vein = Math.abs(n3(x / 9.0, y / 9.0, z / 9.0, 152));
        if (vein < 0.022) return B.CRYING;
        if (ridge > 0.28) return B.DTILE;
        if (ridge < -0.30) return B.OBSIDIAN;
        return rand(x, y, z, 153) < 0.35 ? B.BLACKSTONE : B.BLACK;
    }

    private static B belly(int x, int y, int z) {
        return Math.floorMod(y, 3) == 0 ? B.AMETHYST : B.PURPUR;
    }

    private static B horn(int x, int y, int z) {
        return Math.floorMod(x + y, 4) == 0 ? B.CALCITE : B.BONE;
    }

    private static final double[][] SPINE = {
            {-170, 128, 0, 9.5}, {-158, 131, 0, 12.5}, {-144, 136, 0, 13.5}, {-133, 145, 0, 12.5}, {-127, 157, 0, 10.2},
            {-124, 169, 0, 8.8}, {-119, 179, 0, 7.9}, {-111, 183, 0, 7.4}, {-103, 178, 0, 7.6}, {-98, 171, 0, 7.6}};

    private static final double[][] TAIL = {
            {-168, 128, 0, 9.5}, {-182, 125, 3, 8.2}, {-196, 116, 14, 7}, {-202, 106, 34, 6}, {-197, 98, 56, 5.2},
            {-180, 93, 72, 4.6}, {-158, 89, 80, 4}, {-138, 86, 84, 3.4}, {-119, 84, 82, 2.8}, {-106, 81, 70, 2.1}, {-104, 80, 57, 1.4}};

    static void build(Store s) {
        wing(s, 1);
        wing(s, -1);
        List<double[]> tail = Shapes.curve(TAIL);
        Shapes.tube(s, tail, Dragon::scale);
        spikes(s, tail, 5, 3.6, 1.5);
        // tail blade
        for (int k = -1; k <= 1; k += 2) {
            Shapes.triangle(s, v(-104, 80, 59), v(-107, 82, 41), v(-105 + k * 7, 81, 50), 1.6, (x, y, z) -> rand(x, y, z, 5) < 0.2 ? B.CRYING : B.AMETHYST);
        }
        for (int side = -1; side <= 1; side += 2) legs(s, side);

        List<double[]> spine = Shapes.curve(SPINE);
        Shapes.tube(s, spine, Dragon::scale);
        // glowing ribs and pale belly plates: the front/lower side of neck and chest
        for (int i = 0; i < spine.size(); i++) {
            double[] p = spine.get(i);
            double[] q = spine.get(Math.min(spine.size() - 1, i + 1)), o = spine.get(Math.max(0, i - 1));
            double[] t = Shapes.norm(q[0] - o[0], q[1] - o[1], 0);
            double fx = t[1], fy = -t[0];                               // forward/down side of the curve
            for (double w = -0.62; w <= 0.62; w += 0.04) {
                double a = w * Math.PI / 2;
                double c = Math.cos(a) * p[3], d = Math.sin(a) * p[3];
                int x = (int) Math.round(p[0] + fx * c), y = (int) Math.round(p[1] + fy * c), z = (int) Math.round(p[2] + d);
                int band = i % 6;
                B b = Math.abs(w) > 0.52 ? B.CRYING : band == 0 ? B.FROG : band == 1 ? B.MGLASS : belly(x, i, z);
                s.set(x, y, z, b);
                if (band == 0) s.set((int) Math.round(p[0] + fx * (c - 1)), (int) Math.round(p[1] + fy * (c - 1)), z, B.FROG);
            }
        }
        spikes(s, spine, 5, 6.5, 2.2);
        head(s);
    }

    private static double[] v(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    private static void spikes(Store s, List<double[]> c, int every, double size, double base) {
        for (int i = 2; i < c.size() - 2; i += every) {
            double[] p = c.get(i), q = c.get(i + 1), o = c.get(i - 1);
            double[] t = Shapes.norm(q[0] - o[0], q[1] - o[1], q[2] - o[2]);
            // up, made square to the body direction
            double d = t[1];
            double[] up = Shapes.norm(-t[0] * d, 1 - t[1] * d, -t[2] * d);
            if (up[1] < 0.02) continue;
            double r = p[3];
            double h = size * (0.45 + 0.55 * Math.min(1, r / 9)) * (i % (every * 2) == 2 ? 1 : 0.7);
            double[] tip = {p[0] + up[0] * (r + h) - t[0] * h * 0.5, p[1] + up[1] * (r + h) - t[1] * h * 0.5, p[2] + up[2] * (r + h) - t[2] * h * 0.5};
            Shapes.limb(s, p[0] + up[0] * (r - 1), p[1] + up[1] * (r - 1), p[2] + up[2] * (r - 1), base * (0.5 + 0.5 * Math.min(1, r / 9)),
                    tip[0], tip[1], tip[2], 0.55, (x, y, z) -> rand(x, y, z, 5) < 0.12 ? B.MGLASS : B.AMETHYST);
        }
    }

    private static void legs(Store s, int k) {
        // front legs: shoulder, elbow, claws hooked over the front wall of the keep
        Shapes.Mat m = Dragon::scale;
        Shapes.limb(s, -137, 141, k * 10, 7.5, -141, 131, k * 19, 5.6, m);
        Shapes.limb(s, -141, 131, k * 19, 5.6, -126, 124, k * 17, 4.2, m);
        Shapes.ellipsoid(s, -123, 122.5, k * 17, 5.4, 3, 5, m);
        for (int i = -1; i <= 1; i++) {
            double z = k * 17 + i * 3.8;
            Shapes.limb(s, -121, 123, z, 1.9, -116.5, 120.5, z, 1.5, m);
            Shapes.limb(s, -116.5, 120.5, z, 1.4, -115.5, 113.5, z, 0.6, Dragon::horn);
        }
        // hind legs, crouching
        Shapes.ellipsoid(s, -160, 130, k * 13, 11, 9.5, 6.5, m);
        Shapes.limb(s, -152, 127, k * 17, 5.6, -164, 122, k * 19, 4.2, m);
        Shapes.ellipsoid(s, -157, 121.5, k * 18, 8, 2.6, 4.6, m);
        for (int i = -1; i <= 1; i++) Shapes.limb(s, -150, 122, k * 18 + i * 3.4, 1.4, -145, 121, k * 18 + i * 3.6, 0.7, Dragon::horn);
    }

    // the head is modelled around (-92, 168) and then scaled up and set back on the neck
    private static final double S = 1.36;

    private static double hx(double x) {
        return (x + 92) * S - 98.5;
    }

    private static double hy(double y) {
        return (y - 168) * S + 171;
    }

    private static void limb(Store s, double ax, double ay, double az, double ra, double bx, double by, double bz, double rb, Shapes.Mat m) {
        Shapes.limb(s, hx(ax), hy(ay), az * S, ra * S, hx(bx), hy(by), bz * S, rb * S, m);
    }

    private static void ball(Store s, double x, double y, double z, double rx, double ry, double rz, Shapes.Mat m) {
        Shapes.ellipsoid(s, hx(x), hy(y), z * S, rx * S, ry * S, rz * S, m);
    }

    private static void tube(Store s, double[][] p, Shapes.Mat m) {
        double[][] q = new double[p.length][];
        for (int i = 0; i < p.length; i++) q[i] = new double[]{hx(p[i][0]), hy(p[i][1]), p[i][2] * S, p[i][3] * S};
        Shapes.tube(s, Shapes.curve(q), m);
    }

    private static void head(Store s) {
        Shapes.Mat m = Dragon::scale;
        // skull, brow and long upper jaw, looking down at the arena
        ball(s, -91, 168, 0, 9.5, 7, 7.8, m);
        limb(s, -88, 168, 0, 6.6, -74, 160.5, 0, 4.2, m);
        limb(s, -74, 160.5, 0, 4.2, -67.5, 157, 0, 3.4, m);
        ball(s, -68, 159.4, 2.2, 2.6, 2, 1.9, m);
        ball(s, -68, 159.4, -2.2, 2.6, 2, 1.9, m);
        for (int k = -1; k <= 1; k += 2) limb(s, -95, 173, k * 5.5, 2.6, -80, 168.6, k * 4.6, 1.7, (x, y, z) -> B.DTILE);
        // lower jaw, wide open
        limb(s, -90, 161, 0, 5, -82, 150.5, 0, 3.6, m);
        limb(s, -82, 150.5, 0, 3.6, -73, 144, 0, 2.5, m);
        // fire building up in the throat
        ball(s, -84, 159, 0, 5, 4.2, 3.6, (x, y, z) -> rand(x, y, z, 5) < 0.55 ? B.FROG : B.MGLASS);
        limb(s, -84, 158, 0, 2.6, -75, 151, 0, 1.2, (x, y, z) -> rand(x, y, z, 6) < 0.5 ? B.FROG : B.MGLASS);
        // teeth
        for (int i = 0; i < 8; i++) {
            double t = i / 7.0;
            for (int k = -1; k <= 1; k += 2) {
                double ux = lerp(t, -84, -67), uy = lerp(t, 162, 154.8), uz = k * lerp(t, 5.2, 2.6);
                double l = i == 6 ? 5 : i % 2 == 0 ? 3.4 : 2.2;
                limb(s, ux, uy, uz, 0.95, ux + 0.3, uy - l, uz, 0.45, (x, y, z) -> B.CALCITE);
                double lx = lerp(t, -84, -73), ly = lerp(t, 154.5, 146), lz = k * lerp(t, 4, 2);
                double h = i == 6 ? 4.4 : i % 2 == 0 ? 2.8 : 1.8;
                limb(s, lx, ly, lz, 0.9, lx + 0.8, ly + h, lz, 0.45, (x, y, z) -> B.CALCITE);
            }
        }
        for (int k = -1; k <= 1; k += 2) {
            // eyes
            ball(s, -82.6, 167.6, k * 5.6, 3.3, 1.9, 2.1, (x, y, z) -> B.FROG);
            limb(s, -82.4, 166, k * 7.5, 0.6, -82.0, 169.4, k * 7.5, 0.6, (x, y, z) -> B.OBSIDIAN);
            limb(s, -90, 172.6, k * 7, 1.7, -80, 170.6, k * 6.4, 1.1, (x, y, z) -> B.OBSIDIAN);
            // great horns
            double[][] h = {{-95, 173, k * 5, 3}, {-103, 181, k * 9, 2.7}, {-113, 189, k * 13, 2.2}, {-122, 199, k * 14, 1.5}, {-126, 209, k * 12, 0.6}};
            tube(s, (h), Dragon::horn);
            double[][] h2 = {{-94, 167, k * 7, 2}, {-101, 168, k * 13, 1.7}, {-109, 173, k * 17, 1.2}, {-114, 180, k * 18, 0.5}};
            tube(s, (h2), Dragon::horn);
            double[][] h3 = {{-91, 161, k * 6, 1.6}, {-97, 157, k * 10, 1.2}, {-103, 157, k * 13, 0.5}};
            tube(s, (h3), Dragon::horn);
        }
        for (int i = 0; i < 4; i++) limb(s, -92 - i * 4, 174 + i, 0, 1.4, -98 - i * 4, 181 + i * 1.2 - i * i * 0.2, 0, 0.5, (x, y, z) -> B.AMETHYST);
        limb(s, -76, 146, 0, 1.1, -75, 139, 0, 0.5, Dragon::horn);
        limb(s, -71, 161, 0, 1.7, -68.5, 169, 0, 0.5, Dragon::horn);
    }

    private static void wing(Store s, int k) {
        double[] shoulder = {-142, 147, k * 9}, elbow = {-154, 176, k * 36}, wrist = {-141, 206, k * 62};
        double[][] tips = {{-128, 222, k * 113}, {-140, 188, k * 126}, {-152, 153, k * 118}, {-160, 126, k * 92}, {-163, 116, k * 58}};
        double[][] knuckle = {{-133, 222, k * 86}, {-139, 204, k * 98}, {-147, 184, k * 96}, {-153, 163, k * 82}, {-157, 146, k * 60}};
        // skin between the fingers
        for (int f = 0; f < tips.length - 1; f++) skin(s, wrist, knuckle[f], tips[f], wrist, knuckle[f + 1], tips[f + 1], 0.24, f);
        double[] flankMid = {-158, 142, k * 26}, flank = {-168, 122, k * 12};
        skin(s, wrist, knuckle[4], tips[4], elbow, flankMid, flank, 0.20, 5);
        skin(s, wrist, mid(wrist, elbow), elbow, wrist, mid(wrist, flankMid), flankMid, 0, 6);
        skin(s, elbow, mid(elbow, shoulder), shoulder, elbow, mid(elbow, flankMid), flankMid, 0, 7);
        // bones on top
        Shapes.Mat m = Dragon::scale;
        Shapes.tube(s, Shapes.curve(new double[][]{{-140, 143, k * 7, 7}, {-148, 160, k * 21, 5.4}, {elbow[0], elbow[1], elbow[2], 4.8}, {-150, 193, k * 48, 4.0}, {wrist[0], wrist[1], wrist[2], 4.2}}), m);
        for (int f = 0; f < tips.length; f++) {
            double[] a = wrist, b = knuckle[f], c = tips[f];
            Shapes.tube(s, Shapes.curve(new double[][]{{a[0], a[1], a[2], 2.9}, {b[0], b[1], b[2], 2.0}, {c[0], c[1], c[2], 0.7}}), m);
        }
        // wrist claw
        Shapes.tube(s, Shapes.curve(new double[][]{{-140, 208, k * 62, 2.4}, {-131, 218, k * 60, 1.8}, {-120, 222, k * 58, 0.6}}), Dragon::horn);
    }

    private static double[] mid(double[] a, double[] b) {
        return new double[]{(a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2};
    }

    private static double bez(double a, double b, double c, double t) {
        // passes through b at t = 0.5
        double q = 2 * b - (a + c) / 2;
        return (1 - t) * (1 - t) * a + 2 * (1 - t) * t * q + t * t * c;
    }

    /** Wing skin between two bent fingers, with a scalloped torn edge and glowing veins. */
    private static void skin(Store s, double[] a0, double[] a1, double[] a2, double[] b0, double[] b1, double[] b2, double scallop, int id) {
        double len = Math.max(Shapes.norm3(a0) == null ? 0 : dist(a0, a1) + dist(a1, a2), dist(b0, b1) + dist(b1, b2));
        double wide = Math.max(dist(a2, b2), Math.max(dist(a1, b1), dist(a0, b0)));
        int nt = (int) (len * 2.2), nu = Math.max(4, (int) (wide * 2.2));
        for (int j = 0; j <= nu; j++) {
            double u = j / (double) nu;
            double end = 1 - scallop * Math.pow(Math.sin(Math.PI * u), 0.8);
            for (int i = 0; i <= nt; i++) {
                double t = i / (double) nt;
                if (t > end) break;
                double sag = 3.2 * Math.sin(Math.PI * u) * Math.sin(Math.PI * Math.min(1, t));
                double x = lerp(u, bez(a0[0], a1[0], a2[0], t), bez(b0[0], b1[0], b2[0], t)) - sag;
                double y = lerp(u, bez(a0[1], a1[1], a2[1], t), bez(b0[1], b1[1], b2[1], t));
                double z = lerp(u, bez(a0[2], a1[2], a2[2], t), bez(b0[2], b1[2], b2[2], t));
                int ix = (int) Math.round(x), iy = (int) Math.round(y), iz = (int) Math.round(z);
                // holes torn near the edge
                if (scallop > 0 && t > 0.55 * end && n3(iy / 6.0, iz / 6.0, id, 161) > 0.44) continue;
                double vein = Math.abs(n3(iy / 11.0, iz / 11.0, id * 3.7, 162));
                B b;
                if (vein < 0.030) b = B.CRYING;
                else if (t > end - 0.035 && scallop > 0) b = B.BLACK;
                else {
                    double g = t / end + 0.22 * n3(iy / 8.0, iz / 8.0, id, 163) + 0.12 * (rand(iy, iz, id, 164) - 0.5);
                    b = g < 0.30 ? B.BLACK : g < 0.55 ? B.PURPLE : g < 0.80 ? B.PGLASS : B.MGLASS;
                }
                s.set(ix, iy, iz, b);
            }
        }
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt(Shapes.sq(a[0] - b[0]) + Shapes.sq(a[1] - b[1]) + Shapes.sq(a[2] - b[2]));
    }
}
