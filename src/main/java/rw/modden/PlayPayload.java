package rw.modden;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server -> client: play an animation on an entity. mode == -1 or an empty animation means "stop" */
public record PlayPayload(int entityId, String animation, int mode) implements CustomPayload {
    public static final Id<PlayPayload> ID = new Id<>(RuneModels.id("play"));
    public static final PacketCodec<RegistryByteBuf, PlayPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, PlayPayload::entityId,
            PacketCodecs.STRING, PlayPayload::animation,
            PacketCodecs.VAR_INT, PlayPayload::mode,
            PlayPayload::new);

    @Override
    public Id<PlayPayload> getId() { return ID; }
}
