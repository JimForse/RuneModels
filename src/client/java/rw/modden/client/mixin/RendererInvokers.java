package rw.modden.client.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.StuckObjectsFeatureRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

public final class RendererInvokers {
    private RendererInvokers() {}

    @Mixin(EntityRenderer.class)
    public interface Base {
        @Invoker("getShadowRadius") float runemodels$getShadowRadius(EntityRenderState state);
        @Invoker("getShadowOpacity") float runemodels$getShadowOpacity(EntityRenderState state);
        @Invoker("renderLabelIfPresent") void runemodels$renderLabelIfPresent(EntityRenderState state, MatrixStack matrices,
                                                                              OrderedRenderCommandQueue queue, CameraRenderState camera);
    }

    @Mixin(LivingEntityRenderer.class)
    public interface Living {
        @Invoker("scale") void runemodels$scale(LivingEntityRenderState state, MatrixStack matrices);
        @Invoker("setupTransforms") void runemodels$setupTransforms(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseScale);
    }

    @Mixin(StuckObjectsFeatureRenderer.class)
    public interface Stuck {
        @Invoker("renderObject") void runemodels$renderObject(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                                              float directionX, float directionY, float directionZ, int outlineColor);
    }
}
