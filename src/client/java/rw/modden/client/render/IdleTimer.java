package rw.modden.client.render;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import rw.modden.api.IdleMode;
import rw.modden.api.PlayMode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * IdleMode.TIMER: counts how long an entity has done nothing, then gives one random idle animation to play once.
 * Any action (moving, turning, sneaking, attacking, using an item...) stops the animation and starts the count again
 */
public final class IdleTimer {
    private static final int DELAY = 10*20;
    private static final Map<Integer, IdleTimer> TIMERS = new HashMap<>();

    private double x, y, z;
    private float yaw, headYaw, pitch;
    private int ticks;
    private PlayRequest playing;

    private IdleTimer() {}

    public static boolean isTimed(Entity entity) {
        IdleMode mode = ClientProfiles.getIdle(entity.getId());
        return mode == null?entity instanceof PlayerEntity:mode == IdleMode.TIMER;
    }

    /** Runs every world tick, not on drawing: the player's own model is not drawn in first person, but the time goes on */
    public static void tick(ClientWorld world) {
        for (PlayerEntity player: world.getPlayers()) update(player);
        for (int id: ClientProfiles.withIdleMode()) {
            Entity entity = world.getEntityById(id);
            if (entity != null && !(entity instanceof PlayerEntity)) update(entity);
        }
    }

    private static void update(Entity entity) {
        if (isTimed(entity)) TIMERS.computeIfAbsent(entity.getId(), id -> new IdleTimer()).count(entity);
        else TIMERS.remove(entity.getId());
    }

    private void count(Entity entity) {
        if (changed(entity) || busy(entity) || ClientProfiles.getPlay(entity.getId()) != null) {
            ticks = 0;
            playing = null;
        } else if (playing == null && ticks < DELAY) ticks++;
    }

    /** Whether the entity has moved or turned since the last tick */
    private boolean changed(Entity entity) {
        double dx = entity.getX() - x, dy = entity.getY() - y, dz = entity.getZ() - z;
        boolean changed = dx*dx + dy*dy + dz*dz > 1.0E-6 || turned(entity.getYaw(), yaw)
                || turned(entity.getHeadYaw(), headYaw) || turned(entity.getPitch(), pitch);
        x = entity.getX();
        y = entity.getY();
        z = entity.getZ();
        yaw = entity.getYaw();
        headYaw = entity.getHeadYaw();
        pitch = entity.getPitch();
        return changed;
    }

    private static boolean turned(float now, float before) {
        return Math.abs(MathHelper.wrapDegrees(now - before)) > 0.01f;
    }

    private static boolean busy(Entity entity) {
        if (!entity.isAlive() || entity.isInSneakingPose() || entity.isInSwimmingPose() || entity.hasVehicle()) return true;
        return entity instanceof LivingEntity living
                && (living.isUsingItem() || living.handSwinging || living.hurtTime > 0 || living.isSleeping());
    }

    /** The idle animation to play now, or null while the time is not up (or there are no idle animations) */
    static PlayRequest get(int entityId, Supplier<List<String>> animations) {
        IdleTimer timer = TIMERS.get(entityId);
        if (timer == null) return null;
        if (timer.playing == null && timer.ticks >= DELAY) {
            List<String> names = animations.get();
            if (!names.isEmpty())
                timer.playing = new PlayRequest(names.get(ThreadLocalRandom.current().nextInt(names.size())), PlayMode.ONCE);
        }
        return timer.playing;
    }

    /** The animation has ended or cannot go on: count from the beginning */
    static void restart(int entityId) { TIMERS.remove(entityId); }

    public static void forget(int entityId) { TIMERS.remove(entityId); }
    public static void forgetAll() { TIMERS.clear(); }
}
