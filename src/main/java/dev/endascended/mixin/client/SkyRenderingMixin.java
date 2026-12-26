package dev.endascended.mixin.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla covers the End sky with one small dark texture repeated 16 times per
 * side. This makes the six sides of the sky box show the six panels of the
 * nebula picture (3 x 2 panels) once, at full brightness.
 */
@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Inject(method = "createEndSky", at = @At("HEAD"), cancellable = true)
    private static void endascended$nebula(CallbackInfoReturnable<GpuBuffer> cir) {
        try (BufferAllocator memory = BufferAllocator.fixedSized(24 * VertexFormats.POSITION_TEXTURE_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(memory, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            float q = (float) (Math.PI / 2);
            float e = 0.5F / 1024.0F;                      // stay half a pixel inside each panel
            for (int i = 0; i < 6; i++) {
                Matrix4f m = new Matrix4f();
                switch (i) {
                    case 1 -> m.rotationX(q);
                    case 2 -> m.rotationX(-q);
                    case 3 -> m.rotationX(2 * q);
                    case 4 -> m.rotationZ(q);
                    case 5 -> m.rotationZ(-q);
                    default -> { }
                }
                float u0 = (i % 3 + e) / 3.0F, u1 = (i % 3 + 1 - e) / 3.0F;
                float v0 = (i / 3 + e) / 2.0F, v1 = (i / 3 + 1 - e) / 2.0F;
                b.vertex(m, -100.0F, -100.0F, -100.0F).texture(u0, v0).color(-1);
                b.vertex(m, -100.0F, -100.0F, 100.0F).texture(u0, v1).color(-1);
                b.vertex(m, 100.0F, -100.0F, 100.0F).texture(u1, v1).color(-1);
                b.vertex(m, 100.0F, -100.0F, -100.0F).texture(u1, v0).color(-1);
            }
            try (BuiltBuffer built = b.end()) {
                cir.setReturnValue(RenderSystem.getDevice().createBuffer(() -> "End Ascended sky", GpuBuffer.USAGE_VERTEX, built.getBuffer()));
            }
        }
    }
}
