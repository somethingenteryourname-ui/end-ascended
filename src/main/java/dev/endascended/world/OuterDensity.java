package dev.endascended.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import dev.endascended.design.Outer;
import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.world.gen.densityfunction.DensityFunction;

/**
 * Puts the outer islands into the End's own terrain settings
 * (data/minecraft/worldgen/noise_settings/end.json). Because the game itself
 * knows this ground, end cities, biomes and gateways all find it. Near the
 * middle it passes the vanilla value through.
 */
public final class OuterDensity implements DensityFunction {
    public static final MapCodec<OuterDensity> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("part").forGetter(d -> d.part),
            DensityFunction.FUNCTION_CODEC.fieldOf("inner").forGetter(d -> d.inner),
            DensityFunction.FUNCTION_CODEC.fieldOf("seed_noise").forGetter(d -> d.seedNoise)
    ).apply(i, OuterDensity::new));
    private static final CodecHolder<OuterDensity> HOLDER = CodecHolder.of(CODEC);

    private final String part;
    private final boolean biome;
    private final DensityFunction inner;
    private final DensityFunction seedNoise;
    private volatile Outer outer;

    public OuterDensity(String part, DensityFunction inner, DensityFunction seedNoise) {
        this.part = part;
        this.biome = part.equals("biome");
        this.inner = inner;
        this.seedNoise = seedNoise;
    }

    /** The noise differs in every world, so a few values of it stand in for the world seed. */
    public Outer outer() {
        Outer o = outer;
        if (o == null) {
            long h = 17;
            for (int i = 0; i < 4; i++) {
                double v = seedNoise.sample(new UnblendedNoisePos(1013 + 7919 * i, 37 + 11 * i, -2503 + 6301 * i));
                h = h * 0x5851F42D4C957F2DL + Double.doubleToLongBits(v);
            }
            outer = o = Outer.of((int) (h ^ h >>> 32) & 0x3fffffff);
        }
        return o;
    }

    @Override
    public double sample(NoisePos pos) {
        long x = pos.blockX(), z = pos.blockZ();
        if (x * x + z * z < (long) Outer.START * Outer.START) return inner.sample(pos);
        if (biome) return outer().inland((int) x, (int) z);
        return outer().solid((int) x, pos.blockY(), (int) z) ? 0.5 : -0.5;
    }

    @Override
    public void fill(double[] densities, EachApplier applier) {
        applier.fill(densities, this);
    }

    @Override
    public DensityFunction apply(DensityFunctionVisitor visitor) {
        return visitor.apply(new OuterDensity(part, inner.apply(visitor), seedNoise.apply(visitor)));
    }

    @Override
    public double minValue() {
        return Math.min(-1, inner.minValue());
    }

    @Override
    public double maxValue() {
        return Math.max(1, inner.maxValue());
    }

    @Override
    public CodecHolder<? extends DensityFunction> getCodecHolder() {
        return HOLDER;
    }

    /** The generator used by a world's terrain settings, or null if another mod replaced them. */
    public static Outer find(DensityFunction function) {
        Outer[] found = new Outer[1];
        function.apply(new DensityFunctionVisitor() {
            @Override
            public DensityFunction apply(DensityFunction f) {
                if (f instanceof OuterDensity d) found[0] = d.outer();
                return f;
            }
        });
        return found[0];
    }
}
