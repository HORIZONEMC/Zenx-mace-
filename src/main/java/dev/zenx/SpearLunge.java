package dev.zenx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.hit.HitResult;

/**
 * Left click with any item: the spear in the hotbar is selected right before vanilla handles
 * the attack, then the original slot is restored one tick later. If a spear is already held,
 * vanilla behaviour is untouched.
 */
public final class SpearLunge {
    private static int restoreSlot = -1;
    private static int spearSlot = -1;
    private static long restoreAt;

    private SpearLunge() {
    }

    /** Called from the mixin at the start of MinecraftClient.doAttack(). */
    public static void beforeAttack() {
        try {
            handle();
        } catch (Throwable t) {
            Util.logOnce("spear-lunge", t);
        }
    }

    private static void handle() {
        ZenXConfig cfg = ZenXConfig.get();
        if (!cfg.spearLunge) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null
                || mc.currentScreen != null || p.isSpectator()) {
            return;
        }
        // Keep normal block mining working: do not hijack clicks aimed at a block.
        HitResult target = mc.crosshairTarget;
        if (target != null && target.getType() == HitResult.Type.BLOCK) {
            return;
        }

        PlayerInventory inv = p.getInventory();
        int current = inv.getSelectedSlot();
        long hold = ZenXClient.tick + 2 + cfg.delayTicks();

        if (Util.isSpear(inv.getStack(current))) {
            // Already holding a spear. If we are the ones who swapped to it, keep it a bit longer.
            if (restoreSlot >= 0 && current == spearSlot) {
                restoreAt = hold;
            }
            return;
        }

        int spear = Util.findHotbar(inv, Util::isSpear);
        if (spear < 0) {
            return;
        }
        Util.selectSlot(p, spear);
        restoreSlot = current;
        spearSlot = spear;
        restoreAt = hold;
    }

    /** Called every client tick (always, even if the feature was switched off meanwhile). */
    public static void endTick(MinecraftClient mc) {
        if (restoreSlot < 0) {
            return;
        }
        ClientPlayerEntity p = mc.player;
        if (p == null) {
            clear();
            return;
        }
        if (ZenXClient.tick < restoreAt) {
            return;
        }
        if (p.getInventory().getSelectedSlot() == spearSlot) {
            Util.selectSlot(p, restoreSlot);
        }
        clear();
    }

    public static void reset() {
        clear();
    }

    private static void clear() {
        restoreSlot = -1;
        spearSlot = -1;
    }
}
