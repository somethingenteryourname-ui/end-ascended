package dev.endascended.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The dragon's boss bar normally pulls the fog in to about 90 blocks, which would hide the whole island during the fight. */
@Mixin(BossBarHud.class)
public abstract class BossBarHudMixin {
    @Inject(method = "shouldThickenFog", at = @At("HEAD"), cancellable = true)
    private void endascended$clearView(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null && mc.world.getRegistryKey() == World.END) cir.setReturnValue(false);
    }
}
