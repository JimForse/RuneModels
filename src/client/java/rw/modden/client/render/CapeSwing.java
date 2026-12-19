package rw.modden.client.render;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/** How far the vanilla cape of a player swings right now, in degrees: back when moving, up when falling, sideways when turning */
public record CapeSwing(float lift, float back, float side) {
    public static CapeSwing of(AbstractClientPlayerEntity player, float tickDelta) {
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
        return new CapeSwing(lift, back, side);
    }
}
