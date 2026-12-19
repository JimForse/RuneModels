package rw.modden.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rw.modden.client.render.ClientProfiles;
import rw.modden.client.render.FirstPersonArm;
import rw.modden.profile.Names;
import rw.modden.profile.Profile;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    /** Texture-only profiles: the first-person arm and sleeve get the profile texture instead of the skin (the arm is always our own) */
    @ModifyVariable(method = {"renderRightArm", "renderLeftArm"}, at = @At("HEAD"), argsOnly = true)
    private Identifier runemodels$armTexture(Identifier skin) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        Profile profile = player == null?null:ClientProfiles.getUsable(player.getId());
        if (profile == null || profile.model() != null) return skin;
        Identifier id = Names.texture(profile.texture());
        return id != null?id:skin;
    }

    /** Model profiles: the arm bone from the geo model replaces the vanilla arm. Runs after the game has posed the arm */
    @Inject(method = "renderArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModelPart(Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IILnet/minecraft/client/texture/Sprite;)V"),
            cancellable = true)
    private void runemodels$modelArm(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin,
                                     ModelPart arm, boolean sleeve, CallbackInfo ci) {
        boolean right = arm == ((PlayerEntityRenderer<?>) (Object) this).getModel().rightArm;
        if (FirstPersonArm.render(arm, right, matrices, queue, light)) ci.cancel();
    }
}
