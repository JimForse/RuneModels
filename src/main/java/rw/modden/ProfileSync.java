package rw.modden;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import rw.modden.api.PlayMode;
import rw.modden.profile.ProfileTags;
import rw.modden.profile.Profile;
import java.util.ArrayList;
import java.util.List;

/** Sending profiles and playback commands to clients
 *  like a ServerNetworking, yeah */
public final class ProfileSync {
    private static boolean silent;

    private ProfileSync() {}

    public static void init() {
        PayloadTypeRegistry.playS2C().register(ProfilePayload.ID, ProfilePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayPayload.ID, PlayPayload.CODEC);
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            Profile profile = ProfileTags.read(entity);
            if (profile != null) sendProfile(player, entity, profile);
        });
        EntityTrackingEvents.STOP_TRACKING.register((entity, player) -> {
            if (ProfileTags.read(entity) != null) sendProfile(player, entity, null);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> syncSelf(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> syncSelf(newPlayer));
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (channels.contains(ProfilePayload.ID.id())) server.execute(() -> syncAll(handler.player));
        });
    }

    private static void syncSelf(ServerPlayerEntity player) {
        Profile profile = ProfileTags.read(player);
        if (profile != null) sendProfile(player, player, profile);
    }

    /** Everything this player should know: their own profile and the profiles of all entities they already see */
    private static void syncAll(ServerPlayerEntity player) {
        syncSelf(player);
        for (Entity entity: player.getEntityWorld().iterateEntities()) {
            if (entity == player || !PlayerLookup.tracking(entity).contains(player)) continue;
            Profile profile = ProfileTags.read(entity);
            if (profile != null) sendProfile(player, entity, profile);
        }
    }

    public static void silently(Runnable action) {
        boolean before = silent;
        silent = true;
        try { action.run(); } finally { silent = before; }
    }

    /** Called by a mixin when a "runemodels.*" tag is modified */
    public static void onTagsChanged(Entity entity) {
        if (silent || entity.getEntityWorld().isClient()) return;
        syncProfile(entity);
    }

    public static void syncProfile(Entity entity) {
        Profile profile = ProfileTags.read(entity);
        for (ServerPlayerEntity player: audience(entity)) sendProfile(player, entity, profile);
    }

    /** mode == null means "stop" */
    public static void sendPlay(Entity entity, String animation, PlayMode mode) {
        for (ServerPlayerEntity player: audience(entity)) {
            if (!ServerPlayNetworking.canSend(player, PlayPayload.ID)) continue;
            ServerPlayNetworking.send(player, new PlayPayload(entity.getId(), animation == null?"":animation, mode == null?-1:mode.ordinal()));
        }
    }

    /** profile == null means "remove the profile" */
    private static void sendProfile(ServerPlayerEntity player, Entity entity, Profile profile) {
        if (!ServerPlayNetworking.canSend(player, ProfilePayload.ID)) return;
        Profile p = profile == null?Profile.EMPTY:profile;
        ServerPlayNetworking.send(player, new ProfilePayload(entity.getId(), orEmpty(p.name()), orEmpty(p.model()),
                orEmpty(p.texture()), orEmpty(p.animations())));
    }

    private static String orEmpty(String s) { return s == null?"":s; }

    private static List<ServerPlayerEntity> audience(Entity entity) {
        List<ServerPlayerEntity> list = new ArrayList<>(PlayerLookup.tracking(entity));
        if (entity instanceof ServerPlayerEntity self && !list.contains(self)) list.add(self);
        return list;
    }
}