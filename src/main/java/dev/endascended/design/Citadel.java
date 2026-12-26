package dev.endascended.design;

import static dev.endascended.design.Noise.*;

/** The black-roofed citadel in the west: keep, towers, curtain wall, grand stair and throne hall. */
public final class Citadel {
    private Citadel() {}

    static final int G = Terrain.TERRACE;
    /** Loot chests: x, y, z. The game side fills them. */
    static final int ROOF = 120;

    private static B wall(int x, int y, int z) {
        double p = rand(x, y, z, 171);
        double worn = n3(x / 9.0, y / 9.0, z / 9.0, 172);
        if (y % 12 == 6) return B.BRICK;
        if (worn > 0.32) return p < 0.6 ? B.PILLAR : B.PURPUR;
        return p < 0.06 ? B.PILLAR : B.PURPUR;
    }

    private static B dark(int x, int y, int z) {
        return rand(x, y, z, 173) < 0.75 ? B.DTILE : B.DBRICK;
    }

    static void build(Store s) {
        foundation(s);
        curtain(s);
        tower(s, -122, 33, 7, G, 122, 26);
        tower(s, -122, -33, 7, G, 122, 26);
        tower(s, -134, 54, 8, G, 108, 28);
        tower(s, -134, -54, 8, G, 108, 28);
        tower(s, -182, 34, 9, G, 126, 34);
        tower(s, -182, -34, 9, G, 126, 34);
        tower(s, -160, -72, 7, G, 100, 24);
        tower(s, -186, -62, 6, G, 92, 20);
        tower(s, -112, 72, 6, G, 94, 20);
        tower(s, -112, -72, 6, G, 94, 20);
        bridge(s, -122, 33, -134, 54, 100);
        bridge(s, -122, -33, -134, -54, 100);
        bridge(s, -134, -54, -160, -72, 94);
        keep(s);
        hall(s);
        approach(s);
    }

    private static void foundation(Store s) {
        // level paved court
        for (int x = -204; x <= -112; x++) {
            for (int z = -80; z <= 80; z++) {
                double e = Math.max(Math.abs(x + 158) / 47.0, Math.abs(z) / 80.0);
                double round = Math.hypot(Math.max(0, Math.abs(x + 158) - 30) / 18.0, Math.max(0, Math.abs(z) - 60) / 21.0);
                if (e > 1 || round > 1) continue;
                int t = Terrain.top(x, z);
                if (t < 60) continue;
                for (int y = Math.min(t, G) - 1; y <= G; y++) s.set(x, y, z, y < G ? B.BRICK : paving(x, z));
                for (int y = G + 1; y <= G + 14; y++) s.set(x, y, z, B.AIR);
            }
        }
    }

    private static B paving(int x, int z) {
        int a = Math.floorMod(x, 8), b = Math.floorMod(z, 8);
        if (a == 0 && b == 0) return B.CRYING;
        if (a == 0 || b == 0) return B.OBSIDIAN;
        if (Math.abs(a - 4) + Math.abs(b - 4) <= 1) return B.PURPUR;
        return rand(x, 0, z, 174) < 0.85 ? B.BRICK : B.END_STONE;
    }

    private static void curtain(Store s) {
        int[][] p = {{-112, -72}, {-112, -40}, {-112, -16}, {-112, 16}, {-112, 40}, {-112, 72}};
        for (int i = 0; i < 5; i++) if (i != 2) wallRun(s, p[i][0], p[i][1], p[i + 1][0], p[i + 1][1], G + 13);
        wallRun(s, -112, 72, -134, 78, G + 13);
        wallRun(s, -112, -72, -160, -72, G + 13);
        // gate towers of the outer wall
        for (int k = -1; k <= 1; k += 2) tower(s, -112, k * 17, 5, G, G + 22, 14);
        // outer gate arch
        for (int z = -13; z <= 13; z++) {
            for (int y = G + 1; y <= G + 21; y++) {
                double open = pointed(Math.abs(z), 9, 8);
                boolean hole = y - G <= open;
                for (int x = -114; x <= -110; x++) {
                    if (hole) s.set(x, y, z, B.AIR);
                    else if (y <= G + 18 || (Math.floorMod(z, 4) < 2 && y <= G + 20)) {
                        s.set(x, y, z, y - G - open < 1.6 && open > 0 ? (x == -112 ? B.FROG : B.DTILE) : wall(x, y, z));
                    }
                }
            }
        }
        for (int z = -9; z <= 9; z += 3) for (int y = G + 18; y > G + 18 - 3 - (z % 2 == 0 ? 2 : 0); y--) if (s.get(-112, y, z) == B.AIR) s.set(-112, y, z, B.OBSIDIAN);
    }

