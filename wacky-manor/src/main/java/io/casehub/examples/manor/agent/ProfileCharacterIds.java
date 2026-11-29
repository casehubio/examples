package io.casehub.examples.manor.agent;

import io.casehub.eidos.api.AgentRegistry;
import io.casehub.examples.manor.engine.WorldState;
import io.casehub.examples.manor.model.ProfileMode;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * The one mapping between a character's id in the running world and its original id.
 *
 * <p>Descriptors, social configs and biographies are keyed by the original id (for example
 * {@code penelope-pitstop}). The GENERIC profile renames characters in the world to the slug of
 * the descriptor's display name (for example {@code clara-bellingham}); every other profile keeps
 * the original ids. Every lookup of a per-character resource from a world id goes through
 * {@link #originalId(String)}.
 */
public final class ProfileCharacterIds {

    private static final ProfileCharacterIds IDENTITY = new ProfileCharacterIds(Map.of());

    private final Map<String, String> worldIdByOriginal;
    private final Map<String, String> originalByWorldId;

    private ProfileCharacterIds(Map<String, String> worldIdByOriginal) {
        this.worldIdByOriginal = Map.copyOf(worldIdByOriginal);
        var reverse = new HashMap<String, String>();
        worldIdByOriginal.forEach((original, world) -> reverse.put(world, original));
        this.originalByWorldId = Map.copyOf(reverse);
    }

    /** Ids are unchanged. */
    public static ProfileCharacterIds identity() {
        return IDENTITY;
    }

    /**
     * The mapping for {@code profile}: in GENERIC each original id whose descriptor has a display
     * name maps to the slug of that name; in every other profile the ids are unchanged.
     */
    public static ProfileCharacterIds forProfile(ProfileMode profile, Collection<String> originalIds,
                                                 AgentRegistry registry, String tenantId) {
        if (profile != ProfileMode.GENERIC || registry == null) {
            return IDENTITY;
        }
        var map = new HashMap<String, String>();
        for (String original : originalIds) {
            registry.findById(original, tenantId).ifPresent(desc -> {
                if (desc.name() != null && !desc.name().isBlank()) {
                    String worldId = WorldState.slug(desc.name());
                    if (!worldId.equals(original)) {
                        map.put(original, worldId);
                    }
                }
            });
        }
        return new ProfileCharacterIds(map);
    }

    /** The world id of the character whose original id is {@code originalId}. */
    public String worldId(String originalId) {
        return worldIdByOriginal.getOrDefault(originalId, originalId);
    }

    /** The original id (descriptor, social config, biography key) of a world id. */
    public String originalId(String worldId) {
        return originalByWorldId.getOrDefault(worldId, worldId);
    }

    /** Original id to world id, only for renamed characters. */
    public Map<String, String> renamed() {
        return worldIdByOriginal;
    }

    /** World id to original id, only for renamed characters. */
    public Map<String, String> reverse() {
        return originalByWorldId;
    }
}
