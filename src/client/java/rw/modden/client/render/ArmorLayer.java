package rw.modden.client.render;

import net.minecraft.block.SkullBlock;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.block.entity.SkullBlockEntityModel;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentModelLoader;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.ElytraEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.EquipmentModelData;
import net.minecraft.client.render.entity.model.LoadedEntityModels;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.PlayerSkinCache;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.GeoQuad;
import software.bernie.geckolib.cache.model.GeoVertex;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** Vanilla armor on the bones of a geo model: each piece is fitted to the cubes of the bone with the same name */
public class ArmorLayer extends GeoRenderLayer<Animatable, Entity, EntityRenderState> {
    private final EquipmentRenderer equipment;
    private final EquipmentModelLoader equipmentModels;
    private final PlayerSkinCache skins;
    private final PartModel head, body, rightArm, leftArm, legsBody, legsRight, legsLeft, feetRight, feetLeft;
    private final ElytraEntityModel elytra;
    private final CapeModel cape;
    private final Function<SkullBlock.SkullType, SkullBlockEntityModel> skulls;

    /** Size and centre of the vanilla body part (without armor inflation), in pixels, relative to the part's pivot */
    private enum Shape {
        HEAD(8, 8, 8, 0, -4, 0), BODY(8, 12, 4, 0, 6, 0),
        RIGHT_ARM(4, 12, 4, -1, 4, 0), LEFT_ARM(4, 12, 4, 1, 4, 0), LEG(4, 12, 4, 0, 6, 0);

        final Vector3f size, center;

        Shape(float sx, float sy, float sz, float cx, float cy, float cz) {
            this.size = new Vector3f(sx, sy, sz);
            this.center = new Vector3f(cx, cy, cz);
        }
    }

    public ArmorLayer(EntityRenderer renderer, EntityRendererFactory.Context ctx) {
        super(renderer);
        this.equipment = ctx.getEquipmentRenderer();
        this.equipmentModels = ctx.getEquipmentModelLoader();
        this.skins = ctx.getPlayerSkinCache();
        LoadedEntityModels models = ctx.getEntityModels();
        // Models of their own: the queue poses a model only when it draws it, so a model shared with vanilla would get the vanilla pose
        EquipmentModelData<BipedEntityModel<BipedEntityRenderState>> armor =
                EquipmentModelData.mapToEntityModel(EntityModelLayers.PLAYER_EQUIPMENT, models, BipedEntityModel::new);
        this.head = new PartModel(armor.head().head);
        this.body = new PartModel(armor.chest().body);
        this.rightArm = new PartModel(armor.chest().rightArm);
        this.leftArm = new PartModel(armor.chest().leftArm);
        this.legsBody = new PartModel(armor.legs().body);
        this.legsRight = new PartModel(armor.legs().rightLeg);
        this.legsLeft = new PartModel(armor.legs().leftLeg);
        this.feetRight = new PartModel(armor.feet().rightLeg);
        this.feetLeft = new PartModel(armor.feet().leftLeg);
        this.elytra = new ElytraEntityModel(models.getModelPart(EntityModelLayers.ELYTRA));
        this.cape = new CapeModel(models.getModelPart(EntityModelLayers.PLAYER_CAPE).getChild("body").getChild("cape"));
        this.skulls = Util.memoize(type -> SkullBlockEntityRenderer.getModels(models, type));
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<EntityRenderState> info, BiConsumer<GeoBone, PerBoneRender<EntityRenderState>> consumer) {
        if (!(info.renderState() instanceof BipedEntityRenderState)) return;
        for (GeoBone bone: info.model().topLevelBones()) add(bone, consumer);
    }

    private void add(GeoBone bone, BiConsumer<GeoBone, PerBoneRender<EntityRenderState>> consumer) {
        if (Bones.is(bone, Bones.HEAD) || Bones.is(bone, Bones.BODY) || Bones.is(bone, Bones.RIGHT_ARM) || Bones.is(bone, Bones.LEFT_ARM)
                || Bones.is(bone, Bones.RIGHT_LEG) || Bones.is(bone, Bones.LEFT_LEG))
            consumer.accept(bone, this::render);
        for (GeoBone child: bone.children()) add(child, consumer);
    }

