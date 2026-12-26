package rw.modden.client.render;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.function.BiConsumer;

/** Items in the hands of a geo model: drawn on the arm bones the same way vanilla draws them on the arms */
public class HeldItemLayer extends GeoRenderLayer<Animatable, Entity, EntityRenderState> {
    public HeldItemLayer(EntityRenderer renderer) {
        super(renderer);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<EntityRenderState> info, BiConsumer<GeoBone, PerBoneRender<EntityRenderState>> consumer) {
        if (!(info.renderState() instanceof ArmedEntityRenderState state)) return;
        GeoBone head = Bones.find(info.model().topLevelBones(), Bones.HEAD);
        Arm spyglass = head == null?null:spyglassArm(state);
        if (spyglass != null) consumer.accept(head, (i, b, queue) -> renderSpyglass(i, b, spyglass, queue));
        for (Arm side: Arm.values()) {
            if (side == spyglass) continue;
            GeoBone bone = boneFor(info.model(), side);
            if (bone != null) consumer.accept(bone, (i, b, queue) -> render(i, b, side, queue));
        }
    }

    /** The item is placed at the bone's pivot, which is where the matrix already is */
    private static void render(RenderPassInfo<EntityRenderState> info, GeoBone bone, Arm side, OrderedRenderCommandQueue queue) {
        ArmedEntityRenderState state = (ArmedEntityRenderState) info.renderState();
        ItemRenderState item = side == Arm.RIGHT?state.rightHandItemState:state.leftHandItemState;
        if (item.isEmpty()) return;
        boolean left = side == Arm.LEFT;
        boolean itemBone = Bones.is(bone, Bones.RIGHT_ITEM) || Bones.is(bone, Bones.LEFT_ITEM);
        MatrixStack matrices = info.poseStack();
        matrices.scale(-1, -1, 1);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
        if (!itemBone) matrices.translate((left?-1:1)/16f, 0.125f, -0.625f);
        item.render(matrices, queue, info.packedLight(), OverlayTexture.DEFAULT_UV, state.outlineColor);
    }

    /** The arm whose spyglass the player is looking through, or null */
    private static Arm spyglassArm(ArmedEntityRenderState state) {
        if (!(state instanceof PlayerEntityRenderState player) || !player.isUsingItem || player.handSwingProgress >= 1.0E-5f
                || player.spyglassState.isEmpty()) return null;
        return player.activeHand == Hand.MAIN_HAND?player.mainArm:player.mainArm.getOpposite();
    }

    /** A spyglass in use is held at the eye: drawn on the head bone, like vanilla draws it on the head */
    private static void renderSpyglass(RenderPassInfo<EntityRenderState> info, GeoBone head, Arm side, OrderedRenderCommandQueue queue) {
        PlayerEntityRenderState state = (PlayerEntityRenderState) info.renderState();
        MatrixStack matrices = info.poseStack();
        // Like in vanilla, the spyglass does not go up further than the arm can
        float pitch = -(head.frameSnapshot == null?0:head.frameSnapshot.getRotX());
        float turn = pitch - MathHelper.clamp(pitch, -MathHelper.PI/6, MathHelper.HALF_PI);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(turn));
        head.translateAwayFromPivotPoint(matrices);
        ArmorLayer.fit(matrices, head, ArmorLayer.Shape.HEAD);
        HeadFeatureRenderer.translate(matrices, HeadFeatureRenderer.HeadTransformation.DEFAULT);
        matrices.translate((side == Arm.LEFT?-2.5f:2.5f)/16, -0.0625f, 0);
        state.spyglassState.render(matrices, queue, info.packedLight(), OverlayTexture.DEFAULT_UV, state.outlineColor);
    }

    /** The bone that holds the item of this hand: the item bone if the model has one, otherwise the arm bone */
    private static GeoBone boneFor(BakedGeoModel model, Arm side) {
        GeoBone item = Bones.find(model.topLevelBones(), side == Arm.RIGHT?Bones.RIGHT_ITEM:Bones.LEFT_ITEM);
        return item != null?item:Bones.find(model.topLevelBones(), side == Arm.RIGHT?Bones.RIGHT_ARM:Bones.LEFT_ARM);
    }
}
