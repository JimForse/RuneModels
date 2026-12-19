package rw.modden.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import rw.modden.RuneModels;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.renderer.base.BoneSnapshots;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The vanilla pose of an entity, taken from its own vanilla model and copied onto the geo bones with the same names */
public final class VanillaPose {
    private static final Set<EntityType<?>> FAILED = ConcurrentHashMap.newKeySet();

    private VanillaPose() {}

    /** Bones moved by the current custom animation are skipped: the custom animation wins */
    @SuppressWarnings("unchecked")
    public static void apply(LivingEntityRenderState state, BakedGeoModel model, BoneSnapshots snapshots, Set<String> animated) {
        cape(state, model, snapshots, animated);
        if (FAILED.contains(state.entityType)) return;
        if (!(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(state) instanceof LivingEntityRenderer<?, ?, ?> renderer)) return;
        EntityModel<LivingEntityRenderState> vanilla = (EntityModel<LivingEntityRenderState>) renderer.getModel();
        try {
            vanilla.setAngles(state);
        } catch (RuntimeException e) {
            // A model from another mod may expect to be posed only by its own renderer: then that type keeps its custom pose only
            FAILED.add(state.entityType);
            RuneModels.LOGGER.warn("RuneModels: cannot take the vanilla pose of {}, its model will not follow vanilla animations",
                    state.entityType, e);
            return;
        }

        Set<String> actions = actionParts(vanilla, state);
        for (ModelPart part: vanilla.getRootPart().traverse()) {
            String name = PartNames.get(part);
            if (name == null) continue;
            GeoBone bone = Bones.find(model.topLevelBones(), name.replace("_", ""));
            if (bone != null && (!animated.contains(bone.name()) || actions.contains(name))) copy(part, snapshots.get(bone));
        }
    }

    /**
     * Parts busy with a vanilla action: attack swing, shield, bow, crossbow, spyglass...
     * The animation sets only describe idle / walk / run, so on these parts vanilla wins even over a custom animation
     */
    private static Set<String> actionParts(EntityModel<?> model, LivingEntityRenderState state) {
        if (!(model instanceof BipedEntityModel<?>) || !(state instanceof ArmedEntityRenderState armed)) return Set.of();
        Set<String> parts = new HashSet<>();
        if (armed.handSwingProgress > 0) parts.add(swingArm(armed) == Arm.RIGHT?"right_arm":"left_arm");
        if (armed.rightArmPose.isTwoHanded() || armed.leftArmPose.isTwoHanded()) {
            parts.add("right_arm");
            parts.add("left_arm");
        } else {
            if (busy(armed.rightArmPose)) parts.add("right_arm");
            if (busy(armed.leftArmPose)) parts.add("left_arm");
        }
        return parts;
    }

    private static boolean busy(BipedEntityModel.ArmPose pose) {
        return pose != BipedEntityModel.ArmPose.EMPTY && pose != BipedEntityModel.ArmPose.ITEM;
    }

    /** The arm that swings: the main arm, or the other one if the swing was made with the off hand */
    private static Arm swingArm(ArmedEntityRenderState state) {
        return state instanceof BipedEntityRenderState biped?biped.preferredArm:state.mainArm;
    }

    /**
     * A cape bone of the model swings the way the vanilla cape does: back when moving, up when falling, sideways when turning.
     * Added on top of whatever else moves the bone, unless a custom animation moves it itself
     */
    private static void cape(LivingEntityRenderState state, BakedGeoModel model, BoneSnapshots snapshots, Set<String> animated) {
        if (!(state instanceof PlayerEntityRenderState player)) return;
        GeoBone bone = Bones.find(model.topLevelBones(), Bones.CAPE);
        if (bone == null) bone = Bones.find(model.topLevelBones(), Bones.CLOAK);
        if (bone == null || animated.contains(bone.name())) return;
        // The vanilla cape model: lift is field_53536, back swing field_53537, sideways swing field_53538
        float pitch = (player.field_53537/2 + player.field_53536)*MathHelper.RADIANS_PER_DEGREE;
        float side = player.field_53538/2*MathHelper.RADIANS_PER_DEGREE;
        BoneSnapshot snapshot = snapshots.get(bone);
        snapshot.setRotX(snapshot.getRotX() - pitch);
        snapshot.setRotZ(snapshot.getRotZ() + side);
        snapshot.setRotY(snapshot.getRotY() + side);
    }

    /**
     * Copies how far the part has moved from its default pose. Vanilla axes have X and Y flipped compared to GeckoLib,
     * so pitch, yaw and the Y offset change sign (the same rule as scale(-1, -1, 1) elsewhere)
     */
    private static void copy(ModelPart part, BoneSnapshot bone) {
        ModelTransform base = part.getDefaultTransform();
        bone.setRotX(-(part.pitch - base.pitch()));
        bone.setRotY(-(part.yaw - base.yaw()));
        bone.setRotZ(part.roll - base.roll());
        bone.setTranslateX(part.originX - base.x());
        bone.setTranslateY(-(part.originY - base.y()));
        bone.setTranslateZ(part.originZ - base.z());
    }
}
