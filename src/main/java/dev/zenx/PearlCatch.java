package dev.zenx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Pearl catch: after you throw an Ender Pearl, the mod predicts the pearl's flight, predicts how a
 * Wind Charge burst would carry you, and throws the Wind Charge at the tick where your flight path
 * meets the pearl's flight path.
 *
 *  - Vertical catch  : pearl thrown steeply upward. The charge is thrown straight down at your feet.
 *  - Horizontal catch: pearl thrown forward. The charge is thrown at the ground behind you so the
 *                      burst pushes you forward and up toward the pearl.
 *
 * The Wind Charge must be in the hotbar. Re-planned every tick, so it adapts to your movement,
 * the pearl's distance/height/angle and your ping.
 */
public final class PearlCatch {
    private static final int BURST_DELAY = 2;      // ticks for the charge to fly to the ground
    private static final int MAX_PATH = 70;        // ticks of pearl flight to predict
    private static final int MAX_WAIT = 45;        // furthest throw time considered (ticks)
    private static final double BACK = 1.5;        // blocks behind you the horizontal burst is aimed at
    private static final double ABORT_SCORE = 3.0; // give up when the best predicted miss is larger (blocks)
    private static final double MAX_GROUND_GAP = 3.5;

    private static int handledId = -1;
    private static int activeId = -1;
    private static final List<Vec3d> path = new ArrayList<>();
    private static int elapsed;
    private static boolean vertical;
    private static Vec3d forward = Vec3d.ZERO;

    private PearlCatch() {
    }

    public static void reset() {
        activeId = -1;
        handledId = -1;
        path.clear();
    }

    public static void tick(MinecraftClient mc) {
        ZenXConfig cfg = ZenXConfig.get();
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (!cfg.pearlCatch || p == null || w == null || mc.interactionManager == null) {
            activeId = -1;
            return;
        }

        if (activeId == -1) {
            if (!detect(mc, p, w)) {
                return;
            }
        } else {
            Entity pearl = w.getEntityById(activeId);
            if (pearl == null || pearl.isRemoved()) {
                activeId = -1;
                return;
            }
            resync(pearl.getPos());
        }

        if (elapsed < cfg.delayTicks()) {
            return;
        }

        int lag = lagTicks(mc, p);
        double[] score = new double[1];
        int wait = bestDelay(p, cfg.boostStrength, lag, score);
        if (wait < 0 || score[0] > ABORT_SCORE) {
            Util.notify(p, "No catch window for this pearl");
            activeId = -1;
            return;
        }
        if (wait > 0) {
            return;
        }

        if (Util.heightAboveGround(w, p, 8.0) > MAX_GROUND_GAP) {
            Util.notify(p, "Too high for a wind burst");
            activeId = -1;
            return;
        }
        Vec3d aim = p.getPos().add(forward.multiply(-BACK));
        fire(mc, p, aim);
        activeId = -1;
    }

    // ------------------------------------------------------------------ detection

    private static boolean detect(MinecraftClient mc, ClientPlayerEntity p, ClientWorld w) {
        if (mc.currentScreen != null) {
            return false;
        }
        Box box = p.getBoundingBox().expand(5.0);
        List<EnderPearlEntity> found = w.getEntitiesByClass(EnderPearlEntity.class, box,
                e -> e.getId() != handledId && e.age <= 3 && isMine(e, p));
        if (found.isEmpty()) {
            return false;
        }
        EnderPearlEntity pearl = found.get(0);
        handledId = pearl.getId();

        Vec3d vel = pearl.getVelocity();
        double speed = vel.length();
        if (speed < 0.1) {
            return false;
        }
        buildPath(w, p, pearl.getPos(), vel);
        if (path.size() < 3) {
            return false;
        }
        Vec3d horizontal = new Vec3d(vel.x, 0.0, vel.z);
        vertical = vel.y / speed >= 0.8 || horizontal.length() < 0.05;
        forward = vertical ? Vec3d.ZERO : horizontal.normalize();
        activeId = handledId;
        elapsed = 0;
        return true;
    }

    private static boolean isMine(EnderPearlEntity pearl, ClientPlayerEntity p) {
        Entity owner = pearl.getOwner();
        if (owner != null) {
            return owner == p || owner.getId() == p.getId();
        }
        return pearl.squaredDistanceTo(p) < 16.0;
    }

