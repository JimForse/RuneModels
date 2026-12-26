package rw.modden.client.render;

import net.minecraft.util.math.MathHelper;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.renderer.base.BoneSnapshots;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Smooth change between a custom animation and the vanilla pose. GeckoLib only blends its own animations with each other,
 * so without this a bone would jump the moment it passes from one to the other (for example, the head when idle starts)
 */
final class PoseBlend {
    private static final float LENGTH = 5;

    private BakedGeoModel model;
    private Set<String> animated = Set.of();
    private Map<GeoBone, float[]> last = new IdentityHashMap<>(), from;
    private float lastTime, startTime;

    /** Called when the pose of this frame is ready. time: the age of the entity in ticks */
    void apply(BakedGeoModel model, BoneSnapshots snapshots, Set<String> animated, float time) {
        // Another model, or the entity has not been drawn for a while: there is nothing to continue from
        if (this.model != model || Math.abs(time - lastTime) > LENGTH) from = null;
        else if (!animated.equals(this.animated)) {
            from = last;
            startTime = lastTime;
        }
        float left = 1 - (time - startTime)/LENGTH;
        if (left <= 0) from = null;
        float weight = Math.min(left, 1);

        this.model = model;
        this.animated = animated;
        last = new IdentityHashMap<>();
        lastTime = time;
        for (GeoBone bone: model.topLevelBones()) blend(bone, snapshots, weight*weight);
    }

    private void blend(GeoBone bone, BoneSnapshots snapshots, float weight) {
        float[] pose = read(bone);
        float[] old = from == null?null:from.get(bone);
        if (old != null) {
            for (int i=0;i<pose.length;i++) {
                float difference = old[i] - pose[i];
                // Rotations go the shortest way: a full turn is the same pose
                if (i < 3) difference -= MathHelper.TAU*Math.round(difference/MathHelper.TAU);
                pose[i] += difference*weight;
            }
            write(bone, snapshots, pose);
        }
        last.put(bone, pose);
        for (GeoBone child: bone.children()) blend(child, snapshots, weight);
    }

    private static float[] read(GeoBone bone) {
        BoneSnapshot b = bone.frameSnapshot;
        if (b == null) return new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1};
        return new float[]{b.getRotX(), b.getRotY(), b.getRotZ(), b.getTranslateX(), b.getTranslateY(), b.getTranslateZ(),
                b.getScaleX(), b.getScaleY(), b.getScaleZ()};
    }

    private static void write(GeoBone bone, BoneSnapshots snapshots, float[] v) {
        snapshots.get(bone).setRotation(v[0], v[1], v[2]).setTranslation(v[3], v[4], v[5]).setScale(v[6], v[7], v[8]);
    }

    /** Removes what GeckoLib has already put on the bones for this frame */
    static void rest(BakedGeoModel model) {
        for (GeoBone bone: model.topLevelBones()) rest(bone);
    }

    private static void rest(GeoBone bone) {
        if (bone.frameSnapshot != null) bone.frameSnapshot.setRotation(0, 0, 0).setTranslation(0, 0, 0).setScale(1, 1, 1);
        for (GeoBone child: bone.children()) rest(child);
    }
}
