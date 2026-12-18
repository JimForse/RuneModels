package rw.modden.client.render;

import net.minecraft.block.AbstractSkullBlock;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.SkullBlockEntityModel;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.ElytraEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.trim.ArmorTrim;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.Map;

/** Vanilla armor on the bones of a geo model: each piece is fitted to the cubes of the bone with the same name */
public class ArmorLayer extends GeoRenderLayer<Animatable> {
    private static final Identifier ELYTRA = Identifier.ofVanilla("textures/entity/elytra.png");
    private final EntityRenderer entityRenderer;
    private final BipedEntityModel<LivingEntity> inner, outer;
    private final SpriteAtlasTexture trims;
    private final Map<SkullBlock.SkullType, SkullBlockEntityModel> skulls;
    private final ElytraEntityModel<LivingEntity> elytra;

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
        this.entityRenderer = renderer;
        this.inner = new BipedEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_INNER_ARMOR));
        this.outer = new BipedEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_OUTER_ARMOR));
        this.trims = ctx.getModelManager().getAtlas(TexturedRenderLayers.ARMOR_TRIMS_ATLAS_TEXTURE);
        this.skulls = SkullBlockEntityRenderer.getModels(ctx.getModelLoader());
        this.elytra = new ElytraEntityModel<>(ctx.getPart(EntityModelLayers.ELYTRA));
    }

    @Override
    public void renderForBone(MatrixStack matrices, Animatable animatable, GeoBone bone, RenderLayer renderType,
                              VertexConsumerProvider buffers, VertexConsumer buffer, float tickDelta, int light, int overlay) {
        if (!(entityRenderer.getCurrentEntity() instanceof LivingEntity entity)) return;
        if (Bones.is(bone, Bones.HEAD)) {
            piece(matrices, entity, bone, EquipmentSlot.HEAD, Shape.HEAD, buffers, light, outer.head, outer.hat);
            headItem(matrices, entity, bone, buffers, light, tickDelta);
        } else if (Bones.is(bone, Bones.BODY)) {
            piece(matrices, entity, bone, EquipmentSlot.CHEST, Shape.BODY, buffers, light, outer.body);
            piece(matrices, entity, bone, EquipmentSlot.LEGS, Shape.BODY, buffers, light, inner.body);
            elytra(matrices, entity, bone, buffers, light);
            cape(matrices, entity, bone, buffers, light, tickDelta);
        } else if (Bones.is(bone, Bones.RIGHT_ARM)) {
            piece(matrices, entity, bone, EquipmentSlot.CHEST, Shape.RIGHT_ARM, buffers, light, outer.rightArm);
        } else if (Bones.is(bone, Bones.LEFT_ARM)) {
            piece(matrices, entity, bone, EquipmentSlot.CHEST, Shape.LEFT_ARM, buffers, light, outer.leftArm);
        } else if (Bones.is(bone, Bones.RIGHT_LEG)) {
            piece(matrices, entity, bone, EquipmentSlot.LEGS, Shape.LEG, buffers, light, inner.rightLeg);
            piece(matrices, entity, bone, EquipmentSlot.FEET, Shape.LEG, buffers, light, outer.rightLeg);
        } else if (Bones.is(bone, Bones.LEFT_LEG)) {
            piece(matrices, entity, bone, EquipmentSlot.LEGS, Shape.LEG, buffers, light, inner.leftLeg);
            piece(matrices, entity, bone, EquipmentSlot.FEET, Shape.LEG, buffers, light, outer.leftLeg);
        } else return;
        buffers.getBuffer(renderType);
    }

    private void piece(MatrixStack matrices, LivingEntity entity, GeoBone bone, EquipmentSlot slot, Shape shape,
                       VertexConsumerProvider buffers, int light, ModelPart... parts) {
        ItemStack stack = entity.getEquippedStack(slot);
        if (!(stack.getItem() instanceof ArmorItem armor) || armor.getSlotType() != slot) return;
        boolean legs = slot == EquipmentSlot.LEGS;
        RegistryEntry<ArmorMaterial> material = armor.getMaterial();
        // The same default as vanilla: undyed leather keeps its brown color
        int dye = stack.isIn(ItemTags.DYEABLE)?ColorHelper.Argb.fullAlpha(DyedColorComponent.getColor(stack, -6265536)):-1;
        ArmorTrim trim = stack.get(DataComponentTypes.TRIM);

        matrices.push();
        fit(matrices, bone, shape);
        for (ModelPart part: parts) {
            part.setPivot(0, 0, 0);
            part.setAngles(0, 0, 0);
            part.visible = true;
            for (ArmorMaterial.Layer layer: material.value().layers()) {
                VertexConsumer consumer = buffers.getBuffer(RenderLayer.getArmorCutoutNoCull(layer.getTexture(legs)));
                part.render(matrices, consumer, light, OverlayTexture.DEFAULT_UV, layer.isDyeable()?dye:-1);
            }
            if (trim != null) {
                Sprite sprite = trims.getSprite(legs?trim.getLeggingsModelId(material):trim.getGenericModelId(material));
                VertexConsumer consumer = buffers.getBuffer(TexturedRenderLayers.getArmorTrims(trim.getPattern().value().decal()));
                part.render(matrices, sprite.getTextureSpecificVertexConsumer(consumer), light, OverlayTexture.DEFAULT_UV);
            }
            if (stack.hasGlint()) part.render(matrices, buffers.getBuffer(RenderLayer.getArmorEntityGlint()), light, OverlayTexture.DEFAULT_UV);
        }
        matrices.pop();
    }

    /** Anything on the head that is not armor: mob heads, carved pumpkin, blocks, items. Placed the way vanilla does it */
    private void headItem(MatrixStack matrices, LivingEntity entity, GeoBone bone, VertexConsumerProvider buffers, int light, float tickDelta) {
        ItemStack stack = entity.getEquippedStack(EquipmentSlot.HEAD);
        if (stack.isEmpty() || stack.getItem() instanceof ArmorItem armor && armor.getSlotType() == EquipmentSlot.HEAD) return;

        matrices.push();
        fit(matrices, bone, Shape.HEAD);
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof AbstractSkullBlock skull) {
            SkullBlock.SkullType type = skull.getSkullType();
            ProfileComponent owner = stack.get(DataComponentTypes.PROFILE);
            float limbPos = (entity.getVehicle() instanceof LivingEntity vehicle?vehicle:entity).limbAnimator.getPos(tickDelta);
            matrices.scale(1.1875f, -1.1875f, -1.1875f);
            matrices.translate(-0.5, 0, -0.5);
            SkullBlockEntityRenderer.renderSkull(null, 180, limbPos, matrices, buffers, light, skulls.get(type),
                    SkullBlockEntityRenderer.getRenderLayer(type, owner));
        } else {
            HeadFeatureRenderer.translate(matrices, false);
            MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer()
                    .renderItem(entity, stack, ModelTransformationMode.HEAD, false, matrices, buffers, light);
        }
        matrices.pop();
    }

    /** Elytra on the body bone, the way vanilla draws it on the body */
    private void elytra(MatrixStack matrices, LivingEntity entity, GeoBone bone, VertexConsumerProvider buffers, int light) {
        ItemStack stack = entity.getEquippedStack(EquipmentSlot.CHEST);
        if (!stack.isOf(Items.ELYTRA)) return;

        matrices.push();
        fit(matrices, bone, Shape.BODY);
        matrices.translate(0, 0, 0.125f);
        elytra.child = false;
        elytra.setAngles(entity, 0, 0, 0, 0, 0);
        VertexConsumer consumer = ItemRenderer.getArmorGlintConsumer(buffers, RenderLayer.getArmorCutoutNoCull(elytraTexture(entity)), stack.hasGlint());
        elytra.render(matrices, consumer, light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }

    /** The player's cape on the body bone, swinging the way vanilla does it. Not drawn together with elytra, like in vanilla */
    private void cape(MatrixStack matrices, LivingEntity entity, GeoBone bone, VertexConsumerProvider buffers, int light, float tickDelta) {
        if (!(entity instanceof AbstractClientPlayerEntity player) || player.isInvisible() || !player.isPartVisible(PlayerModelPart.CAPE)
                || player.getSkinTextures().capeTexture() == null || player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) return;
        if (!(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer vanilla)) return;

        double dx = MathHelper.lerp(tickDelta, player.prevCapeX, player.capeX) - MathHelper.lerp(tickDelta, player.prevX, player.getX());
        double dy = MathHelper.lerp(tickDelta, player.prevCapeY, player.capeY) - MathHelper.lerp(tickDelta, player.prevY, player.getY());
        double dz = MathHelper.lerp(tickDelta, player.prevCapeZ, player.capeZ) - MathHelper.lerp(tickDelta, player.prevZ, player.getZ());
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw)*MathHelper.RADIANS_PER_DEGREE;
        double sin = MathHelper.sin(bodyYaw), cos = -MathHelper.cos(bodyYaw);
        float lift = MathHelper.clamp((float) dy*10, -6, 32);
        float back = MathHelper.clamp((float) (dx*sin + dz*cos)*100, 0, 150);
        float side = MathHelper.clamp((float) (dx*cos - dz*sin)*100, -20, 20);
        float stride = MathHelper.lerp(tickDelta, player.prevStrideDistance, player.strideDistance);
        lift += MathHelper.sin(MathHelper.lerp(tickDelta, player.prevHorizontalSpeed, player.horizontalSpeed)*6)*32*stride;

        matrices.push();
        fit(matrices, bone, Shape.BODY);
        matrices.translate(0, 0, 0.125f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6 + back/2 + lift));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side/2));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - side/2));
        vanilla.getModel().renderCape(matrices, buffers.getBuffer(RenderLayer.getEntitySolid(player.getSkinTextures().capeTexture())), light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }

    /** The player's own elytra or cape texture if there is one, otherwise the standard elytra */
    private static Identifier elytraTexture(LivingEntity entity) {
        if (entity instanceof AbstractClientPlayerEntity player) {
            SkinTextures skin = player.getSkinTextures();
            if (skin.elytraTexture() != null) return skin.elytraTexture();
            if (skin.capeTexture() != null && player.isPartVisible(PlayerModelPart.CAPE)) return skin.capeTexture();
        }
        return ELYTRA;
    }

    /**
     * Moves and stretches the vanilla part onto the bone: its centre goes to the centre of the bone's own cubes,
     * its size becomes their size. A bone without cubes gets the part at its pivot, at vanilla size
     */
    private static void fit(MatrixStack matrices, GeoBone bone, Shape shape) {
        Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
        for (GeoCube cube: bone.getCubes()) {
            Vector3f cubeMin = new Vector3f(Float.MAX_VALUE), cubeMax = new Vector3f(-Float.MAX_VALUE);
            for (GeoQuad quad: cube.quads()) {
                for (GeoVertex vertex: quad.vertices()) {
                    cubeMin.min(vertex.position());
                    cubeMax.max(vertex.position());
                }
            }
            float inflate = (float) cube.inflate();
            min.min(cubeMin.add(inflate, inflate, inflate));
            max.max(cubeMax.sub(inflate, inflate, inflate));
        }
        if (min.x > max.x) {
            RenderUtil.translateToPivotPoint(matrices, bone);
            matrices.scale(-1, -1, 1);
            return;
        }
        matrices.translate((min.x + max.x)/2, (min.y + max.y)/2, (min.z + max.z)/2);
        matrices.scale(-1, -1, 1);
        matrices.scale((max.x - min.x)*16/shape.size.x, (max.y - min.y)*16/shape.size.y, (max.z - min.z)*16/shape.size.z);
        matrices.translate(-shape.center.x/16, -shape.center.y/16, -shape.center.z/16);
    }
}
