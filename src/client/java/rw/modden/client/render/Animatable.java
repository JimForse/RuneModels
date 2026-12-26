package rw.modden.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import rw.modden.client.api.ClientApi;
import rw.modden.profile.AnimationSets;
import rw.modden.profile.Profile;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.instance.SingletonAnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.LoopType;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.animation.state.AnimationPoint;
import software.bernie.geckolib.cache.animation.BoneAnimation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Animatable implements GeoReplacedEntity {
    private static final List<String> SITUATIONS = List.of("idle", "walk", "run", "fly", "swim", "ride", "sleep", "sneak", "sneak_walk");
    private final Cache cache = new Cache(this);
    private final Map<Long, PoseBlend> blends = new HashMap<>();
    private final GeoModel model;

    public Animatable(GeoModel model) {
        this.model = model;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        // The GeoReplacedEntity interface requires a type to be returned, but our replacement is based on a profile rather than a type.
        // Since GeckoLib does not call this method, the value is meaningless.
        return EntityType.PIG;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Animatable>("main", 5, state -> {
            // The controller only sees the render state: the entity is found again by its id
            Integer id = state.renderState().getGeckolibData(StateData.ENTITY_ID);
            ClientWorld world = MinecraftClient.getInstance().world;
            Entity entity = id == null || world == null?null:world.getEntityById(id);
            if (entity == null) return PlayState.STOP;

            AnimationController<Animatable> controller = state.controller();
            PlayRequest req = ClientProfiles.getPlay(id);
            if (req != null && finished(req, controller)) {
                ClientProfiles.clearPlay(id);
                req = null;
            }
            if (req != null) return state.setAndContinue(animation(req));

            Profile profile = ClientProfiles.getUsable(id);
            List<String> situations = situations(entity, state.isMoving());
            if (situations.contains("idle") && IdleTimer.isTimed(entity)) {
                PlayRequest idle = IdleTimer.get(id, () -> existing(profile, "idle"));
                if (idle == null) return PlayState.STOP;
                if (!finished(idle, controller)) return state.setAndContinue(animation(idle));
                IdleTimer.restart(id);
                return PlayState.STOP;
            }

            String anim = pick(profile, situations, id);
            if (anim == null) return PlayState.STOP;
            return state.setAndContinue(RawAnimation.begin().thenPlay(anim));
        }));
    }

    /** Also starts a request that has not been started yet */
    private static boolean finished(PlayRequest req, AnimationController<Animatable> controller) {
        if (!req.started) {
            req.started = true;
            controller.reset();
            return false;
        }
        // The time is negative when the animation has ended while the entity was not drawn
        return ++req.frames > 3 && (controller.hasAnimationFinished() || controller.getCurrentTimelineTime() < 0);
    }

    private static RawAnimation animation(PlayRequest req) {
        RawAnimation raw = RawAnimation.begin();
        return switch (req.mode) {
            case LOOP -> raw.thenLoop(req.name);
            case HOLD -> raw.thenPlayAndHold(req.name);
            case ONCE -> raw.then(req.name, LoopType.PLAY_ONCE);
            case FILE -> raw.thenPlay(req.name);
        };
    }

    private static List<String> situations(Entity entity, boolean moving) {
        if (entity instanceof LivingEntity living) {
            if (living.isGliding()) return List.of("fly");
            if (living.isSleeping()) return List.of("sleep");
        }
        if (entity.isInSwimmingPose()) return List.of("swim");
        if (entity.hasVehicle()) return List.of("ride");
        // Without a sneak animation the whole model takes the vanilla crouch: idle or walk would keep the torso upright
        if (entity.isInSneakingPose()) return moving?List.of("sneak_walk", "sneak"):List.of("sneak");
        if (!moving) return List.of("idle");
        return entity.isSprinting()?List.of("run", "walk"):List.of("walk");
    }

    private String pick(Profile profile, List<String> situations, int seed) {
        if (profile == null) return null;
        for (String situation: situations) {
            List<String> names = names(profile, situation);
            for (int i=0;i<names.size();i++) {
                String name = names.get(Math.floorMod(seed + i, names.size()));
                if (exists(name)) return name;
            }
        }
        return null;
    }

    private static List<String> names(Profile profile, String situation) {
        return profile.animations() == null && auto(profile)?byName(profile.model(), situation):AnimationSets.get(profile.animations(), situation);
    }

    /** All animations of this situation that the model really has */
    private List<String> existing(Profile profile, String situation) {
        return profile == null?List.of():names(profile, situation).stream().filter(this::exists).toList();
    }

    /** runemodels.<name>: the model came from the name, so its own animation file is used even without a set */
    private static boolean auto(Profile profile) {
        return profile.name() != null && profile.name().equals(profile.model());
    }

    private static List<String> byName(String model, String situation) {
        List<String> names = new ArrayList<>();
        for (String name: ClientApi.listAnimations(model))
            if (belongs(name, situation)) names.add(name);
        return names;
    }

    /** "sneak_1" is a sneak animation, but "sneak_walk" and "sneak_walk_1" belong to sneak_walk */
    private static boolean belongs(String name, String situation) {
        if (!matches(name, situation)) return false;
        for (String other: SITUATIONS)
            if (other.startsWith(situation + "_") && matches(name, other)) return false;
        return true;
    }

    private static boolean matches(String name, String situation) {
        return name.equals(situation) || name.startsWith(situation + "_");
    }
    private boolean exists(String name) {
        try {
            return model.getBakedAnimation(this, name) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }
    /** Names of the bones moved by the custom animation playing on this entity right now (empty if none) */
    public Set<String> animatedBones(long instanceId) {
        AnimationController<?> controller = getAnimatableInstanceCache().<Animatable>getManagerForId(instanceId).getAnimationControllers().get("main");
        AnimationPoint point = controller == null || isStopped(instanceId) || !controller.isAnimatingBones()?null:controller.getCurrentAnimationPoint();
        if (point == null) return Set.of();
        Set<String> names = new HashSet<>();
        for (BoneAnimation animation: point.animation().boneAnimations()) names.add(animation.boneName());
        return names;
    }
    /** No custom animation. GeckoLib still moves the bones back to rest for a moment then: PoseBlend does it instead */
    boolean isStopped(long instanceId) {
        AnimationController<?> controller = getAnimatableInstanceCache().<Animatable>getManagerForId(instanceId).getAnimationControllers().get("main");
        return controller != null && controller.getPlayState() == PlayState.STOP;
    }

    PoseBlend blend(long instanceId) { return blends.computeIfAbsent(instanceId, id -> new PoseBlend()); }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Drops the animation state of an entity that is gone (GeckoLib itself never does it) */
    public void forget(long instanceId) {
        cache.forget(instanceId);
        blends.remove(instanceId);
    }
    public void forgetAll() {
        cache.forgetAll();
        blends.clear();
    }

    /** GeckoLib's per-entity animation state, which can also forget entities */
    private static final class Cache extends SingletonAnimatableInstanceCache {
        private Cache(GeoAnimatable animatable) {
            super(animatable);
        }
        private void forget(long instanceId) { managers.remove(instanceId); }
        private void forgetAll() { managers.clear(); }
    }
}