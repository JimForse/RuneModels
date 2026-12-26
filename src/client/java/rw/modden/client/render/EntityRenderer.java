package rw.modden.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import rw.modden.client.mixin.RendererInvokers;
import rw.modden.profile.Names;
import rw.modden.profile.Profile;
import software.bernie.geckolib.cache.GeckoLibResources;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.loading.json.raw.ModelProperties;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.RenderPassInfo;

import java.util.Set;

/**
 * A single renderer for all creatures with a profile.
 * Its render state is the one the vanilla renderer makes and fills, so vanilla rotation, scale, name and shadow all work with it
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public class EntityRenderer extends GeoReplacedEntityRenderer<Animatable, Entity, EntityRenderState> {
    private final GeoModel runeModel;

    public EntityRenderer(EntityRendererFactory.Context ctx) {
        this(ctx, new GeoModel());
    }

    private EntityRenderer(EntityRendererFactory.Context ctx, GeoModel model) {
        super(ctx, model, new Animatable(model));
        this.runeModel = model;
        withRenderLayer(new ArmorLayer(this, ctx));
        withRenderLayer(new HeldItemLayer(this));
        withRenderLayer(new StuckObjectsLayer(this, ctx));
    }

    /** The renderer vanilla uses for this entity: the dispatcher swaps in ours only for drawing the entity itself */
    private static net.minecraft.client.render.entity.EntityRenderer vanilla(Entity entity) {
        return MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity);
    }
    private static net.minecraft.client.render.entity.EntityRenderer vanilla(EntityRenderState state) {
        return MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(state);
    }

    /** The same kind of state vanilla makes: a player gets a player state, which the vanilla player renderer expects */
    @Override
    public EntityRenderState createRenderState(Animatable animatable, Entity entity) {
        return (EntityRenderState) vanilla(entity).createRenderState();
    }

    @Override
    public void updateRenderState(Entity entity, EntityRenderState state, float tickDelta) {
        Profile profile = ClientProfiles.getUsable(entity.getId());
        if (profile == null) profile = Profile.EMPTY;
        runeModel.setCurrent(profile);
        vanilla(entity).updateRenderState(entity, state, tickDelta);
        state.addGeckolibData(StateData.PROFILE, profile);
        state.addGeckolibData(StateData.ENTITY_ID, entity.getId());
        fillRenderState(getAnimatable(), entity, state, tickDelta);
    }

    @Override
    public void render(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        Profile profile = state.getGeckolibData(StateData.PROFILE);
        if (profile == null || profile.model() == null) return;
        runeModel.setCurrent(profile);
        super.render(state, matrices, queue, camera);
    }

    /** For example, a sneaking player is drawn a little lower */
    @Override
    public Vec3d getPositionOffset(EntityRenderState state) {
        return vanilla(state).getPositionOffset(state);
    }

    /** The name the vanilla way: for players it also shows the scoreboard line under the name */
    @Override
    protected void renderLabelIfPresent(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        ((RendererInvokers.Base) vanilla(state)).runemodels$renderLabelIfPresent(state, matrices, queue, camera);
    }

    /**
     * Translucent like the vanilla player, so half-transparent pixels of the texture blend instead of being cut.
     * An invisible entity keeps GeckoLib's choice: nothing (or only the glowing outline) for a viewer who cannot see it,
     * see-through for one who can; its armor and held items are still drawn
     */
    @Override
    public RenderLayer getRenderType(EntityRenderState state, Identifier texture) {
        return state.invisible?super.getRenderType(state, texture):RenderLayers.entityTranslucent(texture);
    }

    /** The shadow is made with the renderer that made the state, so its size comes from the vanilla renderer */
    @Override
    protected float getShadowRadius(EntityRenderState state) {
        return ((RendererInvokers.Base) vanilla(state)).runemodels$getShadowRadius(state);
    }

    @Override
    protected float getShadowOpacity(EntityRenderState state) {
        return ((RendererInvokers.Base) vanilla(state)).runemodels$getShadowOpacity(state);
    }

    /** Vanilla whole-body rotation instead of GeckoLib's: it also knows elytra flight, swimming and mob-specific poses */
    @Override
    protected void applyRotations(RenderPassInfo<EntityRenderState> info, MatrixStack matrices, float scale) {
        if (info.renderState() instanceof LivingEntityRenderState living && vanilla(living) instanceof LivingEntityRenderer<?, ?, ?> renderer)
            ((RendererInvokers.Living) renderer).runemodels$setupTransforms(living, matrices, living.bodyYaw, living.baseScale);
        else super.applyRotations(info, matrices, scale);
    }

    /** The same size as the vanilla entity: players are drawn at 15/16, some babies are smaller, ghasts are bigger... */
    @Override
    public void scaleModelForRender(RenderPassInfo<EntityRenderState> info, float widthScale, float heightScale) {
        super.scaleModelForRender(info, widthScale, heightScale);
        if (info.renderState() instanceof LivingEntityRenderState living && vanilla(living) instanceof LivingEntityRenderer<?, ?, ?> renderer)
            ((RendererInvokers.Living) renderer).runemodels$scale(living, info.poseStack());
    }

    /** After the custom animation: the vanilla pose on the bones it does not move */
    @Override
    public void adjustModelBonesForRender(RenderPassInfo<EntityRenderState> info, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(info, snapshots);
        Long instanceId = info.renderState().getGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID);
        if (!(info.renderState() instanceof LivingEntityRenderState living) || instanceId == null) return;
        Set<String> animated = getAnimatable().animatedBones(instanceId);
        if (getAnimatable().isStopped(instanceId)) PoseBlend.rest(info.model());
        VanillaPose.apply(living, info.model(), snapshots, animated);
        getAnimatable().blend(instanceId).apply(info.model(), snapshots, animated, living.age);
    }

    /**
     * A tall model can stick out of the vanilla bounding box, so the entity is also drawn when only its model is on screen.
     * Uses the visible bounds Blockbench writes into the model file
     */
    public static boolean isModelVisible(Entity entity, Frustum frustum, double x, double y, double z) {
        Profile profile = ClientProfiles.getUsable(entity.getId());
        if (profile == null || profile.model() == null || !entity.shouldRender(x, y, z)) return false;
        BakedGeoModel model = GeckoLibResources.getBakedModels().cache().get(Names.model(profile.model()));
        ModelProperties properties = model == null?null:model.properties();
        if (properties == null || properties.visibleBoundsWidth() == null || properties.visibleBoundsHeight() == null) return false;
        double width = properties.visibleBoundsWidth(), height = properties.visibleBoundsHeight();
        Vec3d offset = properties.visibleBoundsOffset();
        double centerY = entity.getY() + (offset != null?offset.y:0);
        return frustum.isVisible(new Box(entity.getX() - width/2, centerY - height/2, entity.getZ() - width/2,
                entity.getX() + width/2, centerY + height/2, entity.getZ() + width/2));
    }
}
