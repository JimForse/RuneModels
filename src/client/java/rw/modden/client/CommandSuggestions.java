package rw.modden.client;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import rw.modden.RuneModels;
import rw.modden.profile.SuggestionLists;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.object.BakedAnimations;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Fills the command suggestions with the models, textures and animations this client has loaded */
public final class CommandSuggestions implements SimpleSynchronousResourceReloadListener {
    private static final String TEXTURES = "textures/entity/";
    // Textures are only collected on a resource reload: unlike models, the game keeps no ready list of them
    private static volatile List<Identifier> textures = List.of();

    public static void register() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new CommandSuggestions());
        SuggestionLists.models = CommandSuggestions::models;
        SuggestionLists.textures = CommandSuggestions::textures;
        SuggestionLists.animations = CommandSuggestions::animations;
        SuggestionLists.names = () -> {
            Set<String> names = new TreeSet<>(models());
            names.addAll(textures());
            return names;
        };
    }

    @Override
    public Identifier getFabricId() {
        return RuneModels.id("command_suggestions");
    }

    @Override
    public void reload(ResourceManager manager) {
        textures = new ArrayList<>(manager.findResources(TEXTURES.substring(0, TEXTURES.length() - 1), id -> id.getPath().endsWith(".png")).keySet());
    }

    public static Collection<String> models() {
        Set<String> names = new TreeSet<>();
        for (Identifier id: GeckoLibCache.getBakedModels().keySet()) {
            String path = id.getPath();
            if (path.startsWith("geo/") && path.endsWith(".geo.json")) names.add(name(id.getNamespace(), path.substring(4, path.length() - 9)));
        }
        return names;
    }

    /** Only our own textures and those of namespaces that have models: otherwise every vanilla mob texture would be offered */
    public static Collection<String> textures() {
        Set<String> namespaces = new TreeSet<>();
        namespaces.add(RuneModels.MOD_ID);
        for (Identifier id: GeckoLibCache.getBakedModels().keySet()) namespaces.add(id.getNamespace());
        Set<String> names = new TreeSet<>();
        for (Identifier id: textures) {
            String path = id.getPath();
            if (namespaces.contains(id.getNamespace())) names.add(name(id.getNamespace(), path.substring(TEXTURES.length(), path.length() - 4)));
        }
        return names;
    }

    public static Collection<String> animations() {
        Set<String> names = new TreeSet<>();
        for (BakedAnimations baked: GeckoLibCache.getBakedAnimations().values()) names.addAll(baked.animations().keySet());
        return names;
    }

    /** As it has to be typed: our own names as they are, other namespaces in quotes (a colon needs them) */
    private static String name(String namespace, String path) {
        return namespace.equals(RuneModels.MOD_ID)?path:"\"" + namespace + ":" + path + "\"";
    }
}