    private static int lagTicks(MinecraftClient mc, ClientPlayerEntity p) {
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler == null) {
            return 0;
        }
        PlayerListEntry entry = handler.getPlayerListEntry(p.getUuid());
        if (entry == null) {
            return 0;
        }
        // one-way latency in ticks (latency is a round trip in ms; 1 tick = 50 ms)
        return MathHelper.clamp(Math.round(entry.getLatency() / 100.0f), 0, 4);
    }

    // ------------------------------------------------------------------ prediction

    /** Vanilla thrown-projectile motion: move, drag 0.99, gravity 0.03, stop on block impact. */
    private static void buildPath(ClientWorld w, Entity owner, Vec3d pos, Vec3d vel) {
        path.clear();
        path.add(pos);
        Vec3d cur = pos;
        Vec3d v = vel;
        for (int i = 0; i < MAX_PATH; i++) {
            Vec3d next = cur.add(v);
            BlockHitResult hit = w.raycast(new RaycastContext(cur, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, owner));
            if (hit.getType() != HitResult.Type.MISS) {
                path.add(hit.getPos());
                break;
            }
            cur = next;
            path.add(cur);
            v = v.multiply(0.99).add(0.0, -0.03, 0.0);
        }
    }

    private static void resync(Vec3d actual) {
        int best = elapsed;
        double bestDist = Double.MAX_VALUE;
        int last = Math.min(elapsed + 2, path.size() - 1);
        for (int i = elapsed; i <= last; i++) {
            double d = path.get(i).squaredDistanceTo(actual);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        elapsed = best;
    }

    /** Direction (unit) the burst pushes the player: from the burst point to the player's body centre. */
    private static Vec3d burstDirection() {
        if (vertical) {
            return new Vec3d(0.0, 1.0, 0.0);
        }
        return new Vec3d(forward.x * BACK, 0.9, forward.z * BACK).normalize();
    }

    /**
     * Returns the number of ticks from now at which the Wind Charge should be thrown for the closest
     * predicted meeting with the pearl (0 = throw now), or -1 when nothing can be evaluated.
     * score[0] receives the predicted miss distance in blocks.
     */
    private static int bestDelay(ClientPlayerEntity p, double boost, int lag, double[] score) {
        Vec3d feet = p.getPos();
        Vec3d vel = p.getVelocity();
        boolean onGround = p.isOnGround();
        double groundY = onGround ? feet.y : Double.NEGATIVE_INFINITY;
        Vec3d dir = burstDirection();
        double bx = dir.x * boost;
        double by = dir.y * boost;
        double bz = dir.z * boost;

        int bestD = -1;
        double best = Double.MAX_VALUE;
        for (int d = 0; d <= MAX_WAIT; d++) {
            double s = simulate(feet, vel, onGround, groundY, d + BURST_DELAY + lag, lag, bx, by, bz);
            if (s < best - 1.0e-6) {
                best = s;
                bestD = d;
            }
        }
        score[0] = best;
        return best == Double.MAX_VALUE ? -1 : bestD;
    }

    /** Smallest predicted distance between the player's body and the pearl after a burst at tick {@code burst}. */
    private static double simulate(Vec3d feet, Vec3d vel, boolean onGround, double groundY,
                                   int burst, int lag, double bx, double by, double bz) {
        double x = feet.x;
        double y = feet.y;
        double z = feet.z;
        double vx = vel.x;
        double vy = vel.y;
        double vz = vel.z;
        boolean ground = onGround;
        double best = Double.MAX_VALUE;
        int last = Math.min(path.size() - 1 - elapsed - lag, burst + 40);

        for (int j = 0; j <= last; j++) {
            if (j >= burst) {
                Vec3d pp = path.get(elapsed + lag + j);
                double hd = Math.hypot(pp.x - x, pp.z - z);
                double vd = Math.abs(pp.y - (y + 0.9));
                double s = Math.hypot(Math.max(0.0, hd - 0.45), Math.max(0.0, vd - 1.0));
                if (s < best) {
                    best = s;
                }
            }
            if (j == burst) {
                vx += bx;
                vy += by;
                vz += bz;
                ground = false;
            }
            x += vx;
            y += vy;
            z += vz;
            if (ground) {
                y = groundY;
                vy = 0.0;
                vx *= 0.546;
                vz *= 0.546;
            } else {
                if (y < groundY) {
                    y = groundY;
                    vy = 0.0;
                    ground = true;
                }
                vx *= 0.91;
                vz *= 0.91;
                vy = (vy - 0.08) * 0.98;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ action

    /** Selects the Wind Charge, throws it at {@code aim} with the exact rotation, then restores slot and view. */
    private static void fire(MinecraftClient mc, ClientPlayerEntity p, Vec3d aim) {
        PlayerInventory inv = p.getInventory();
        int charge = Util.findHotbar(inv, s -> s.isOf(Items.WIND_CHARGE));
        if (charge < 0) {
            Util.notify(p, "No Wind Charge in your hotbar");
            return;
        }
        int current = inv.getSelectedSlot();
        float oldYaw = p.getYaw();
        float oldPitch = p.getPitch();

        Vec3d d = aim.subtract(p.getEyePos());
        double h = Math.hypot(d.x, d.z);
        float yaw = h > 1.0e-4 ? (float) Math.toDegrees(Math.atan2(-d.x, d.z)) : oldYaw;
        float pitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(d.y, h)), -90.0, 90.0);

        if (current != charge) {
            Util.selectSlot(p, charge);
        }
        // The use packet carries yaw/pitch, so the server throws along this exact direction.
        p.setYaw(yaw);
        p.setPitch(pitch);
        mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
        p.setYaw(oldYaw);
        p.setPitch(oldPitch);
        if (current != charge) {
            Util.selectSlot(p, current);
        }
    }
}
