package rw.modden;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server -> client: the profile of an entity. Empty strings stand for "not set"; all of them empty means "no profile" */
public record ProfilePayload(int entityId, String name, String model, String texture, String animations) implements CustomPayload {
    public static final Id<ProfilePayload> ID = new Id<>(RuneModels.id("profile"));
    public static final PacketCodec<RegistryByteBuf, ProfilePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, ProfilePayload::entityId,
            PacketCodecs.STRING, ProfilePayload::name,
            PacketCodecs.STRING, ProfilePayload::model,
            PacketCodecs.STRING, ProfilePayload::texture,
            PacketCodecs.STRING, ProfilePayload::animations,
            ProfilePayload::new);

    @Override
    public Id<ProfilePayload> getId() { return ID; }
}
