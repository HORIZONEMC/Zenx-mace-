package dev.zenx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Attacks with the held mace the moment the crosshair is on another player while the user is
 * falling and high enough above the ground. The hit goes through the normal attack path, so the
 * server applies the vanilla smash attack rules.
 */
public final class AutoMace {
    private static long lastAttack = -100;

    private AutoMace() {
    }

    public static void tick(MinecraftClient mc) {
        ZenXConfig cfg = ZenXConfig.get();
        if (!cfg.autoMace) {
            return;
        }
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null || mc.interactionManager == null || mc.currentScreen != null) {
            return;
        }
        // Cheap checks first: this runs every tick while the feature is on.
        if (p.isOnGround() || p.isSpectator() || p.hasVehicle() || p.isTouchingWater()
                || p.getAbilities().flying) {
            return;
        }
        if (ZenXClient.tick - lastAttack < 1 + cfg.delayTicks()) {
            return;
        }
        if (!p.getMainHandStack().isOf(Items.MACE)) {
            return;
        }
        // Vanilla smash needs a fall of more than 1.5 blocks.
        if (p.fallDistance < 1.5) {
            return;
        }
        HitResult hit = mc.crosshairTarget;
        if (!(hit instanceof EntityHitResult entityHit)) {
            return;
        }
        Entity e = entityHit.getEntity();
        if (!(e instanceof PlayerEntity target) || target == p || !target.isAlive() || target.isSpectator()) {
            return;
        }
        if (p.getAttackCooldownProgress(0.0f) < 0.9f) {
            return;
        }
        if (Util.heightAboveGround(w, p, 64.0) < cfg.minSmashHeight) {
            return;
        }
        mc.interactionManager.attackEntity(p, target);
        p.swingHand(Hand.MAIN_HAND);
        lastAttack = ZenXClient.tick;
    }
}
