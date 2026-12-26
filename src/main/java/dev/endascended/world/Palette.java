package dev.endascended.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.endascended.design.B;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.Registries;

/** Turns the design's block list into real block states. */
public final class Palette {
    private Palette() {}

    private static final BlockState[] STATES = new BlockState[B.ALL.length];

    static {
        for (B b : B.ALL) {
            BlockState s = Blocks.AIR.getDefaultState();
            if (b != B.NONE && b != B.AIR) {
                try {
                    s = BlockArgumentParser.block(Registries.BLOCK, "minecraft:" + b.id, false).blockState();
                } catch (CommandSyntaxException e) {
                    throw new IllegalStateException("End Ascended: unknown block " + b.id, e);
                }
            }
            STATES[b.ordinal()] = s;
        }
    }

    public static BlockState state(byte v) {
        return STATES[v];
    }
}
