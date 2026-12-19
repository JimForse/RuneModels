package rw.modden.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import rw.modden.profile.Names;
import rw.modden.profile.Profile;
import software.bernie.geckolib.cache.GeckoLibResources;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;

/** Draws the arm bone of the profile's geo model in place of the vanilla first-person arm */
public final class FirstPersonArm {
    private FirstPersonArm() {}

    /**
     * Called right before the vanilla arm is drawn, when the game has already posed it.
     * Returns true if the bone was drawn and the vanilla arm must not be drawn.
     * If the model has no such bone, the vanilla arm is drawn with the player's skin
     */
    public static boolean render(ModelPart arm, boolean right, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        Profile profile = player == null?null:ClientProfiles.getUsable(player.getId());
        if (profile == null || profile.model() == null) return false;
        BakedGeoModel model = GeckoLibResources.getBakedModels().cache().get(Names.model(profile.model()));
        if (model == null) return false;
        GeoBone bone = Bones.find(model.topLevelBones(), right?Bones.RIGHT_ARM:Bones.LEFT_ARM);
        if (bone == null) return false;

        matrices.push();
        arm.applyTransform(matrices);
        matrices.scale(-1, -1, 1);
        bone.translateAwayFromPivotPoint(matrices);
        queue.submitCustom(matrices, RenderLayers.entityTranslucent(Names.texture(profile.texture())), (entry, buffer) -> {
            MatrixStack pose = new MatrixStack();
            pose.peek().copy(entry);
            renderAtRest(bone, pose, buffer, light);
        });
        matrices.pop();
        return true;
    }

    /** The bone and its children in the pose from the model file, ignoring the current animation */
    private static void renderAtRest(GeoBone bone, MatrixStack matrices, VertexConsumer buffer, int light) {
        matrices.push();
        bone.translateToPivotPoint(matrices);
        if (bone.baseRotZ() != 0) matrices.multiply(RotationAxis.POSITIVE_Z.rotation(bone.baseRotZ()));
        if (bone.baseRotY() != 0) matrices.multiply(RotationAxis.POSITIVE_Y.rotation(bone.baseRotY()));
        if (bone.baseRotX() != 0) matrices.multiply(RotationAxis.POSITIVE_X.rotation(bone.baseRotX()));
        bone.translateAwayFromPivotPoint(matrices);
        if (bone instanceof CuboidGeoBone cuboid) {
            for (GeoCube cube: cuboid.cubes) {
                matrices.push();
                cube.render(matrices, buffer, light, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF);
                matrices.pop();
            }
        }
        for (GeoBone child: bone.children()) renderAtRest(child, matrices, buffer, light);
        matrices.pop();
    }
}