    /** GeckoLib leaves the matrix at the bone's pivot: back to the bone's own space, where its cubes are */
    private void render(RenderPassInfo<EntityRenderState> info, GeoBone bone, OrderedRenderCommandQueue queue) {
        BipedEntityRenderState state = (BipedEntityRenderState) info.renderState();
        MatrixStack matrices = info.poseStack();
        int light = info.packedLight();
        bone.translateAwayFromPivotPoint(matrices);
        if (Bones.is(bone, Bones.HEAD)) {
            piece(matrices, queue, state, bone, state.equippedHeadStack, EquipmentSlot.HEAD, Shape.HEAD, light, head);
            headItem(matrices, queue, state, bone, light);
        } else if (Bones.is(bone, Bones.BODY)) {
            piece(matrices, queue, state, bone, state.equippedChestStack, EquipmentSlot.CHEST, Shape.BODY, light, body);
            piece(matrices, queue, state, bone, state.equippedLegsStack, EquipmentSlot.LEGS, Shape.BODY, light, legsBody);
            elytra(matrices, queue, state, bone, light);
            cape(matrices, queue, state, bone, light);
        } else if (Bones.is(bone, Bones.RIGHT_ARM)) {
            piece(matrices, queue, state, bone, state.equippedChestStack, EquipmentSlot.CHEST, Shape.RIGHT_ARM, light, rightArm);
        } else if (Bones.is(bone, Bones.LEFT_ARM)) {
            piece(matrices, queue, state, bone, state.equippedChestStack, EquipmentSlot.CHEST, Shape.LEFT_ARM, light, leftArm);
        } else if (Bones.is(bone, Bones.RIGHT_LEG)) {
            piece(matrices, queue, state, bone, state.equippedLegsStack, EquipmentSlot.LEGS, Shape.LEG, light, legsRight);
            piece(matrices, queue, state, bone, state.equippedFeetStack, EquipmentSlot.FEET, Shape.LEG, light, feetRight);
        } else if (Bones.is(bone, Bones.LEFT_LEG)) {
            piece(matrices, queue, state, bone, state.equippedLegsStack, EquipmentSlot.LEGS, Shape.LEG, light, legsLeft);
            piece(matrices, queue, state, bone, state.equippedFeetStack, EquipmentSlot.FEET, Shape.LEG, light, feetLeft);
        }
    }