    /** Height of a pointed gothic arch at distance d from its middle. */
    static double pointed(double d, double half, double spring) {
        if (d > half) return -1;
        double r = half * 1.6;
        double c = r - half;
        return spring + Math.sqrt(Math.max(0, r * r - (d + c) * (d + c)));
    }

    private static void wallRun(Store s, int x0, int z0, int x1, int z1, int top) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        int n = (int) (len * 2);
        double nx = -(z1 - z0) / len, nz = (x1 - x0) / len;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            for (double w = -2; w <= 2; w += 0.5) {
                int x = (int) Math.round(lerp(t, x0, x1) + nx * w), z = (int) Math.round(lerp(t, z0, z1) + nz * w);
                int along = (int) (t * len);
                int lo = Math.max(1, Math.min(G, Terrain.top(x, z)) - 3);
                for (int y = lo; y <= top; y++) s.set(x, y, z, y >= top - 1 && y < top ? B.BRICK : wall(x, y, z));
                boolean outer = Math.abs(w) >= 1.75;
                if (outer) {
                    if (along % 4 < 2) {
                        s.set(x, top + 1, z, B.DTILE);
                        s.set(x, top + 2, z, B.DTILE_SLAB);
                    } else s.set(x, top + 1, z, B.DTILE_SLAB);
                    if (along % 10 == 5) for (int y = G + 4; y <= G + 9; y++) s.set(x, y, z, B.MGLASS);
                }
                if (along % 10 == 5 && Math.abs(w) < 1.3) for (int y = G + 4; y <= G + 9; y++) s.set(x, y, z, B.FROG);
            }
        }
    }

    static void tower(Store s, int cx, int cz, int r, int y0, int y1, int roof) {
        int rr = r + 2;
        for (int dx = -rr - 2; dx <= rr + 2; dx++) {
            for (int dz = -rr - 2; dz <= rr + 2; dz++) {
                int x = cx + dx, z = cz + dz;
                double d = Math.sqrt(dx * dx + dz * dz);
                double ang = Math.atan2(dz, dx);
                int sector = Math.floorMod((int) Math.floor((ang + Math.PI) / (Math.PI / 4) + 0.5), 8);
                double off = Math.abs(wrap(ang - (sector * Math.PI / 4 - Math.PI))) * d;      // sideways distance from the sector's middle
                boolean buttress = d > r - 0.5 && d < r + 2.1 && sector % 2 == 1 && off < 1.1;
                for (int y = y0 - 8; y <= y1; y++) {
                    double flare = y > y1 - 5 ? (y - (y1 - 5)) * 0.45 : y < y0 + 4 ? (y0 + 4 - y) * 0.3 : 0;
                    double rad = r + 0.4 + Math.min(flare, 2.1);
                    if (d <= rad) {
                        boolean shell = d > r - 1.7;
                        if (!shell && y > y0 && y < y1 - 1) {
                            s.set(x, y, z, (y - y0) % 14 == 0 ? B.DTILE : B.AIR);
                            if ((y - y0) % 14 == 1 && d < 1.2) s.set(x, y, z, B.FROG);
                            continue;
                        }
                        B b = wall(x, y, z);
                        if (y >= y1 - 5) b = y == y1 - 5 || y == y1 ? B.BRICK : B.DTILE;
                        if (y <= y0 + 2) b = B.DBRICK;
                        int fy = Math.floorMod(y - y0, 14);
                        if (shell && y < y1 - 6 && y > y0 + 4 && sector % 2 == 0 && fy >= 4 && fy <= 11) {
                            double half = fy == 11 ? 0.4 : 1.3;
                            if (off < half) b = d > r - 0.6 ? B.MGLASS : B.FROG;
                            else if (off < half + 1) b = B.BRICK;
                        }
                        s.set(x, y, z, b);
                    } else if (buttress && y < y1 - 6 - (int) ((d - r) * 6)) {
                        s.set(x, y, z, B.DBRICK);
                    }
                }
                // battlements
                double rim = r + 2.4;
                if (d <= rim && d > rim - 1.3) {
                    int m = (int) Math.floor((ang + Math.PI) * 16 / (2 * Math.PI));
                    s.set(x, y1 + 1, z, B.DTILE);
                    if (m % 2 == 0) s.set(x, y1 + 2, z, B.DTILE);
                }
                // steep, slightly hollow-curved roof with glowing ribs
                for (int h = 0; h <= roof; h++) {
                    double t = h / (double) roof;
                    double rad = (r + 0.8) * Math.pow(1 - t, 1.25);
                    if (d <= rad && (d > rad - 2.2 || h == 0)) {
                        boolean rib = sector % 2 == 0 && off < 0.6 && d > rad - 1.1;
                        s.set(x, y1 + 1 + h, z, rib ? (h % 5 == 2 ? B.FROG : B.CRYING) : dark(x, y1 + h, z));
                    } else if (d <= rad) s.set(x, y1 + 1 + h, z, B.AIR);
                }
            }
        }
        int tip = y1 + roof;
        for (int y = tip; y < tip + 4; y++) s.set(cx, y, cz, B.OBSIDIAN);
        s.set(cx, tip + 4, cz, B.FROG);
        s.set(cx + 1, tip + 4, cz, B.MGLASS);
        s.set(cx - 1, tip + 4, cz, B.MGLASS);
        s.set(cx, tip + 4, cz + 1, B.MGLASS);
        s.set(cx, tip + 4, cz - 1, B.MGLASS);
        s.set(cx, tip + 5, cz, B.MGLASS);
        s.set(cx, tip + 6, cz, B.ROD_UP);
    }

    static double wrap(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    private static void bridge(Store s, int x0, int z0, int x1, int z1, int y) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        double nx = -(z1 - z0) / len, nz = (x1 - x0) / len;
        for (int i = 0; i <= len * 2; i++) {
            double t = i / (len * 2);
            double d = t * len;
            if (d < 7.5 || d > len - 8) continue;
            double arch = 7 * Math.pow(Math.abs(2 * t - 1), 2);
            for (double w = -2; w <= 2; w += 0.5) {
                int x = (int) Math.round(lerp(t, x0, x1) + nx * w), z = (int) Math.round(lerp(t, z0, z1) + nz * w);
                for (int q = (int) (y - 2 - arch); q <= y; q++) s.set(x, q, z, q == y ? B.BRICK : B.DBRICK);
                if (Math.abs(w) == 2) s.set(x, y + 1, z, B.DTILE);
            }
        }
    }

    private static final int BX = -170, FX = -122, HW = 23;

    private static void keep(Store s) {
        for (int x = BX; x <= FX; x++) {
            for (int z = -HW; z <= HW; z++) {
                boolean shell = x > FX - 3 || x < BX + 3 || Math.abs(z) > HW - 3;
                for (int y = G - 4; y <= ROOF; y++) {
                    if (!shell && y > G && y < ROOF - 5) {
                        s.set(x, y, z, B.AIR);
                        continue;
                    }
                    B b = y > ROOF - 4 ? B.DTILE : y <= G + 3 ? B.DBRICK : wall(x, y, z);
                    s.set(x, y, z, b);
                }
            }
        }
        // cornice and battlements
        for (int x = BX - 2; x <= FX + 2; x++) {
            for (int z = -HW - 2; z <= HW + 2; z++) {
                int o = Math.max(Math.max(x - FX, BX - x), Math.abs(z) - HW);
                if (o < 1) continue;
                for (int y = ROOF - 4 + (2 - o) * -2; y <= ROOF; y++) if (o == 1 || y >= ROOF - 3) s.set(x, y, z, y == ROOF ? B.BRICK : B.DTILE);
                if (o == 2 && Math.floorMod(x + z, 5) < 3 && !(x > FX && Math.abs(Math.abs(z) - 17) < 7)) {
                    s.set(x, ROOF + 1, z, B.DTILE);
                    if (Math.floorMod(x + z, 5) == 1) s.set(x, ROOF + 2, z, B.DTILE_SLAB);
                }
            }
        }
        // side windows and buttresses
        for (int k = -1; k <= 1; k += 2) {
            for (int c = BX + 8; c <= FX - 7; c += 9) {
                for (int w = -2; w <= 2; w++) {
                    for (int y = G + 8; y <= ROOF - 9; y++) {
                        if (y - (G + 8) <= pointed(Math.abs(w), 2.6, 18)) {
                            for (int q = 0; q < 3; q++) s.set(c + w, y, k * (HW - q), q == 1 ? window(w, y) : B.AIR);
                        }
                    }
                }
                buttress(s, c + 4, k * (HW + 1), 0, k);
            }
            buttress(s, FX + 1, k * 21, 1, 0);
            buttress(s, FX + 1, k * 12, 1, 0);
        }
        // facade: great door and rose window
        for (int z = -20; z <= 20; z++) {
            for (int y = G + 1; y <= ROOF - 5; y++) {
                double door = pointed(Math.abs(z), 7, 9);
                double lip = pointed(Math.abs(z), 9.5, 9);
                double rx = z, ry = y - 104;
                double rr = Math.hypot(rx, ry);
                if (y - G <= door) {
                    for (int x = FX - 2; x <= FX + 2; x++) s.set(x, y, z, B.AIR);
                } else if (y - G <= lip) {
                    s.set(FX + 1, y, z, B.OBSIDIAN);
                    s.set(FX, y, z, rand(0, y, z, 175) < 0.4 ? B.CRYING : B.OBSIDIAN);
                }
                if (rr < 8.4) {
                    double a = Math.atan2(ry, rx);
                    int petal = Math.floorMod((int) Math.floor((a + Math.PI) / (Math.PI / 6)), 12);
                    double pa = Math.abs(wrap(a + Math.PI - (petal + 0.5) * Math.PI / 6)) * rr;
                    double edge = rr * Math.sin(Math.PI / 12) - pa;
                    boolean lead = rr > 7.4 || Math.abs(rr - 3) < 0.5 || (rr > 3 && edge < 0.45);
                    B glass = rr < 3 ? B.LGLASS : petal % 2 == 0 ? B.MGLASS : B.PGLASS;
                    s.set(FX, y, z, lead ? B.OBSIDIAN : glass);
                    s.set(FX - 1, y, z, lead ? B.OBSIDIAN : rr < 3 ? B.SEA : B.FROG);
                    s.set(FX - 2, y, z, lead ? B.OBSIDIAN : glass);
                    if (rr > 7.4) s.set(FX + 1, y, z, B.BRICK);
                } else if (rr < 10 && y > G + 17) s.set(FX + 1, y, z, B.BRICK);
            }
        }
        // slim windows beside the rose
        for (int k = -1; k <= 1; k += 2) for (int w = -1; w <= 1; w++) for (int y = G + 10; y <= G + 30; y++) {
            if (y - G - 10 <= pointed(Math.abs(w), 1.6, 17)) {
                s.set(FX, y, k * 16 + w, B.MGLASS);
                s.set(FX - 1, y, k * 16 + w, B.FROG);
                s.set(FX - 2, y, k * 16 + w, B.MGLASS);
            }
        }
    }

    private static B window(int w, int y) {
        if (Math.floorMod(y, 6) == 0) return B.OBSIDIAN;
        return Math.floorMod(y / 3 + w, 3) == 0 ? B.PGLASS : Math.floorMod(y / 3 + w, 3) == 1 ? B.MGLASS : B.LGLASS;
    }

    private static void buttress(Store s, int x, int z, int ox, int oz) {
        for (int d = 0; d < 4; d++) {
            int top = ROOF - 8 - d * 9;
            for (int w = -1; w <= 1; w++) {
                for (int y = G - 3; y <= top; y++) {
                    int px = x + ox * d + (oz != 0 ? w : 0), pz = z + oz * d + (ox != 0 ? w : 0);
                    s.set(px, y, pz, y == top ? B.DTILE : y % 12 == 6 ? B.BRICK : B.DBRICK);
                }
            }
            if (d == 3) {
                int px = x + ox * d, pz = z + oz * d;
                s.set(px, top + 1, pz, B.DTILE);
                s.set(px, top + 2, pz, B.FROG);
                s.set(px, top + 3, pz, B.ROD_UP);
            }
        }
    }

    /** The throne hall inside the keep. */
    private static void hall(Store s) {
        int top = ROOF - 6;
        for (int x = BX + 3; x <= FX - 3; x++) {
            for (int z = -HW + 3; z <= HW - 3; z++) {
                int a = Math.abs(z);
                B f = a <= 2 ? (a == 2 ? B.CRYING : B.OBSIDIAN) : (Math.floorMod(x, 6) < 3) == (Math.floorMod(z, 6) < 3) ? B.PURPUR : B.POLBLACK;
                s.set(x, G, z, f);
                if (a <= 1 && x > -158) s.set(x, G + 1, z, B.CARPET);
            }
        }
        // columns with ribs meeting over the aisle
        for (int x = BX + 8; x <= FX - 6; x += 9) {
            for (int k = -1; k <= 1; k += 2) {
                for (int y = G + 1; y <= top; y++) {
                    double spread = Math.max(0, (y - (top - 9)) / 9.0);
                    double rad = y < G + 4 ? 2.3 : 1.6 + spread * spread * 3.2;
                    for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                        double d = Math.hypot(dx, dz);
                        if (d <= rad) s.set(x + dx, y, k * 12 + dz, y == G + 3 || y == top - 10 ? B.CRYING : y < G + 3 ? B.OBSIDIAN : d < 1 ? B.PILLAR : (dx + dz & 1) == 0 ? B.PILLAR : B.PURPUR);
                    }
                }
                s.set(x, G + 9, k * 9, B.BRICK);
                s.set(x, G + 9, k * 10, B.BRICK);
                s.set(x, G + 8, k * 9, B.LANTERN);
            }
            // chandeliers
            if (x < FX - 8) {
                for (int y = top; y > top - 8; y--) s.set(x + 4, y, 0, B.CHAIN);
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d < 3.4 && d > 2.3) {
                        s.set(x + 4 + dx, top - 8, dz, B.OBSIDIAN);
                        s.set(x + 4 + dx, top - 7, dz, (dx + dz & 1) == 0 ? B.ROD_UP : B.NONE);
                    } else if (dx == 0 || dz == 0) s.set(x + 4 + dx, top - 8, dz, B.OBSIDIAN);
                }
                s.set(x + 4, top - 9, 0, B.FROG);
                s.set(x + 4, top - 10, 0, B.CLUSTER_DOWN);
            }
        }
        // dais and throne
        for (int h = 0; h < 4; h++) {
            for (int x = BX + 3; x <= -157 - h * 2; x++) for (int z = -10 + h; z <= 10 - h; z++) {
                boolean front = x == -157 - h * 2;
                s.set(x, G + 1 + h, z, front ? B.PURPUR_STAIR_W : B.POLBLACK);
            }
        }
        int ty = G + 5;
        for (int z = -3; z <= 3; z++) {
            for (int y = 0; y < 13 - Math.abs(z) * 2; y++) s.set(-166, ty + y, z, y > 9 ? B.AMETHYST : z == 0 && y > 3 ? B.FROG : B.OBSIDIAN);
            if (Math.abs(z) == 2) for (int x = -165; x <= -163; x++) {
                s.set(x, ty, z, B.OBSIDIAN);
                s.set(x, ty + 1, z, x == -163 ? B.CRYING : B.GILDED);
            }
        }
        for (int z = -1; z <= 1; z++) for (int x = -165; x <= -164; x++) s.set(x, ty, z, B.PURPUR);
        for (int k = -1; k <= 1; k += 2) {
            Crystals.cluster(s, -165, ty, k * 7, 9, 900 + k, false);
            s.set(-161, G + 5, k * 5, B.CHEST_E);
            s.set(-140, G + 1, k * 19, k > 0 ? B.CHEST_N : B.CHEST_S);
        }
    }

    /** The grand stair up from the arena, lined with braziers. */
    private static void approach(Store s) {
        for (int x = -120; x <= -73; x++) {
            int y = x > -98 ? Terrain.ARENA : Math.min(G, Terrain.ARENA + (-98 - x));
            boolean step = x <= -99 && x >= -114;
            int half = x < -98 ? 10 : 9;
            for (int z = -half - 2; z <= half + 2; z++) {
                int a = Math.abs(z);
                for (int q = y + 1; q <= y + 12; q++) if (x > -110 || x > -115 && q <= G + 7 && a < 10) s.set(x, q, z, B.AIR);
                for (int q = y - 5; q < y; q++) s.set(x, q, z, B.BRICK);
                if (a > half) {
                    s.set(x, y, z, B.DBRICK);
                    s.set(x, y + 1, z, B.DTILE);
                    if (a == half + 1) s.set(x, y + 2, z, B.DTILE_SLAB);
                } else {
                    s.set(x, y, z, step ? B.BRICK_STAIR_W : a <= 2 ? (a == 2 ? B.CRYING : B.OBSIDIAN) : rand(x, 3, z, 176) < 0.8 ? B.BRICK : B.PURPUR);
                }
            }
            if (Math.floorMod(x, 9) == 0 && x > -112) for (int k = -1; k <= 1; k += 2) brazier(s, x, y + 1, k * (half + 2), 5);
        }
    }

    static void brazier(Store s, int x, int y, int z, int h) {
        for (int q = -2; q < h; q++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (q < 1 || (dx == 0 && dz == 0) || q == h - 1) s.set(x + dx, y + q, z + dz, q == h - 1 ? B.OBSIDIAN : dx == 0 && dz == 0 && q > 0 ? B.PILLAR : B.DBRICK);
        }
        s.set(x, y + h, z, B.SOUL_SOIL);
        s.set(x, y + h + 1, z, B.SOUL_FIRE);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) s.set(x + d[0], y + h, z + d[1], B.OBSIDIAN);
        for (int[] d : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) {
            s.set(x + d[0], y + h, z + d[1], B.CRYING);
            s.set(x + d[0], y + h + 1, z + d[1], B.ROD_UP);
        }
    }
}
