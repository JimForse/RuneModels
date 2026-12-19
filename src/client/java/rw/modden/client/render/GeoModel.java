package rw.modden.client.render;

import net.minecraft.util.Identifier;
import rw.modden.profile.Names;
import rw.modden.profile.Profile;
import software.bernie.geckolib.renderer.base.GeoRenderState;

public class GeoModel extends software.bernie.geckolib.model.GeoModel<Animatable> {
    private Profile current = Profile.EMPTY;

    /** GeckoLib asks for the animation file without a render state: the renderer sets the profile before each entity */
    public void setCurrent(Profile profile) { this.current = profile; }

    @Override
    public Identifier getModelResource(GeoRenderState state) {
        return Names.model(profile(state).model());
    }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        return Names.texture(profile(state).texture());
    }

    @Override
    public Identifier getAnimationResource(Animatable a) {
        return Names.animation(current.model());
    }

    private Profile profile(GeoRenderState state) {
        Profile profile = state.getGeckolibData(StateData.PROFILE);
        return profile == null?current:profile;
    }
}
