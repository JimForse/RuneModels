package rw.modden.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import software.bernie.geckolib.cache.GeckoLibResources;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * GeckoLib 5 only reads geckolib/models and geckolib/animations. The folders of GeckoLib 4, geo and animations,
 * are read too, so the same resource pack works on every version of the mod. A file in the new folder wins over one with the same name in the old one
 */
@Mixin(value = GeckoLibResources.class, remap = false)
public class GeckoLibResourcesMixin {
    private static final String MODELS = "geckolib/models", ANIMATIONS = "geckolib/animations";
    private static final String OLD_MODELS = "geo", OLD_ANIMATIONS = "animations";

    /** The lambda in loadResources that lists the files of one folder */
    @WrapOperation(method = "lambda$loadResources$11", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/resource/ResourceManager;findResources(Ljava/lang/String;Ljava/util/function/Predicate;)Ljava/util/Map;"))
    private static Map<Identifier, Resource> runemodels$oldFolders(ResourceManager manager, String folder, Predicate<Identifier> filter,
                                                                   Operation<Map<Identifier, Resource>> original) {
        Map<Identifier, Resource> found = original.call(manager, folder, filter);
        String old = folder.equals(MODELS)?OLD_MODELS:folder.equals(ANIMATIONS)?OLD_ANIMATIONS:null;
        if (old == null) return found;
        Set<Identifier> names = new HashSet<>();
        for (Identifier id: found.keySet()) names.add(GeckoLibResources.stripPrefixAndSuffix(id));
        Map<Identifier, Resource> all = new HashMap<>(found);
        original.call(manager, old, filter).forEach((id, resource) -> {
            if (!names.contains(GeckoLibResources.stripPrefixAndSuffix(id))) all.put(id, resource);
        });
        return all;
    }

    /** geo/name.geo.json and animations/name.animation.json get the same bare name as the files in the new folders */
    @ModifyReturnValue(method = "stripPrefixAndSuffix", at = @At("RETURN"))
    private static Identifier runemodels$stripOldFolder(Identifier stripped, @Local(argsOnly = true) Identifier id) {
        String path = id.getPath();
        String folder = path.startsWith(OLD_MODELS + "/")?OLD_MODELS:path.startsWith(OLD_ANIMATIONS + "/")?OLD_ANIMATIONS:null;
        if (folder == null || !stripped.getPath().startsWith(folder + "/")) return stripped;
        return stripped.withPath(stripped.getPath().substring(folder.length() + 1));
    }
}
