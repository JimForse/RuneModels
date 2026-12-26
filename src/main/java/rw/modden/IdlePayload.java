package rw.modden;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server -> client: the idle mode of an entity. mode == -1 means the default one */
public record IdlePayload(int entityId, int mode) implements CustomPayload {
    public static final Id<IdlePayload> ID = new Id<>(RuneModels.id("idle"));
    public static final PacketCodec<RegistryByteBuf, IdlePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, IdlePayload::entityId,
            PacketCodecs.VAR_INT, IdlePayload::mode,
            IdlePayload::new);

    @Override
    public Id<IdlePayload> getId() { return ID; }
}
