package rw.modden.profile;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Names offered in command suggestions. Only the client knows which files it has, so the client fills these in;
 * the suggestions are also computed on the client, so a dedicated server never needs them
 */
public final class SuggestionLists {
    public static volatile Supplier<Collection<String>> names = List::of, models = List::of, textures = List::of, animations = List::of;

    private SuggestionLists() {}
}
