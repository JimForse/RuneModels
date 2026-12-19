package rw.modden.client.mixin;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rw.modden.client.render.ClientProfiles;
import rw.modden.client.render.StateData;
import rw.modden.profile.Names;
import rw.modden.profile.Profile;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> {
    @Shadow protected M model;

    /** Texture-only profiles: the texture goes into the render state, since the entity is not there when the state is drawn */
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void runemodels$rememberTexture(T entity, S state, float tickDelta, CallbackInfo ci) {
        Profile profile = ClientProfiles.getUsable(entity.getId());
        boolean textureOnly = profile != null && profile.model() == null && profile.texture() != null;
        state.addGeckolibData(StateData.TEXTURE, textureOnly?Names.texture(profile.texture()):null);
    }

    @Inject(method = "getRenderLayer", at = @At("HEAD"), cancellable = true)
    private void runemodels$textureOnly(S state, boolean showBody, boolean translucent, boolean showOutline, CallbackInfoReturnable<RenderLayer> cir) {
        Identifier id = state.getGeckolibData(StateData.TEXTURE);
        if (id == null) return;
        if (translucent) cir.setReturnValue(RenderLayers.itemEntityTranslucentCull(id));
        else if (showBody) cir.setReturnValue(this.model.getLayer(id));
        else cir.setReturnValue(showOutline?RenderLayers.outlineNoCull(id):null);
    }
}
