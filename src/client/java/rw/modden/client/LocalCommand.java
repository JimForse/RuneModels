package rw.modden.client;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import rw.modden.api.IdleMode;
import rw.modden.client.api.ClientApi;
import rw.modden.profile.AnimationSets;
import rw.modden.profile.Profile;
import rw.modden.profile.SuggestionLists;

import java.util.function.Predicate;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.string;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/**
 * /rmlocal: like /runemodels, but only for this player's own eyes, without permissions and on any server.
 * Works on the entity under the crosshair, or on the player when there is none
 */
public final class LocalCommand {
    private LocalCommand() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(literal("rmlocal")
                .then(literal("set")
                        .then(literal("model").then(argument("model", string()).suggests((c, b) -> CommandSource.suggestMatching(CommandSuggestions.models(), b))
                                .executes(c -> apply(c, e -> ClientApi.setModel(e, getString(c, "model"))))
                                .then(argument("texture", string()).suggests((c, b) -> CommandSource.suggestMatching(CommandSuggestions.textures(), b))
                                        .executes(c -> apply(c, e -> ClientApi.setModel(e, getString(c, "model"), getString(c, "texture")))))))
                        .then(literal("texture").then(argument("texture", string()).suggests((c, b) -> CommandSource.suggestMatching(CommandSuggestions.textures(), b))
                                .executes(c -> apply(c, e -> ClientApi.setTexture(e, getString(c, "texture"))))))
                        .then(argument("name", string()).suggests((c, b) -> CommandSource.suggestMatching(SuggestionLists.names.get(), b))
                                .executes(c -> apply(c, e -> ClientApi.apply(e, getString(c, "name"))))))
                .then(literal("animlist")
                        .then(literal("set").then(argument("set", word())
                                .suggests((c, builder) -> CommandSource.suggestMatching(AnimationSets.names(), builder))
                                .executes(c -> apply(c, e -> ClientApi.setAnimationSet(e, getString(c, "set"))))))
                        .then(literal("remove").executes(c -> apply(c, e -> ClientApi.setAnimationSet(e, Profile.NO_ANIMATIONS)))))
                .then(literal("idle")
                        .then(literal("timer").executes(c -> idle(c, IdleMode.TIMER)))
                        .then(literal("loop").executes(c -> idle(c, IdleMode.LOOP)))
                        .then(literal("default").executes(c -> idle(c, null))))
                .then(literal("clear").executes(c -> apply(c, e -> {
                    ClientApi.clear(e);
                    return true;
                })))));
    }

    private static int idle(CommandContext<FabricClientCommandSource> c, IdleMode mode) {
        return apply(c, e -> {
            ClientApi.setIdleMode(e, mode);
            return true;
        });
    }

    private static int apply(CommandContext<FabricClientCommandSource> c, Predicate<Entity> action) {
        MinecraftClient client = c.getSource().getClient();
        Entity target = client.targetedEntity != null?client.targetedEntity:client.player;
        if (target == null) return 0;
        if (!action.test(target)) {
            c.getSource().sendError(Text.literal("Not applied to " + target.getName().getString() + ": files not found, see the log"));
            return 0;
        }
        c.getSource().sendFeedback(Text.literal("Applied to " + target.getName().getString() + " (only you see it)"));
        return 1;
    }
}