    /** The equipment renderer does the rest the vanilla way: layers, dye, trims, glint */
    private void piece(MatrixStack matrices, OrderedRenderCommandQueue queue, BipedEntityRenderState state, GeoBone bone,
                       ItemStack stack, EquipmentSlot slot, Shape shape, int light, PartModel part) {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable == null || equippable.slot() != slot || equippable.assetId().isEmpty()) return;
        EquipmentModel.LayerType type = slot == EquipmentSlot.LEGS?EquipmentModel.LayerType.HUMANOID_LEGGINGS:EquipmentModel.LayerType.HUMANOID;
        matrices.push();
        fit(matrices, bone, shape);
        equipment.render(type, equippable.assetId().get(), part, state, stack, matrices, queue, light, state.outlineColor);
        matrices.pop();
    }

    /** Anything on the head that is not armor: mob heads, carved pumpkin, blocks, items. Placed the way vanilla does it */
    private void headItem(MatrixStack matrices, OrderedRenderCommandQueue queue, LivingEntityRenderState state, GeoBone bone, int light) {
        if (state.headItemRenderState.isEmpty() && state.wearingSkullType == null) return;
        matrices.push();
        fit(matrices, bone, Shape.HEAD);
        if (state.wearingSkullType != null) {
            matrices.scale(1.1875f, -1.1875f, -1.1875f);
            matrices.translate(-0.5, 0, -0.5);
            SkullBlock.SkullType type = state.wearingSkullType;
            RenderLayer layer = type == SkullBlock.Type.PLAYER && state.wearingSkullProfile != null
                    ?skins.get(state.wearingSkullProfile).getRenderLayer():SkullBlockEntityRenderer.getCutoutRenderLayer(type, null);
            SkullBlockEntityRenderer.render(null, 180, state.headItemAnimationProgress, matrices, queue, light, skulls.apply(type), layer,
                    state.outlineColor, null);
        } else {
            HeadFeatureRenderer.translate(matrices, HeadFeatureRenderer.HeadTransformation.DEFAULT);
            state.headItemRenderState.render(matrices, queue, light, OverlayTexture.DEFAULT_UV, state.outlineColor);
        }
        matrices.pop();
    }

    /** Elytra on the body bone, the way vanilla draws it on the body; the wings spread from the render state */
    private void elytra(MatrixStack matrices, OrderedRenderCommandQueue queue, BipedEntityRenderState state, GeoBone bone, int light) {
        RegistryKey<EquipmentAsset> asset = wings(state.equippedChestStack);
        if (asset == null) return;
        matrices.push();
        fit(matrices, bone, Shape.BODY);
        // Vanilla puts the wings at the top of the body; on the geo body they look 2 pixels too high there
        matrices.translate(0, 2/16f, 0.125f);
        equipment.render(EquipmentModel.LayerType.WINGS, asset, elytra, state, state.equippedChestStack, matrices, queue, light,
                elytraTexture(state), state.outlineColor, 0);
        matrices.pop();
    }

    /** The player's cape on the body bone, swinging the way vanilla does it. Not drawn together with elytra, like in vanilla */
    private void cape(MatrixStack matrices, OrderedRenderCommandQueue queue, BipedEntityRenderState state, GeoBone bone, int light) {
        if (!(state instanceof PlayerEntityRenderState player) || player.invisible || !player.capeVisible
                || player.skinTextures.cape() == null || wings(player.equippedChestStack) != null) return;
        matrices.push();
        fit(matrices, bone, Shape.BODY);
        // Moved out a little over chest armor, like in vanilla
        if (hasLayers(player.equippedChestStack, EquipmentModel.LayerType.HUMANOID)) matrices.translate(0, -0.053125f, 0.06875f);
        queue.submitModel(cape, player, matrices, RenderLayers.entitySolid(player.skinTextures.cape().texturePath()), light,
                OverlayTexture.DEFAULT_UV, player.outlineColor, null);
        matrices.pop();
    }

    /** Elytra-like items: their equipment model has wings */
    private RegistryKey<EquipmentAsset> wings(ItemStack stack) {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) return null;
        return hasLayers(stack, EquipmentModel.LayerType.WINGS)?equippable.assetId().get():null;
    }

    private boolean hasLayers(ItemStack stack, EquipmentModel.LayerType type) {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        return equippable != null && equippable.assetId().isPresent() && !equipmentModels.get(equippable.assetId().get()).getLayers(type).isEmpty();
    }

    /** The player's own elytra or cape texture if there is one, otherwise the one of the item (null) */
    private static Identifier elytraTexture(BipedEntityRenderState state) {
        if (state instanceof PlayerEntityRenderState player) {
            SkinTextures skin = player.skinTextures;
            if (skin.elytra() != null) return skin.elytra().texturePath();
            if (skin.cape() != null && player.capeVisible) return skin.cape().texturePath();
        }
        return null;
    }

    /**
     * Moves and stretches the vanilla part onto the bone: its centre goes to the centre of the bone's own cubes,
     * its size becomes their size (without inflation). A bone without cubes gets the part at its pivot, at vanilla size
     */
    private static void fit(MatrixStack matrices, GeoBone bone, Shape shape) {
        Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
        if (bone instanceof CuboidGeoBone cuboid) {
            for (GeoCube cube: cuboid.cubes) {
                Vector3f cubeMin = new Vector3f(Float.MAX_VALUE), cubeMax = new Vector3f(-Float.MAX_VALUE);
                for (GeoQuad quad: cube.quads()) {
                    for (GeoVertex vertex: quad.vertices()) {
                        cubeMin.min(new Vector3f(vertex.posX(), vertex.posY(), vertex.posZ()));
                        cubeMax.max(new Vector3f(vertex.posX(), vertex.posY(), vertex.posZ()));
                    }
                }
                // The cube size is kept in pixels and without inflation, the vertices include it
                Vector3f center = cubeMin.add(cubeMax).mul(0.5f);
                Vector3f half = new Vector3f((float) cube.size().x, (float) cube.size().y, (float) cube.size().z).div(32);
                min.min(new Vector3f(center).sub(half));
                max.max(new Vector3f(center).add(half));
            }
        }
        if (min.x > max.x) {
            bone.translateToPivotPoint(matrices);
            matrices.scale(-1, -1, 1);
            return;
        }
        matrices.translate((min.x + max.x)/2, (min.y + max.y)/2, (min.z + max.z)/2);
        matrices.scale(-1, -1, 1);
        matrices.scale((max.x - min.x)*16/shape.size.x, (max.y - min.y)*16/shape.size.y, (max.z - min.z)*16/shape.size.z);
        matrices.translate(-shape.center.x/16, -shape.center.y/16, -shape.center.z/16);
    }

    /** One part of a vanilla armor model, always at its pivot and unrotated: the bone gives it its place */
    private static class PartModel extends Model<Object> {
        PartModel(ModelPart part) {
            super(part, RenderLayers::armorCutoutNoCull);
        }

        @Override
        public void setAngles(Object state) {
            ModelPart part = getRootPart();
            part.resetTransform();
            part.originX = part.originY = part.originZ = 0;
            part.pitch = part.yaw = part.roll = 0;
            part.visible = true;
        }
    }

    /** The vanilla cape on its own, swinging like PlayerCapeModel swings it, but without the body pose: the body bone has it already */
    private static class CapeModel extends Model<PlayerEntityRenderState> {
        CapeModel(ModelPart cape) {
            super(cape, RenderLayers::entitySolid);
        }

        @Override
        public void setAngles(PlayerEntityRenderState state) {
            ModelPart cape = getRootPart();
            cape.resetTransform();
            cape.rotate(new Quaternionf().rotateY(-(float) Math.PI)
                    .rotateX((6 + state.field_53537/2 + state.field_53536)*((float) Math.PI/180))
                    .rotateZ(state.field_53538/2*((float) Math.PI/180))
                    .rotateY((180 - state.field_53538/2)*((float) Math.PI/180)));
        }
    }
}
