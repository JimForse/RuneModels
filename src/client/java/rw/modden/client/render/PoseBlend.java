package rw.modden.client.render;

import net.minecraft.util.math.MathHelper;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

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
    void apply(BakedGeoModel model, Set<String> animated, float time) {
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
        for (GeoBone bone: model.topLevelBones()) blend(bone, weight*weight);
    }

    private void blend(GeoBone bone, float weight) {
        float[] pose = read(bone);
        float[] old = from == null?null:from.get(bone);
        if (old != null) {
            for (int i=0;i<pose.length;i++) {
                float difference = old[i] - pose[i];
                // Rotations go the shortest way: a full turn is the same pose
                if (i < 3) difference -= MathHelper.TAU*Math.round(difference/MathHelper.TAU);
                pose[i] += difference*weight;
            }
            write(bone, pose);
        }
        last.put(bone, pose);
        for (GeoBone child: bone.getChildBones()) blend(child, weight);
    }

    private static float[] read(GeoBone bone) {
        return new float[]{bone.getRotX(), bone.getRotY(), bone.getRotZ(), bone.getPosX(), bone.getPosY(), bone.getPosZ(),
                bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()};
    }

    private static void write(GeoBone bone, float[] v) {
        bone.updateRotation(v[0], v[1], v[2]);
        bone.updatePosition(v[3], v[4], v[5]);
        bone.updateScale(v[6], v[7], v[8]);
        // Otherwise GeckoLib would take the bone for an animated one in the next frame and leave it like this
        bone.resetStateChanges();
    }
}
