package rw.modden.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import rw.modden.IdlePayload;
import rw.modden.PlayPayload;
import rw.modden.ProfilePayload;
import rw.modden.api.IdleMode;
import rw.modden.api.PlayMode;
import rw.modden.client.api.ClientApi;
import rw.modden.client.render.ClientProfiles;
import rw.modden.profile.Profile;

public final class ClientNetwork {
    private ClientNetwork() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ProfilePayload.ID, (payload, context) -> context.client().execute(() -> {
            int id = payload.entityId();
            if (payload.name().isEmpty() && payload.model().isEmpty() && payload.texture().isEmpty()) ClientProfiles.clear(id);
            else ClientProfiles.set(id, new Profile(blankToNull(payload.name()), blankToNull(payload.model()),
                    blankToNull(payload.texture()), blankToNull(payload.animations())));
        }));

        ClientPlayNetworking.registerGlobalReceiver(IdlePayload.ID, (payload, context) -> context.client().execute(() ->
                ClientProfiles.setIdle(payload.entityId(), idleMode(payload.mode()))));

        ClientPlayNetworking.registerGlobalReceiver(PlayPayload.ID, (payload, context) -> context.client().execute(() -> {
            MinecraftClient client = context.client();
            Entity entity = client.world == null?null:client.world.getEntityById(payload.entityId());
            if (entity == null) return;
            if (payload.mode() < 0 || payload.animation().isEmpty()) { ClientApi.stopAnimation(entity); return; }
            PlayMode[] modes = PlayMode.values();
            if (payload.mode() < modes.length) ClientApi.playAnimation(entity, payload.animation(), modes[payload.mode()]);
        }));
    }

    private static IdleMode idleMode(int mode) {
        IdleMode[] modes = IdleMode.values();
        return mode < 0 || mode >= modes.length?null:modes[mode];
    }

    private static String blankToNull(String s) { return s.isEmpty()?null:s; }
}
