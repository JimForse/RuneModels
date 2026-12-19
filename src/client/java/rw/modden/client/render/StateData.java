package rw.modden.client.render;

import net.minecraft.util.Identifier;
import rw.modden.profile.Profile;
import software.bernie.geckolib.constant.dataticket.DataTicket;

/** What RuneModels keeps in a render state: the entity itself is gone by the time the state is drawn */
public final class StateData {
    /** The profile the model is drawn with. Its presence also marks the state as ours */
    public static final DataTicket<Profile> PROFILE = DataTicket.create("runemodels_profile", Profile.class);
    public static final DataTicket<Integer> ENTITY_ID = DataTicket.create("runemodels_entity_id", Integer.class);
    /** Texture-only profiles: the texture that replaces the vanilla one */
    public static final DataTicket<Identifier> TEXTURE = DataTicket.create("runemodels_texture", Identifier.class);

    private StateData() {}
}
