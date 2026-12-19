package rw.modden.client.mixin;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.EntityRendererFactories;
import net.minecraft.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rw.modden.client.render.RendererHolder;

import java.util.Map;

@Mixin(EntityRendererFactories.class)
public class EntityRenderersMixin {
    @Inject(method = "reloadEntityRenderers", at = @At("HEAD"))
    private static void runemodels$captureContext(EntityRendererFactory.Context ctx, CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?, ?>>> cir) {
        RendererHolder.setContext(ctx);
    }
}