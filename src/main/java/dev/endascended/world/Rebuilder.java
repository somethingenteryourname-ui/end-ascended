package dev.endascended.world;

import com.mojang.brigadier.Command;
import dev.endascended.EndAscended;
import dev.endascended.design.B;
import dev.endascended.design.Design;
import dev.endascended.design.Terrain;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.EndSpikeFeature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * Builds the new island in a world whose End was already explored, on command
 * only. Changes nothing but end stone, chorus and empty space, so the pillars,
 * portals and anything players built from other blocks stay.
 */
public final class Rebuilder {
    private Rebuilder() {}

    /** quiet: tell clients, keep the state as given, drop nothing, skip placement side effects */
    private static final int FLAGS = 2 | 16 | 32 | 512;
    private static final long BUDGET_NS = 35_000_000L;

    private static final Deque<ChunkPos> QUEUE = new ArrayDeque<>();
    private static int total;
    private static int lastPercent;
    private static int checkIn = -1;
    private static boolean told;

    // the chunk being worked on
    private static ChunkPos current;
    private static final byte[] WANT = new byte[65536];
    private static int at;

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
                CommandManager.literal("endascended")
                        .requires(Rebuilder::allowed)
                        .then(CommandManager.literal("rebuild").executes(c -> start(c.getSource())))
                        .then(CommandManager.literal("stop").executes(c -> stop(c.getSource())))
                        .then(CommandManager.literal("renew").executes(c -> OuterRenewal.explain(c.getSource()))
                                .then(CommandManager.literal("confirm").executes(c -> OuterRenewal.confirm(c.getSource())))
                                .then(CommandManager.literal("cancel").executes(c -> OuterRenewal.cancel(c.getSource()))))));
        OuterRenewal.init();
        ServerTickEvents.END_SERVER_TICK.register(Rebuilder::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> {
            if (to.getRegistryKey() == World.END && !told) checkIn = 60;
        });
    }

    /** Operators, and the owner of a singleplayer world even without cheats. */
    private static boolean allowed(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        if (player != null && !source.getServer().isDedicated() && source.getServer().isHost(player.getPlayerConfigEntry())) return true;
        return CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK).test(source);
    }

    private static void reset() {
        QUEUE.clear();
        current = null;
        total = 0;
        checkIn = -1;
        told = false;
    }

    public static boolean running() {
        return current != null || !QUEUE.isEmpty();
    }

    private static int start(ServerCommandSource source) {
        if (source.getServer().getWorld(World.END) == null) {
            source.sendError(Text.literal("This server has no End."));
            return 0;
        }
        if (running()) {
            source.sendError(Text.literal("Already rebuilding the End."));
            return 0;
        }
        List<ChunkPos> all = new ArrayList<>();
        int r = (Terrain.REACH >> 4) + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Design.touches(x, z)) all.add(new ChunkPos(x, z));
        all.sort(Comparator.comparingInt(c -> c.x * c.x + c.z * c.z));
        QUEUE.addAll(all);
        total = all.size();
        lastPercent = 0;
        source.sendFeedback(() -> Text.literal("Rebuilding the End island. This takes a few minutes and you can keep playing.").formatted(Formatting.LIGHT_PURPLE), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int stop(ServerCommandSource source) {
        if (!running()) {
            source.sendError(Text.literal("Nothing is being rebuilt."));
            return 0;
        }
        QUEUE.clear();
        current = null;
        source.sendFeedback(() -> Text.literal("Stopped. Run /endascended rebuild to carry on."), true);
        return Command.SINGLE_SUCCESS;
    }

    private static void tick(MinecraftServer server) {
        ServerWorld end = server.getWorld(World.END);
        if (end == null) return;
        if (checkIn > 0 && --checkIn == 0) adviseOldWorld(server, end);
        if (!running()) return;
        long until = System.nanoTime() + BUDGET_NS;
        while (System.nanoTime() < until) {
            if (current == null) {
                current = QUEUE.poll();
                if (current == null) {
                    server.getPlayerManager().broadcast(Text.literal("The End has ascended.").formatted(Formatting.LIGHT_PURPLE), false);
                    EndAscended.LOGGER.info("End Ascended: rebuild finished");
                    return;
                }
                Design.chunk(current.x, current.z, WANT);
                end.getChunk(current.x, current.z);
                at = 0;
            }
            work(end, until);
            if (at >= 65536) {
                fillChests(end);
                freePlayers(end);
                current = null;
                int percent = (total - QUEUE.size()) * 100 / Math.max(1, total);
                if (percent / 10 > lastPercent / 10 && percent < 100) {
                    server.getPlayerManager().broadcast(Text.literal("Rebuilding the End: " + percent + "%").formatted(Formatting.GRAY), false);
                }
                lastPercent = percent;
            }
        }
    }

    private static void work(ServerWorld end, long until) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        List<EndSpikeFeature.Spike> spikes = EndSpikeFeature.getSpikes(end);
        int x0 = current.getStartX(), z0 = current.getStartZ();
        while (at < 65536) {
            if ((at & 255) == 0 && System.nanoTime() > until) return;
            int i = at++;
            byte v = WANT[i];
            int x = x0 + (i & 15), y = i >> 8, z = z0 + (i >> 4 & 15);
            pos.set(x, y, z);
            BlockState now = end.getBlockState(pos);
            boolean replaceable = now.isAir() || now.isOf(Blocks.END_STONE) || now.isOf(Blocks.CHORUS_PLANT) || now.isOf(Blocks.CHORUS_FLOWER);
            if (!replaceable) continue;
            BlockState s = Palette.state(v);
            if (now == s || v == 0 && now.isAir()) continue;
            if (reserved(x, y, z, spikes)) continue;
            end.setBlockState(pos, s, FLAGS);
        }
    }

    /** The exit portal, the pillars and the landing platform belong to the game. */
    private static boolean reserved(int x, int y, int z, List<EndSpikeFeature.Spike> spikes) {
        if (x * x + z * z <= 25 && y > 48) return true;
        if (x >= 98 && x <= 102 && z >= -2 && z <= 2 && y >= 48 && y <= 51) return true;
        if (y <= Terrain.ARENA) return false;
        for (EndSpikeFeature.Spike s : spikes) {
            int dx = x - s.getCenterX(), dz = z - s.getCenterZ(), r = s.getRadius() + 1;
            if (dx * dx + dz * dz <= r * r) return true;
        }
        return false;
    }

    private static void fillChests(ServerWorld end) {
        for (int i = 0; i < 65536; i++) {
            if (!IslandFeature.isChest(WANT[i])) continue;
            BlockPos pos = new BlockPos(current.getStartX() + (i & 15), i >> 8, current.getStartZ() + (i >> 4 & 15));
            if (end.getBlockEntity(pos) instanceof net.minecraft.block.entity.LootableContainerBlockEntity c && c.isEmpty()) {
                c.setLootTable(IslandFeature.LOOT, pos.asLong());
            }
        }
    }

    /** Nobody should end up inside a new hill. */
    private static void freePlayers(ServerWorld end) {
        for (ServerPlayerEntity p : end.getPlayers()) {
            BlockPos b = p.getBlockPos();
            if (b.getX() >> 4 != current.x || b.getZ() >> 4 != current.z || p.isSpectator()) continue;
            if (end.getBlockState(b).isSolidBlock(end, b) || end.getBlockState(b.up()).isSolidBlock(end, b.up())) {
                p.requestTeleport(p.getX(), end.getTopY(Heightmap.Type.MOTION_BLOCKING, b.getX(), b.getZ()), p.getZ());
            }
        }
    }

    private static void adviseOldWorld(MinecraftServer server, ServerWorld end) {
        if (told) return;
        if (OuterRenewal.mayBeOld()) {
            told = true;
            server.getPlayerManager().broadcast(Text.literal("Outer End islands explored before End Ascended keep their old look. Type /endascended renew to replace them with new ones.").formatted(Formatting.LIGHT_PURPLE), false);
        }
        if (running() || isNew(end)) return;
        told = true;
        server.getPlayerManager().broadcast(Text.literal("The End in this world was made before End Ascended. To build the new island here, back up your world, then run /endascended rebuild. "
                + "It only changes end stone, chorus and empty space.").formatted(Formatting.LIGHT_PURPLE), false);
    }

    /** Looks for the summoning circle in the arena floor. */
    public static boolean isNew(ServerWorld end) {
        int hits = 0;
        int[][] spots = {{28, 0}, {-28, 0}, {0, 28}, {0, -28}, {0, 58}, {0, -58}, {-58, 0}};
        for (int[] s : spots) if (end.getBlockState(new BlockPos(s[0], Terrain.ARENA, s[1])).isOf(Blocks.PURPLE_STAINED_GLASS)) hits++;
        return hits >= 3;
    }
}
