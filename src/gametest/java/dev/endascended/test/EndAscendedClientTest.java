package dev.endascended.test;

import dev.endascended.design.B;
import dev.endascended.design.Design;
import dev.endascended.design.Outer;
import dev.endascended.design.Terrain;
import dev.endascended.world.IslandFeature;
import dev.endascended.world.OuterRenewal;
import dev.endascended.world.Palette;
import dev.endascended.world.Rebuilder;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.EndGatewayBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.structure.StructureStart;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;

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

    private static void shot(ClientGameTestContext ctx, TestSingleplayerContext sp, String name) {
        ctx.waitTicks(40);
        try {
            sp.getClientWorld().waitForChunksRender(500);
        } catch (Throwable e) {
            log("chunks still drawing for " + name);
        }
        ctx.takeScreenshot(name);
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
        section("renew outer islands", () -> renew(ctx));
        section("new world", () -> newWorld(ctx));
        section("old world", () -> oldWorld(ctx));
        section("outer islands", () -> outer(ctx));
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
                sp.getServer().runCommand("gamemode creative @a");   // spectators cannot use gateways
                sp.getServer().runOnServer(server -> player(server).teleport(end(server), gx + 0.5, 75, gz + 0.5, Set.of(), 0, 0, false));
                String out = "";
                for (int i = 0; i < 60; i++) {
                    waitServer(ctx, sp, 20);
                    out = sp.getServer().computeOnServer(server -> {
                        BlockPos b = player(server).getBlockPos();
                        String under = "nothing";
                        for (int d = 1; d < 8; d++) if (!end(server).getBlockState(b.down(d)).isAir()) {
                            under = end(server).getBlockState(b.down(d)).toString();
                            break;
                        }
                        return (int) Math.hypot(b.getX(), b.getZ()) + " blocks out at " + b.toShortString() + " over " + under;
                    });
                    if (Integer.parseInt(out.split(" ")[0]) > 600) break;
                }
                check("gateway leads to an outer island", Integer.parseInt(out.split(" ")[0]) > 600 && !out.endsWith("nothing"), out);
                shot(ctx, sp, "15_through_the_gateway");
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

    private static String gateway(MinecraftServer s) {
        return end(s).getBlockEntity(new BlockPos(96, 75, 0)) instanceof EndGatewayBlockEntity g ? g.createNbt(s.getRegistryManager()).toString() : "no gateway";
    }

    /** An already loaded outer End, in survival without cheats: replace it, reopen the world, look at everything that could go wrong. */
    private void renew(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> mc.options.getViewDistance().setValue(8));
        IslandFeature.enabled = false;                                  // stands in for land made before the mod
        BlockPos far = new BlockPos(1500, 200, 40), home = new BlockPos(30, 90, 30);
        net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
        try (TestSingleplayerContext sp = ctx.worldBuilder().adjustSettings(c -> c.setGenerateStructures(true)).create()) {
            save = sp.getWorldSave();
            sp.getServer().runOnServer(s -> {
                ServerWorld w = end(s);
                for (int x = 60; x < 110; x += 1) for (int z = -4; z < 5; z++) w.getChunk(x, z);
                w.setBlockState(far, Blocks.GOLD_BLOCK.getDefaultState());
                w.setBlockState(far.up(), Blocks.OBSIDIAN.getDefaultState());
                w.setBlockState(home, Blocks.GOLD_BLOCK.getDefaultState());
                w.setBlockState(new BlockPos(96, 75, 0), Blocks.END_GATEWAY.getDefaultState());
                if (w.getBlockEntity(new BlockPos(96, 75, 0)) instanceof EndGatewayBlockEntity g) g.setExitPortalPos(far, false);
                ServerPlayerEntity p = player(s);
                p.teleport(w, 1500.5, 202, 40.5, Set.of(), 0, 0, false);
            });
            waitServer(ctx, sp, 60);
            sp.getServer().runCommand("execute in minecraft:the_end run summon minecraft:shulker 1501 201 40 {PersistenceRequired:1b}");
            waitServer(ctx, sp, 20);
            check("gateway remembers the old spot", sp.getServer().computeOnServer(EndAscendedClientTest::gateway).contains("exit_portal"), sp.getServer().computeOnServer(EndAscendedClientTest::gateway));
            ctx.runOnClient(mc -> mc.player.networkHandler.sendChatCommand("endascended renew"));
            waitServer(ctx, sp, 20);
            check("asking alone changes nothing", !java.nio.file.Files.exists(save.getSaveDirectory().resolve(OuterRenewal.BACKUP)), "no backup folder yet");
            String cheats = sp.getServer().computeOnServer(s -> "cheats " + s.getSaveProperties().areCommandsAllowed());
            ctx.runOnClient(mc -> mc.player.networkHandler.sendChatCommand("endascended renew confirm"));
            waitServer(ctx, sp, 20);
            String state;
            try {
                state = java.nio.file.Files.readString(save.getSaveDirectory().resolve("end-ascended.json"));
            } catch (java.io.IOException e) {
                state = e.toString();
            }
            check("the player can ask for it", state.contains("\"renewNext\":true"), cheats + " " + state);
        }
        IslandFeature.enabled = true;
        try (TestSingleplayerContext sp = save.open()) {
            waitServer(ctx, sp, 60);
            String who = sp.getServer().computeOnServer(s -> player(s).getEntityWorld().getRegistryKey().getValue() + " " + player(s).getBlockPos().toShortString() + " health " + player(s).getHealth());
            check("player is back on the platform", who.contains("the_end 100, 49, 0"), who);
            check("gateway will look for a new spot", !sp.getServer().computeOnServer(EndAscendedClientTest::gateway).contains("exit_portal"), sp.getServer().computeOnServer(EndAscendedClientTest::gateway));
            String blocks = sp.getServer().computeOnServer(s -> end(s).getBlockState(home).isOf(Blocks.GOLD_BLOCK) + " " + end(s).getBlockState(far).isOf(Blocks.GOLD_BLOCK));
            check("main island kept, outer land replaced", blocks.equals("true false"), "main gold, outer gold: " + blocks);
            String r = sp.getServer().computeOnServer(s -> {
                ServerWorld w = end(s);
                Outer o = IslandFeature.outerOf(w);
                byte[] want = new byte[65536];
                long good = 0, bad = 0;
                for (int cx = 60; cx < 110; cx++) for (int cz = -4; cz < 5; cz++) {
                    if (!o.chunk(cx, cz, w.getSeed(), want) || w.getChunk(cx, cz).getStructureReferences().size() > 0) continue;
                    for (int i = 0; i < 65536; i++) {
                        if (want[i] == 0 || want[i] == B.CHORUS.ordinal()) continue;
                        if (w.getBlockState(new BlockPos(cx * 16 + (i & 15), i >> 8, cz * 16 + (i >> 4 & 15))) == Palette.state(want[i])) good++;
                        else bad++;
                    }
                }
                return good + " " + bad;
            });
            check("renewed islands match the design", Long.parseLong(r.split(" ")[0]) > 100_000 && Long.parseLong(r.split(" ")[1]) < 300, r);
            long kept = 0;
            try (java.util.stream.Stream<java.nio.file.Path> f = java.nio.file.Files.walk(save.getSaveDirectory().resolve(OuterRenewal.BACKUP))) {
                kept = f.filter(java.nio.file.Files::isRegularFile).count();
            } catch (java.io.IOException e) {
                log("no backup " + e);
            }
            check("old files are in the backup folder", kept > 0, kept + " files");
            sp.getServer().runCommand("gamemode spectator @a");
            view(ctx, sp, "50_renewed", new Vec3d(1500, 205, 60), new Vec3d(1500, 90, 260));
            waitServer(ctx, sp, 60);
            int old = sp.getServer().computeOnServer(s -> end(s).getEntitiesByClass(net.minecraft.entity.mob.ShulkerEntity.class, new Box(1490, 190, 30, 1512, 215, 52), e -> true).size());
            check("no old shulker left floating", old == 0, old + " found");
            // together with the chunk loading mod this player uses
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("endlesshorizon")) section("with Endless Horizon", () -> {
                view(ctx, sp, "51_before_loadchunks", new Vec3d(760, 150, 0), new Vec3d(1200, 70, 0));
                ctx.runOnClient(mc -> mc.player.networkHandler.sendChatCommand("loadchunks 55"));
                java.nio.file.Path running = save.getSaveDirectory().resolve("endless-horizon.json");
                ctx.waitTicks(100);
                int i = 0;
                while (java.nio.file.Files.exists(running) && i++ < 400) ctx.waitTicks(20);
                check("loadchunks finishes in the new End", !java.nio.file.Files.exists(running), i * 20 + " ticks");
                ctx.waitTicks(400);
                ctx.takeScreenshot("52_after_loadchunks");
            });
        }
    }

    /** Finds real end cities and landmarks, checks the ground and times how fast it generates. */
    private void outer(ClientGameTestContext ctx) {
        IslandFeature.enabled = true;
        ctx.runOnClient(mc -> mc.options.getViewDistance().setValue(14));
        try (TestSingleplayerContext sp = ctx.worldBuilder().adjustSettings(c -> c.setGenerateStructures(true)).create()) {
            sp.getServer().runCommand("gamemode spectator @a");
            ctx.runOnClient(mc -> mc.options.hudHidden = true);
            String speed = sp.getServer().computeOnServer(s -> {
                ServerWorld w = end(s);
                w.getChunk(120, 120);
                long t = System.nanoTime();
                int n = 0;
                for (int x = 121; x < 141; x++) for (int z = 120; z < 140; z++, n++) w.getChunk(x, z);
                return n + " chunks, " + (System.nanoTime() - t) / 1_000_000 / n + " ms each";
            });
            check("outer islands generate", true, speed);
            String same = sp.getServer().computeOnServer(s -> {
                ServerWorld w = end(s);
                Outer o = IslandFeature.outerOf(w);
                byte[] want = new byte[65536];
                long good = 0, bad = 0;
                StringBuilder ex = new StringBuilder();
                for (int cx = 121; cx < 141; cx++) for (int cz = 120; cz < 140; cz++) {
                    if (!o.chunk(cx, cz, w.getSeed(), want) || w.getChunk(cx, cz).getStructureReferences().size() > 0) continue;
                    for (int i = 0; i < 65536; i++) {
                        if (want[i] == 0 || want[i] == B.CHORUS.ordinal()) continue;
                        BlockPos p = new BlockPos(cx * 16 + (i & 15), i >> 8, cz * 16 + (i >> 4 & 15));
                        BlockState now = w.getBlockState(p);
                        if (now == Palette.state(want[i])) good++;
                        else if (++bad < 8) ex.append(p.toShortString()).append(" want ").append(B.ALL[want[i]]).append(" got ").append(now).append(" | ");
                    }
                }
                return good + " " + bad + " " + ex;
            });
            check("outer blocks match the design", Long.parseLong(same.split(" ")[0]) > 200_000 && Long.parseLong(same.split(" ")[1]) < 400, same);
            // end cities, exactly where the game's own rule can put them
            String city = sp.getServer().computeOnServer(s -> {
                ServerWorld w = end(s);
                Outer o = IslandFeature.outerOf(w);
                int looked = 0, found = 0;
                String first = "";
                for (int ring = 1500; ring < 6000 && found < 4; ring += 900) for (int[] c : Outer.citySpots(w.getSeed(), ring, 0, 1000)) {
                    if (o.inland(c[0], c[1]) <= 0 || Math.hypot(c[0], c[1]) < 1300 || found >= 4) continue;
                    looked++;
                    for (StructureStart st : w.getChunk(c[0] >> 4, c[1] >> 4, ChunkStatus.STRUCTURE_STARTS).getStructureStarts().values()) if (st.hasChildren()) {
                        found++;
                        if (st.getChildren().size() > 6 || first.isEmpty()) first = st.getBoundingBox().getCenter().getX() + " " + st.getBoundingBox().getMinY() + " " + st.getBoundingBox().getCenter().getZ() + " " + st.getBoundingBox().getMaxY() + " " + st.getChildren().size();
                    }
                }
                return found + " of " + looked + " spots;" + first;
            });
            check("end cities generate", !city.startsWith("0 "), city);
            String[] c = city.split(";").length > 1 ? city.split(";")[1].split(" ") : null;
            if (c != null) {
                double x = Double.parseDouble(c[0]), y = Double.parseDouble(c[1]), z = Double.parseDouble(c[2]);
                view(ctx, sp, "40_end_city", new Vec3d(x + 75, y + 60, z + 75), new Vec3d(x, y + 20, z));
                view(ctx, sp, "40b_end_city_ground", new Vec3d(x - 30, y + 14, z + 44), new Vec3d(x, y + 12, z));
            }
            // one picture of every landmark
            String all = sp.getServer().computeOnServer(s -> {
                ServerWorld w = end(s);
                Outer o = IslandFeature.outerOf(w);
                StringBuilder b = new StringBuilder();
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (String n : o.landmarks(w.getSeed(), 5)) if (java.util.Set.of("island_ruins", "island_shattered", "skeleton", "hand", "bridge", "broken_bridge", "monolith").contains(n.split(" ")[0]) && seen.add(n.split(" ")[0])) b.append(n).append(';');
                return b.toString();
            });
            log("landmarks " + all);
            int k = 41;
            for (String n : all.split(";")) {
                String[] q = n.split(" ");
                if (q.length < 4) continue;
                double x = Double.parseDouble(q[q.length - 3]), y = Double.parseDouble(q[q.length - 2]), z = Double.parseDouble(q[q.length - 1]);
                double far = q[0].equals("temple") ? 34 : q[0].startsWith("island") ? 190 : 62, up = q[0].equals("temple") ? 16 : q[0].startsWith("island") ? 120 : 34;
                view(ctx, sp, k++ + "_" + String.join("_", java.util.Arrays.copyOf(q, q.length - 3)), new Vec3d(x + far * 0.8, y + up, z + far * 0.6), new Vec3d(x, y + (up > 100 ? 0 : 14), z));
            }
            speed(ctx, sp, "outer islands");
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
