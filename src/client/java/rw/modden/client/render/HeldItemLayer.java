package rw.modden.client.render;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Arm;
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
        if (!(info.renderState() instanceof ArmedEntityRenderState)) return;
        for (Arm side: Arm.values()) {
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

    /** The bone that holds the item of this hand: the item bone if the model has one, otherwise the arm bone */
    private static GeoBone boneFor(BakedGeoModel model, Arm side) {
        GeoBone item = Bones.find(model.topLevelBones(), side == Arm.RIGHT?Bones.RIGHT_ITEM:Bones.LEFT_ITEM);
        return item != null?item:Bones.find(model.topLevelBones(), side == Arm.RIGHT?Bones.RIGHT_ARM:Bones.LEFT_ARM);
    }
}
