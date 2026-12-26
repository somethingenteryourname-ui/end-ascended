package dev.endascended.design;

import java.util.Arrays;

/** The whole island. Everything is a fixed function of the position, so any chunk can be made on its own, in any order. */
public final class Design {
    private Design() {}

    private static final class Lazy {
        static final Store STORE = make();
    }

    private static Store make() {
        Store s = new Store();
        Sky.islets(s);
        Crystals.scatter(s);
        Flora.scatter(s);
        Sky.voidfalls(s);
        Sky.claws(s);
        Heart.build(s);
        Citadel.build(s);
        Gates.build(s);
        Rift.build(s);
        Sky.ring(s);
        Dragon.build(s);
        return s;
    }

    /** Draws everything once; call early so the first chunk does not wait for it. */
    public static int prepare() {
        return Lazy.STORE.count();
    }

    public static boolean touches(int cx, int cz) {
        int x = (cx << 4) + 8, z = (cz << 4) + 8;
        return (long) x * x + (long) z * z <= (long) (Terrain.REACH + 12) * (Terrain.REACH + 12);
    }

    /** out: 65536 bytes, y*256 + z*16 + x, values are B ordinals (NONE and AIR both mean empty). */
    public static void chunk(int cx, int cz, byte[] out) {
        Arrays.fill(out, (byte) 0);
        Terrain.fill(cx, cz, out);
        byte[][] sections = Lazy.STORE.chunk(cx, cz);
        if (sections == null) return;
        byte air = (byte) B.AIR.ordinal();
        for (int i = 0; i < 16; i++) {
            byte[] sec = sections[i];
            if (sec == null) continue;
            int base = i << 12;
            for (int k = 0; k < 4096; k++) {
                byte v = sec[k];
                if (v == 0) continue;
                out[base + k] = v == air ? 0 : v;
            }
        }
    }
}
