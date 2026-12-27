package dev.endascended.world;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.Command;
import dev.endascended.EndAscended;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.EndGatewayBlockEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Replaces outer islands that were explored (or pre-loaded) before this mod.
 * The save files of everything beyond the main island are moved to a backup
 * folder while the world is opening, so the game makes that land again from
 * scratch, with its end cities. The four files around the middle, which hold
 * the main island, are never touched.
 */
public final class OuterRenewal {
    private OuterRenewal() {}

    public static final String BACKUP = "end-ascended-old-outer-islands";
    private static final String STATE = "end-ascended.json";
    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca"), BIG_CHUNK = Pattern.compile("c\\.(-?\\d+)\\.(-?\\d+)\\.mcc");
    private static final String[] FOLDERS = {"region", "entities", "poi"};

    /** What this mod remembers about a world. */
    private static final class State {
        /** asked for, done when the world opens next time */
        boolean renewNext;
        /** the outer islands of this world are the new ones */
        boolean outerIsNew;
        /** when they were replaced, and who has been back since */
        String renewed;
        Set<String> returned = new HashSet<>();
    }

    private static State state = new State();
    private static boolean justRenewed;
    private static String failed;

    static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(OuterRenewal::opening);
        ServerLifecycleEvents.SERVER_STARTED.register(OuterRenewal::opened);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> joined(server, handler.player)));
    }

    // ---- the command

    static int explain(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("This replaces every outer End island you have already explored or loaded with new ones. "
                + "Anything built or left out there goes away, the main island stays as it is.\nTo do it, type ").formatted(Formatting.LIGHT_PURPLE)
                .append(Text.literal("/endascended renew confirm").formatted(Formatting.YELLOW)), false);
        return Command.SINGLE_SUCCESS;
    }

    static int confirm(ServerCommandSource source) {
        state.renewNext = true;
        if (!save(source.getServer())) {
            state.renewNext = false;
            source.sendError(Text.literal("Could not write to the world folder, so nothing will change."));
            return 0;
        }
        source.sendFeedback(() -> Text.literal(source.getServer().isDedicated()
                ? "Ready. Restart the server and the outer islands will be new."
                : "Ready. Now save and quit to the title screen and open this world again.").formatted(Formatting.LIGHT_PURPLE), true);
        return Command.SINGLE_SUCCESS;
    }

    static int cancel(ServerCommandSource source) {
        boolean was = state.renewNext;
        state.renewNext = false;
        save(source.getServer());
        source.sendFeedback(() -> Text.literal(was ? "Cancelled. The outer islands stay as they are." : "Nothing was planned."), false);
        return Command.SINGLE_SUCCESS;
    }

    /** True where explored outer land may still be the old kind. */
    static boolean mayBeOld() {
        return !state.outerIsNew && !state.renewNext;
    }

    // ---- while the world opens, before any chunk file is in use

    private static void opening(MinecraftServer server) {
        state = load(server);
        justRenewed = false;
        failed = null;
        Path end = DimensionType.getSaveDirectory(World.END, server.getSavePath(WorldSavePath.ROOT));
        List<Path[]> moves = new ArrayList<>();
        try {
            Path backup = server.getSavePath(WorldSavePath.ROOT).resolve(BACKUP).resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")));
            for (String folder : FOLDERS) {
                Path from = end.resolve(folder);
                if (!Files.isDirectory(from)) continue;
                try (Stream<Path> files = Files.list(from)) {
                    for (Path f : (Iterable<Path>) files::iterator) {
                        if (isOuter(f.getFileName().toString())) moves.add(new Path[]{f, backup.resolve(folder).resolve(f.getFileName())});
                    }
                }
            }
        } catch (IOException e) {
            EndAscended.LOGGER.error("End Ascended: could not look through the End's save files", e);
            if (state.renewNext) failed = "could not read the save files";
            return;
        }
        if (!state.renewNext) {
            if (moves.isEmpty() && !state.outerIsNew) {
                state.outerIsNew = true;                          // nothing out there yet, all of it will be new
                save(server);
            }
            return;
        }
        int done = 0;
        try {
            for (Path[] m : moves) {
                Files.createDirectories(m[1].getParent());
                Files.move(m[0], m[1]);
                done++;
            }
        } catch (IOException e) {
            EndAscended.LOGGER.error("End Ascended: could not move {}, putting everything back", moves.get(done)[0], e);
            for (int i = done - 1; i >= 0; i--) {
                try {
                    Files.move(moves.get(i)[1], moves.get(i)[0]);
                } catch (IOException again) {
                    EndAscended.LOGGER.error("End Ascended: {} is still in the backup folder", moves.get(i)[1], again);
                }
            }
            failed = "a save file is in use or locked";
            state.renewNext = false;
            save(server);
            return;
        }
        justRenewed = true;
        restartLoading(server);
        EndAscended.LOGGER.info("End Ascended: moved {} old outer End files to the backup folder", moves.size());
    }

    static boolean isOuter(String file) {
        Matcher m = REGION.matcher(file);
        int shift = 0;
        if (!m.matches()) {
            m = BIG_CHUNK.matcher(file);
            shift = 5;
            if (!m.matches()) return false;
        }
        int x = Integer.parseInt(m.group(1)) >> shift, z = Integer.parseInt(m.group(2)) >> shift;
        return x < -1 || x > 0 || z < -1 || z > 0;
    }

    /** Endless Horizon's /loadchunks remembers how far it got; in the End that has to start over. */
    private static void restartLoading(MinecraftServer server) {
        Path file = server.getSavePath(WorldSavePath.ROOT).resolve("endless-horizon.json");
        if (!Files.exists(file)) return;
        try {
            JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (!o.has("dimension") || !o.get("dimension").getAsString().equals("minecraft:the_end")) return;
            o.addProperty("square", 0);
            o.addProperty("done", 0);
            Files.writeString(file, o.toString());
        } catch (IOException | RuntimeException e) {
            EndAscended.LOGGER.warn("End Ascended: could not restart /loadchunks for the End", e);
        }
    }

    private static void opened(MinecraftServer server) {
        ServerWorld end = server.getWorld(World.END);
        if (!justRenewed || end == null) return;
        // open gateways remember where they lead; that place is gone, so let them find a new one
        for (int i = 0; i < 20; i++) {
            double a = 2 * (-Math.PI + 0.15707963267948966 * i);
            BlockPos pos = new BlockPos((int) Math.floor(96 * Math.cos(a)), 75, (int) Math.floor(96 * Math.sin(a)));
            if (end.getBlockEntity(pos) instanceof EndGatewayBlockEntity gate) gate.setExitPortalPos(null, false);
        }
        state.renewNext = false;
        state.outerIsNew = true;
        state.renewed = LocalDateTime.now().toString();
        state.returned.clear();
        save(server);
    }

    private static void joined(MinecraftServer server, ServerPlayerEntity player) {
        if (failed != null) {
            player.sendMessage(Text.literal("The outer End islands were not replaced: " + failed + ". Nothing was changed. Close other programs that use this world and try /endascended renew confirm again.").formatted(Formatting.RED), false);
        } else if (justRenewed) {
            player.sendMessage(Text.literal("The outer End islands are new now. The old ones are in the \"" + BACKUP + "\" folder of this world; delete it once you are happy.").formatted(Formatting.LIGHT_PURPLE), false);
        }
        if (state.renewed == null || !state.returned.add(player.getUuidAsString())) return;
        save(server);
        // whoever logged out on an island that is gone wakes up on the landing platform
        if (player.getEntityWorld().getRegistryKey() != World.END || player.getX() * player.getX() + player.getZ() * player.getZ() < 500 * 500) return;
        ServerWorld end = server.getWorld(World.END);
        for (int x = 98; x <= 102; x++) for (int z = -2; z <= 2; z++) {
            BlockPos floor = new BlockPos(x, 48, z);
            if (!end.getBlockState(floor).isOf(Blocks.OBSIDIAN)) end.setBlockState(floor, Blocks.OBSIDIAN.getDefaultState());
            // the same open pocket the game makes when someone comes through an end portal
            for (int y = 1; y <= 3; y++) if (!end.getBlockState(floor.up(y)).isAir()) end.breakBlock(floor.up(y), true);
        }
        player.stopRiding();
        player.teleport(end, 100.5, 49, 0.5, Set.of(), 90, 0, true);
        player.fallDistance = 0;
    }

    // ---- the state file

    private static State load(MinecraftServer server) {
        try {
            Path f = server.getSavePath(WorldSavePath.ROOT).resolve(STATE);
            if (Files.exists(f)) {
                State s = new Gson().fromJson(Files.readString(f), State.class);
                if (s != null) {
                    if (s.returned == null) s.returned = new HashSet<>();
                    return s;
                }
            }
        } catch (IOException | RuntimeException e) {
            EndAscended.LOGGER.warn("End Ascended: could not read {}", STATE, e);
        }
        return new State();
    }

    private static boolean save(MinecraftServer server) {
        try {
            Files.writeString(server.getSavePath(WorldSavePath.ROOT).resolve(STATE), new Gson().toJson(state));
            return true;
        } catch (IOException e) {
            EndAscended.LOGGER.error("End Ascended: could not write {}", STATE, e);
            return false;
        }
    }
}
