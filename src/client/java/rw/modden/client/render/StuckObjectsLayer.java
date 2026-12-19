package rw.modden.client.render;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.StuckArrowsFeatureRenderer;
import net.minecraft.client.render.entity.feature.StuckStingersFeatureRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;
import rw.modden.client.mixin.RendererInvokers;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.GeoQuad;
import software.bernie.geckolib.cache.model.GeoVertex;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Arrows and bee stingers stuck in a player, spread over the cubes of the geo model the way vanilla spreads them over its parts */
public class StuckObjectsLayer extends GeoRenderLayer<Animatable, Entity, EntityRenderState> {
    private final RendererInvokers.Stuck arrows, stingers;

    @SuppressWarnings({"rawtypes", "unchecked"})
    public StuckObjectsLayer(EntityRenderer renderer, EntityRendererFactory.Context ctx) {
        super(renderer);
        // Only their "draw one object" part is used, and it never touches the parent renderer, so none is given
        this.arrows = (RendererInvokers.Stuck) new StuckArrowsFeatureRenderer(null, ctx);
        this.stingers = (RendererInvokers.Stuck) new StuckStingersFeatureRenderer(null, ctx);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<EntityRenderState> info, BiConsumer<GeoBone, PerBoneRender<EntityRenderState>> consumer) {
        if (!(info.renderState() instanceof PlayerEntityRenderState player) || player.stuckArrowCount + player.stingerCount == 0) return;
        List<CuboidGeoBone> bones = withCubes(info.model().topLevelBones(), new ArrayList<>());
        for (CuboidGeoBone bone: bones) consumer.accept(bone, (i, b, queue) -> render(i, bone, bones, queue));
    }

    private void render(RenderPassInfo<EntityRenderState> info, CuboidGeoBone bone, List<CuboidGeoBone> bones, OrderedRenderCommandQueue queue) {
        PlayerEntityRenderState player = (PlayerEntityRenderState) info.renderState();
        MatrixStack matrices = info.poseStack();
        bone.translateAwayFromPivotPoint(matrices);
        render(matrices, queue, player, bone, bones, arrows, player.stuckArrowCount, info.packedLight());
        render(matrices, queue, player, bone, bones, stingers, player.stingerCount, info.packedLight());
    }

    /** The same random sequence every frame (seeded with the entity id), so the objects stay where they are */
    private static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, PlayerEntityRenderState player, CuboidGeoBone bone,
                               List<CuboidGeoBone> bones, RendererInvokers.Stuck renderer, int count, int light) {
        Random random = Random.create(player.id);
        for (int i=0;i<count;i++) {
            CuboidGeoBone target = bones.get(random.nextInt(bones.size()));
            GeoCube cube = target.cubes[random.nextInt(target.cubes.length)];
            float x = random.nextFloat(), y = random.nextFloat(), z = random.nextFloat();
            if (target != bone) continue;
            Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
            for (GeoQuad quad: cube.quads()) {
                for (GeoVertex vertex: quad.vertices()) {
                    min.min(new Vector3f(vertex.posX(), vertex.posY(), vertex.posZ()));
                    max.max(new Vector3f(vertex.posX(), vertex.posY(), vertex.posZ()));
                }
            }
            matrices.push();
            matrices.translate(MathHelper.lerp(x, min.x, max.x), MathHelper.lerp(y, min.y, max.y), MathHelper.lerp(z, min.z, max.z));
            matrices.scale(-1, -1, 1);
            renderer.runemodels$renderObject(matrices, queue, light, -(x*2 - 1), -(y*2 - 1), -(z*2 - 1), player.outlineColor);
            matrices.pop();
        }
    }

    private static List<CuboidGeoBone> withCubes(GeoBone[] bones, List<CuboidGeoBone> out) {
        for (GeoBone bone: bones) {
            if (bone instanceof CuboidGeoBone cuboid && cuboid.cubes.length > 0) out.add(cuboid);
            withCubes(bone.children(), out);
        }
        return out;
    }
}
