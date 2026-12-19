package dev.zenx;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

final class Util {
    private static final Set<String> LOGGED = new HashSet<>();
    private static long lastNotify = -1000;

    private Util() {
    }

    /** Any item whose id ends in "_spear" (wooden ... netherite). */
    static boolean isSpear(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_spear");
    }

    /** First hotbar slot (0-8) matching the test, or -1. */
    static int findHotbar(PlayerInventory inv, Predicate<ItemStack> test) {
        for (int i = 0; i < 9; i++) {
            if (test.test(inv.getStack(i))) {
                return i;
            }
        }
        return -1;
    }

    /** Selects a hotbar slot locally and tells the server immediately. */
    static void selectSlot(ClientPlayerEntity player, int slot) {
        player.getInventory().setSelectedSlot(slot);
        player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    /** Distance from the entity's feet down to the first solid block (maxDist if none). */
    static double heightAboveGround(World world, Entity entity, double maxDist) {
                Vec3d start = entity.getEntityPos();
        Vec3d end = start.add(0.0, -maxDist, 0.0);
        BlockHitResult hit = world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity));
        if (hit.getType() == HitResult.Type.MISS) {
            return maxDist;
        }
        return start.y - hit.getPos().y;
    }

    /** Action-bar message, rate limited so it never spams. */
    static void notify(ClientPlayerEntity player, String message) {
        if (player == null || ZenXClient.tick - lastNotify < 20) {
            return;
        }
        lastNotify = ZenXClient.tick;
        player.sendMessage(Text.literal("[ZenX] " + message).formatted(Formatting.LIGHT_PURPLE), true);
    }

    static void logOnce(String key, Throwable t) {
        if (LOGGED.add(key)) {
            ZenXClient.LOGGER.warn("ZenX module '{}' hit an error and skipped this action", key, t);
        }
    }
}
