package dev.endascended;

import dev.endascended.design.Design;
import dev.endascended.world.IslandFeature;
import dev.endascended.world.OuterDensity;
import dev.endascended.world.Rebuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EndAscended implements ModInitializer {
    public static final String MOD_ID = "endascended";
    public static final Logger LOGGER = LoggerFactory.getLogger("End Ascended");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Registry.register(Registries.FEATURE, id("island"), new IslandFeature(DefaultFeatureConfig.CODEC));
        Registry.register(Registries.DENSITY_FUNCTION_TYPE, id("outer_islands"), OuterDensity.CODEC);
        // the first generation step, so the obsidian pillars and the landing platform still go on top
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(BiomeKeys.THE_END, BiomeKeys.END_HIGHLANDS, BiomeKeys.END_MIDLANDS, BiomeKeys.END_BARRENS), GenerationStep.Feature.RAW_GENERATION,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, id("island")));
        Rebuilder.init();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            Thread t = new Thread(() -> {
                long t0 = System.nanoTime();
                int n = Design.prepare();
                LOGGER.info("End Ascended: the new End is ready ({} sculpted blocks, {} ms)", n, (System.nanoTime() - t0) / 1_000_000);
            }, "end-ascended-design");
            t.setDaemon(true);
            t.start();
        });
    }
}
