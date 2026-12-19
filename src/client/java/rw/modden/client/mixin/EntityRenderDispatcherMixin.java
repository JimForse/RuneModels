package rw.modden.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rw.modden.client.render.ClientProfiles;
import rw.modden.client.render.EntityRenderer;
import rw.modden.client.render.RendererHolder;
import rw.modden.client.render.StateData;
import rw.modden.profile.Profile;

@Mixin(EntityRenderManager.class)
public class EntityRenderDispatcherMixin {
    /**
     * Swaps the renderer only when the entity is drawn in the world, in both steps: making its render state and drawing it.
     * Other callers of getRenderer (first-person hand, light, culling) keep the vanilla renderer,
     * because some of them cast it to a specific type (e.g. PlayerEntityRenderer)
     */
    @WrapOperation(method = "getAndUpdateRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/EntityRenderManager;getRenderer(Lnet/minecraft/entity/Entity;)Lnet/minecraft/client/render/entity/EntityRenderer;"))
    private net.minecraft.client.render.entity.EntityRenderer<?, ?> runemodels$override(EntityRenderManager manager, Entity entity,
                                                                                       Operation<net.minecraft.client.render.entity.EntityRenderer<?, ?>> original) {
        Profile profile = ClientProfiles.getUsable(entity.getId());
        if (profile != null && profile.model() != null) {
            EntityRenderer renderer = RendererHolder.get();
            if (renderer != null) return renderer;
        }
        return original.call(manager, entity);
    }

    /** A state made by our renderer carries its profile */
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/EntityRenderManager;getRenderer(Lnet/minecraft/client/render/entity/state/EntityRenderState;)Lnet/minecraft/client/render/entity/EntityRenderer;"))
    private net.minecraft.client.render.entity.EntityRenderer<?, ?> runemodels$overrideState(EntityRenderManager manager, EntityRenderState state,
                                                                                            Operation<net.minecraft.client.render.entity.EntityRenderer<?, ?>> original) {
        if (state.getGeckolibData(StateData.PROFILE) != null) {
            EntityRenderer renderer = RendererHolder.get();
            if (renderer != null) return renderer;
        }
        return original.call(manager, state);
    }

    /** The vanilla check first; an entity with a tall model is also drawn when only its model is on screen */
    @WrapOperation(method = "shouldRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/EntityRenderer;shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/Frustum;DDD)Z"))
    private boolean runemodels$modelBounds(net.minecraft.client.render.entity.EntityRenderer<?, ?> renderer, Entity entity, Frustum frustum,
                                           double x, double y, double z, Operation<Boolean> original) {
        return original.call(renderer, entity, frustum, x, y, z) || EntityRenderer.isModelVisible(entity, frustum, x, y, z);
    }
}
