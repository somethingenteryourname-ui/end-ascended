package dev.endascended.test;

import dev.endascended.design.B;
import dev.endascended.design.Design;
import dev.endascended.design.Terrain;
import dev.endascended.world.IslandFeature;
import dev.endascended.world.Palette;
import dev.endascended.world.Rebuilder;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Runs in CI: checks the island, the dragon fight and the rebuild command in the real game, and takes screenshots. */
public class EndAscendedClientTest implements FabricClientGameTest {
    private static final List<String> RESULTS = new ArrayList<>();

    private interface Step {
        void run() throws Throwable;
    }

    private static void log(String s) {
        System.out.println("ENDTEST " + s);
    }

    private static void check(String name, boolean ok, String details) {
        String line = (ok ? "CHECK PASS " : "CHECK FAIL ") + name + " :: " + details;
        RESULTS.add(line);
        log(line);
    }

    private static void section(String name, Step step) {
        long t = System.nanoTime();
        log("---- " + name);
        try {
            step.run();
        } catch (Throwable e) {
            RESULTS.add("CHECK FAIL section " + name + " threw " + e);
            log("SECTION ERROR in " + name + ": " + e);
            e.printStackTrace(System.out);
        }
        log("---- " + name + " took " + (System.nanoTime() - t) / 1_000_000_000L + " s");
    }

    private static ServerPlayerEntity player(MinecraftServer server) {
        return server.getPlayerManager().getPlayerList().get(0);
    }

    private static ServerWorld end(MinecraftServer server) {
        return server.getWorld(World.END);
    }

    private static void waitServer(ClientGameTestContext ctx, TestSingleplayerContext sp, int n) {
        int start = sp.getServer().computeOnServer(MinecraftServer::getTicks);
        for (int i = 0; i < 400; i++) {
            ctx.waitTicks(10);
            if (sp.getServer().computeOnServer(MinecraftServer::getTicks) - start >= n) return;
        }
    }

