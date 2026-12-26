package dev.endascended.world;

import com.mojang.serialization.Codec;
import dev.endascended.design.B;
import dev.endascended.design.Design;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChorusFlowerBlock;
import net.minecraft.inventory.LootableInventory;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** Writes the designed island into each End chunk while it generates. */
public final class IslandFeature extends Feature<DefaultFeatureConfig> {
    /** Off only while the in-game test makes an old-style End to rebuild. */
    public static volatile boolean enabled = true;

    static final RegistryKey<LootTable> LOOT = RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.ofVanilla("chests/end_city_treasure"));
    private static final ThreadLocal<byte[]> BUFFER = ThreadLocal.withInitial(() -> new byte[65536]);
    private static final byte CHORUS = (byte) B.CHORUS.ordinal();

    public IslandFeature(Codec<DefaultFeatureConfig> codec) {
        super(codec);
    }

    static boolean isChest(byte v) {
        return v == B.CHEST_E.ordinal() || v == B.CHEST_N.ordinal() || v == B.CHEST_S.ordinal();
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess world = context.getWorld();
        ChunkPos cp = new ChunkPos(context.getOrigin());
        if (!enabled || !Design.touches(cp.x, cp.z) || world.toServerWorld().getRegistryKey() != World.END) return false;
        byte[] want = BUFFER.get();
        Design.chunk(cp.x, cp.z, want);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int x0 = cp.getStartX(), z0 = cp.getStartZ();
        int top = Math.min(256, world.getTopYInclusive() + 1);
        for (int i = 0; i < top << 8; i++) {
            byte v = want[i];
            pos.set(x0 + (i & 15), i >> 8, z0 + (i >> 4 & 15));
            BlockState now = world.getBlockState(pos);
            if (v == 0) {
                if (!now.isAir()) world.setBlockState(pos, Palette.state(v), 2);
                continue;
            }
            BlockState s = Palette.state(v);
            if (now != s) world.setBlockState(pos, s, 2);
        }
        extras(world, cp, want, top);
        return true;
    }

    /** Things that need more than a block: loot and grown chorus plants. */
    static void extras(WorldAccess world, ChunkPos cp, byte[] want, int top) {
        for (int i = 0; i < top << 8; i++) {
            byte v = want[i];
            if (v == 0 || v != CHORUS && !isChest(v)) continue;
            int dx = i & 15, dz = i >> 4 & 15;
            BlockPos pos = new BlockPos(cp.getStartX() + dx, i >> 8, cp.getStartZ() + dz);
            Random random = Random.create(pos.asLong() * 0x9E3779B97F4A7C15L);
            if (v == CHORUS) {
                // only where the whole plant fits in this chunk; the others are flowers that grow by themselves
                if (dx >= 5 && dx <= 10 && dz >= 5 && dz <= 10) ChorusFlowerBlock.generate(world, pos, random, 4);
            } else {
                LootableInventory.setLootTable(world, random, pos, LOOT);
            }
        }
    }
}
