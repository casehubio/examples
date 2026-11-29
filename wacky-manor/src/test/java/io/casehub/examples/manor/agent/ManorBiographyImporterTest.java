package io.casehub.examples.manor.agent;

import io.casehub.examples.manor.model.ProfileMode;
import io.casehub.neocortex.memory.seeding.biography.BiographyLoader;
import io.casehub.neocortex.memory.seeding.biography.BiographyProfile;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B2 of {@code docs/EMERGENT-PROFILE-PLAN.md}: each character with a biography gets it imported,
 * under its world id, in every profile, read from the classpath (not from a path relative to the
 * working directory).
 */
class ManorBiographyImporterTest {

    @ParameterizedTest
    @EnumSource(ProfileMode.class)
    void every_character_with_a_biography_gets_it_imported(ProfileMode profile) {
        var built = ProfileCharacterWiringTest.build(profile);
        var worldIds = built.pipeline().cognitions().keySet();

        var received = new HashMap<String, BiographyProfile>();
        var sources = ManorBiographyImporter.importAll(
                worldIds, built.ids(), new BiographyLoader(),
                (bio, agentId, tenant) -> received.put(agentId, bio), "wacky-manor");

        var withBiography = Map.of(
                "penelope-pitstop", true, "hooded-claw", true, "peter-perfect", true,
                "dick-dastardly", true, "ant-hill-mob", true);
        for (String original : withBiography.keySet()) {
            String worldId = built.ids().worldId(original);
            if (!worldIds.contains(worldId)) continue;
            assertThat(received)
                    .as("%s: biography of %s imported under world id %s", profile, original, worldId)
                    .containsKey(worldId);
            assertThat(received.get(worldId).lifeEvents())
                    .as("%s %s: life events", profile, worldId).isNotEmpty();
            assertThat(sources.get(worldId))
                    .as("%s %s: biography read from the classpath, not relative to the working directory",
                        profile, worldId)
                    .isAbsolute();
        }
        assertThat(received).as("%s: biographies imported", profile).isNotEmpty();
    }
}