    private static void view(ClientGameTestContext ctx, TestSingleplayerContext sp, String name, Vec3d from, Vec3d to) {
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        sp.getServer().runOnServer(server -> {
            ServerPlayerEntity p = player(server);
            p.teleport(end(server), from.x, from.y - 1.62, from.z, Set.of(), yaw, pitch, false);
            p.getAbilities().allowFlying = true;
            p.getAbilities().flying = true;
            p.sendAbilitiesUpdate();
        });
        ctx.waitTicks(40);
        try {
            sp.getClientWorld().waitForChunksRender(500);
        } catch (Throwable e) {
            log("chunks still drawing for " + name);
        }
        ctx.waitTicks(5);
        ctx.takeScreenshot(name);
        log("screenshot " + name);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            mc.options.getViewDistance().setValue(8);
            mc.options.getSimulationDistance().setValue(8);
            mc.options.getMaxFps().setValue(30);
        });
        section("new world", () -> newWorld(ctx));
        section("old world", () -> oldWorld(ctx));
        section("views", () -> views(ctx));
        log("==== SUMMARY");
        for (String s : RESULTS) log(s);
    }

    private void newWorld(ClientGameTestContext ctx) {
        IslandFeature.enabled = true;
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getServer().runCommand("gamemode creative @a");
            section("arrive through an end portal", () -> {
                long t = System.nanoTime();
                sp.getServer().runCommand("execute at @p run setblock ~ ~ ~ minecraft:end_portal");
                for (int i = 0; i < 200; i++) {
                    ctx.waitTicks(10);
                    if (sp.getServer().computeOnServer(s -> player(s).getEntityWorld().getRegistryKey() == World.END)) break;
                }
                waitServer(ctx, sp, 100);
                String at = sp.getServer().computeOnServer(s -> player(s).getEntityWorld().getRegistryKey().getValue() + " " + player(s).getBlockPos().toShortString());
                check("arrival", at.contains("the_end") && at.contains("100, 49, 0"), at + " after " + (System.nanoTime() - t) / 1_000_000 + " ms");
                ctx.runOnClient(mc -> mc.options.hudHidden = true);
                try {
                    sp.getClientWorld().waitForChunksRender(500);
                } catch (Throwable e) {
                    log("still drawing");
                }
                ctx.takeScreenshot("01_first_look");
            });
            section("island matches the design", () -> compare(sp, "new world", 13));
            section("dragon fight set up", () -> {
                waitServer(ctx, sp, 200);
                String[] r = sp.getServer().computeOnServer(s -> {
                    ServerWorld w = end(s);
                    int crystals = w.getEntitiesByClass(EndCrystalEntity.class, new Box(-80, 0, -80, 80, 256, 80), e -> true).size();
                    int dragons = w.getEntitiesByType(EntityType.ENDER_DRAGON, e -> true).size();
                    int portalY = -1;
                    for (int y = 0; y < 120; y++) if (w.getBlockState(new BlockPos(0, y, 0)).isOf(Blocks.BEDROCK)) portalY = y;
                    return new String[]{crystals + "", dragons + "", portalY + ""};
                });
                check("ten crystals", r[0].equals("10"), r[0]);
                check("one dragon", r[1].equals("1"), r[1]);
                int y = Integer.parseInt(r[2]);
                check("exit portal on the arena floor", y >= 60 && y <= 70, "bedrock pillar top y " + r[2]);
            });
            section("server speed", () -> speed(ctx, sp, "End with the mod"));
            sp.getServer().runCommand("gamemode spectator @a");
            section("dragon fight to the end", () -> {
                Vec3d safe = new Vec3d(30, 90, 30);
                view(ctx, sp, "13_before_kill", safe, new Vec3d(0, 70, 0));
                String moved = sp.getServer().computeOnServer(s -> dragonPos(s));
                waitServer(ctx, sp, 200);
                String later = sp.getServer().computeOnServer(s -> dragonPos(s));
                check("dragon flies", !moved.equals(later), moved + " -> " + later);
                sp.getServer().runCommand("execute in minecraft:the_end run kill @e[type=minecraft:end_crystal]");
                waitServer(ctx, sp, 40);
                sp.getServer().runCommand("execute in minecraft:the_end run kill @e[type=minecraft:ender_dragon]");
                waitServer(ctx, sp, 320);
                String[] r = sp.getServer().computeOnServer(s -> {
                    ServerWorld w = end(s);
                    int gates = 0, blocked = 0;
                    StringBuilder where = new StringBuilder();
                    for (int i = 0; i < 20; i++) {
                        double a = 2 * (-Math.PI + 0.15707963267948966 * i);
                        BlockPos g = new BlockPos((int) Math.floor(96 * Math.cos(a)), 75, (int) Math.floor(96 * Math.sin(a)));
                        if (w.getBlockState(g).isOf(Blocks.END_GATEWAY)) {
                            gates++;
                            where.append(g.toShortString()).append("; ");
                        } else {
                            boolean free = true;
                            for (BlockPos q : BlockPos.iterate(g.add(-1, -2, -1), g.add(1, 2, 1))) free &= w.getBlockState(q).isAir();
                            if (!free) blocked++;
                        }
                    }
                    int portal = 0;
                    for (BlockPos p : BlockPos.iterate(-4, 55, -4, 4, 75, 4)) if (w.getBlockState(p).isOf(Blocks.END_PORTAL)) portal++;
                    return new String[]{gates + "", blocked + "", portal + "", where.toString()};
                });
                check("gateway opened inside a ring", r[0].equals("1") && r[1].equals("0"), r[0] + " open at " + r[3] + " blocked " + r[1]);
                check("exit portal open", Integer.parseInt(r[2]) == 20, r[2] + " portal blocks");
                String[] xyz = r[3].isEmpty() ? new String[]{"0", "75", "0"} : r[3].split(";")[0].split(",");
                double gx = Double.parseDouble(xyz[0].trim()), gz = Double.parseDouble(xyz[2].trim());
                view(ctx, sp, "14_open_gateway", new Vec3d(gx * 0.80, 72, gz * 0.80), new Vec3d(gx, 75, gz));
                check("the colossus survived", sp.getServer().computeOnServer(s -> end(s).getBlockState(new BlockPos(-111, 183, 0)).isAir()) ? false : true, "neck block still there");
            });
        }
    }

    /** How long the server works on one tick; 50 ms is the limit for smooth play. */
    private static void speed(ClientGameTestContext ctx, TestSingleplayerContext sp, String what) {
        waitServer(ctx, sp, 220);
        double ms = sp.getServer().computeOnServer(MinecraftServer::getAverageNanosPerTick) / 1e6;
        check("server tick time (" + what + ")", ms < 25, String.format("%.1f ms", ms));
    }

    /** Stands still and watches whether the client ever finishes drawing. */
    private static void drawing(ClientGameTestContext ctx, String what) {
        int calm = -1;
        for (int i = 0; i <= 24; i++) {
            String line = ctx.computeOnClient(mc -> mc.worldRenderer.getChunksDebugString() + " complete=" + mc.worldRenderer.isTerrainRenderComplete());
            if (i % 3 == 0 || line.endsWith("true")) log("drawing " + what + " " + i * 100 + " ticks: " + line);
            if (line.endsWith("true")) {
                calm = i * 100;
                break;
            }
            ctx.waitTicks(100);
        }
        check("client finishes drawing (" + what + ")", calm >= 0, calm + " ticks");
    }

    private void views(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> mc.options.getViewDistance().setValue(8));
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getServer().runCommand("gamemode spectator @a");
            view(ctx, sp, "29_tail", new Vec3d(-70, 95, 95), new Vec3d(-125, 84, 55));
            drawing(ctx, "new End");
            ctx.runOnClient(mc -> mc.options.hudHidden = true);
            view(ctx, sp, "30_crystal_hall", new Vec3d(38, 24, 24), new Vec3d(0, 33, 0));
            view(ctx, sp, "31_stairs_down", new Vec3d(84, 48, 18), new Vec3d(60, 24, 18));
            view(ctx, sp, "32_canyon_eye", new Vec3d(97, 51, 0), new Vec3d(131, 60, 0));
            view(ctx, sp, "33_trees", new Vec3d(20, 92, 118), new Vec3d(60, 88, 190));
            view(ctx, sp, "34_underside", new Vec3d(180, -6, 180), new Vec3d(60, 60, 60));
            view(ctx, sp, "35_arena_open", new Vec3d(30, 66, 22), new Vec3d(-100, 125, 0));
        }
    }

    private static String dragonPos(MinecraftServer s) {
        for (EnderDragonEntity d : end(s).getAliveEnderDragons()) return d.getBlockPos().toShortString();
        return "none";
    }

    /** Compares real blocks with the drawing, allowing for what the game itself adds. */
    private static void compare(TestSingleplayerContext sp, String what, int radius) {
        String r = sp.getServer().computeOnServer(s -> {
            ServerWorld w = end(s);
            byte[] want = new byte[65536];
            long same = 0, wrong = 0;
            StringBuilder examples = new StringBuilder();
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int cx = -radius; cx <= radius; cx++) for (int cz = -radius; cz <= radius; cz++) {
                if (Math.floorMod(cx * 3 + cz * 5, 4) != 0) continue;
                Design.chunk(cx, cz, want);
                w.getChunk(cx, cz);
                for (int i = 0; i < 65536; i++) {
                    int x = cx * 16 + (i & 15), y = i >> 8, z = cz * 16 + (i >> 4 & 15);
                    if (want[i] == 0 && y > 0 && i % 7 != 0) continue;
                    double d = Math.hypot(x, z);
                    if (d < 52 && y > Terrain.ARENA - 6 || d < 50 && d > 34 || Math.abs(x - 100) < 4 && Math.abs(z) < 4) continue;
                    BlockState now = w.getBlockState(p.set(x, y, z));
                    if (now == Palette.state(want[i])) {
                        same++;
                        continue;
                    }
                    if (now.isOf(Blocks.CHORUS_PLANT) || now.isOf(Blocks.CHORUS_FLOWER) || want[i] == B.CHORUS.ordinal()) continue;
                    wrong++;
                    if (wrong < 12) examples.append(x).append(',').append(y).append(',').append(z).append(" want ").append(B.ALL[want[i]]).append(" got ").append(now).append(" | ");
                }
            }
            return same + " " + wrong + " " + examples;
        });
        long same = Long.parseLong(r.split(" ")[0]), wrong = Long.parseLong(r.split(" ")[1]);
        check("blocks match the design (" + what + ")", same > 500_000 && wrong < same / 2000, r);
    }

    private void oldWorld(ClientGameTestContext ctx) {
        IslandFeature.enabled = false;
        ctx.runOnClient(mc -> mc.options.getViewDistance().setValue(6));
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getServer().runCommand("gamemode spectator @a");
            view(ctx, sp, "20_old_end", new Vec3d(80, 100, 60), new Vec3d(-20, 60, 0));
            waitServer(ctx, sp, 80);
            speed(ctx, sp, "vanilla End, to compare");
            check("old End is recognised", !sp.getServer().computeOnServer(s -> Rebuilder.isNew(end(s))), "isNew is false");
            sp.getServer().runOnServer(s -> {
                for (BlockPos p : BlockPos.iterate(20, 70, 20, 24, 73, 24)) end(s).setBlockState(p, Blocks.DIAMOND_BLOCK.getDefaultState());
            });
            IslandFeature.enabled = true;
            long t = System.nanoTime();
            sp.getServer().runCommand("endascended rebuild");
            boolean done = false;
            for (int i = 0; i < 6000; i++) {
                ctx.waitTicks(10);
                if (!sp.getServer().computeOnServer(s -> Rebuilder.running())) {
                    done = true;
                    break;
                }
            }
            check("rebuild finishes", done, (System.nanoTime() - t) / 1_000_000_000L + " s");
            compare(sp, "rebuilt world", 13);
            int kept = sp.getServer().computeOnServer(s -> {
                int n = 0;
                for (BlockPos p : BlockPos.iterate(20, 70, 20, 24, 73, 24)) if (end(s).getBlockState(p).isOf(Blocks.DIAMOND_BLOCK)) n++;
                return n;
            });
            check("player build kept", kept == 100, kept + " of 100 blocks");
            view(ctx, sp, "21_rebuilt_end", new Vec3d(48, 66, 9), new Vec3d(-100, 118, 0));
        } finally {
            IslandFeature.enabled = true;
        }
    }
}
