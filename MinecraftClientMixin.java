package dev.zenx.mixin;

import dev.zenx.SpearLunge;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Single, tiny hook: runs just before vanilla processes a left click (attack key),
 * so the spear can already be in the main hand when the attack is evaluated.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Inject(method = "doAttack", at = @At("HEAD"), require = 0)
    private void zenx$beforeAttack(CallbackInfoReturnable<Boolean> cir) {
        SpearLunge.beforeAttack();
    }
}
