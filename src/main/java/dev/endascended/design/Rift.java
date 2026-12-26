package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** The canyon every traveller lands in: landing court, stair to the arena, and a great sealed eye behind you. */
public final class Rift {
    private Rift() {}

    static void build(Store s) {
        // floor
        for (int x = 63; x <= 146; x++) {
            double half = Terrain.riftHalfWidth(x) + 4;
            int f = (int) Terrain.riftFloor(x);
            for (int z = (int) -half; z <= half; z++) {
                int a = Math.abs(z);
                boolean stair = x < 91 && a <= 5;
                boolean riser = stair && x % 2 == 0;
                B b = a == 0 && !stair ? B.CRYING : a == 6 ? B.OBSIDIAN : riser ? B.BRICK_STAIR_W : stair && a <= 1 ? B.PURPUR : rand(x, 0, z, 251) < 0.7 ? B.BRICK : B.PURPUR;
                double c = Math.hypot(x - 100, z);
                if (Math.abs(c - 8) < 0.6) b = B.CRYING;
                else if (Math.abs(c - 6) < 0.6) b = B.OBSIDIAN;
                s.set(x, f, z, b);
                s.set(x, f - 1, z, B.BRICK);
            }
            if (x < 91) for (int k = -1; k <= 1; k += 2) {
                s.set(x, f + 1, k * 6, B.DTILE);
                s.set(x, f, k * 6, B.DTILE);
                // neat side walls where the stair cuts into the arena floor
                if (x < 76) for (int y = f + 1; y <= Terrain.ARENA; y++) for (int w = 7; w <= 9; w++) s.set(x, y, k * w, w == 7 ? (x % 5 == 0 ? B.CRYING : B.OBSIDIAN) : B.BRICK);
            }
        }
        for (int k = -1; k <= 1; k += 2) {
            Citadel.brazier(s, 72, Terrain.ARENA + 1, k * 11, 4);
            Citadel.brazier(s, 106, 49, k * 9, 4);
            Citadel.brazier(s, 118, 49, k * 9, 4);
            Crystals.cluster(s, 124, 50, k * 14, 17, 700 + k, false);
            Crystals.cluster(s, 102, 60, k * 19, 11, 710 + k, false);
        }
        // the eye at the closed end of the canyon
        for (int z = -14; z <= 14; z++) {
            for (int y = 49; y <= 80; y++) {
                double r = Math.hypot(z, (y - 62) * 0.95);
                if (r > 13) continue;
                double lid = Math.abs(z) / 11.0;
                double open = 7.5 * (1 - lid * lid);
                double ay = Math.abs(y - 62);
                B b;
                if (r > 11) b = ((int) Math.floor((Math.atan2(y - 62, z) + Math.PI) * 5) & 1) == 0 ? B.CRYING : B.OBSIDIAN;
                else if (ay > open) b = B.OBSIDIAN;
                else if (Math.abs(z) < 1.2 + 0.4 * (1 - ay / 7)) b = B.BLACK;
                else if (r < 6) b = B.MGLASS;
                else b = B.PGLASS;
                int x = 131;
                s.set(x, y, z, b);
                s.set(x + 1, y, z, b == B.MGLASS || b == B.PGLASS ? B.FROG : B.OBSIDIAN);
                s.set(x + 2, y, z, B.OBSIDIAN);
                for (int q = 1; q < 6; q++) if (y > 48 && r < 12) s.set(x - q, y, z, B.AIR);
            }
        }
    }
}
