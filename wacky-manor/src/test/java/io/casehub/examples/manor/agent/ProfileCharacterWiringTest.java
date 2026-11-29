package io.casehub.examples.manor.agent;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentMatch;
import io.casehub.eidos.api.AgentQuery;
import io.casehub.eidos.api.AgentRegistry;
import io.casehub.eidos.api.ConstraintSeverity;
import io.casehub.examples.manor.ManorConstants;
import io.casehub.examples.manor.ProfileAwareDescriptorRegistrar;
import io.casehub.examples.manor.model.ProfileMode;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B1 and B3 of {@code docs/EMERGENT-PROFILE-PLAN.md}: every profile's characters get their
 * descriptor (hard constraints, derived personality) and their PID-5 facets reach derivation.
 * The world ids are produced the way {@link PlaybookOrchestrator} produces them.
 */
class ProfileCharacterWiringTest {

    private static final String TENANT = ManorConstants.TENANCY_ID;

    record Built(ManorCognitivePipeline pipeline, ProfileCharacterIds ids,
                 Map<String, SocialConfig> originalConfigs, AgentRegistry registry) {}

    static Built build(ProfileMode profile) {
        var registry = new MapAgentRegistry();
        new ProfileAwareDescriptorRegistrar(profile, null).descriptors().forEach(registry::register);

        // As PlaybookOrchestrator: only characters of this profile (those with a descriptor) are in the world.
        var originalConfigs = new HashMap<String, SocialConfig>();
        ManorSocialConfigLoader.loadForProfile(profile.name()).forEach((id, cfg) -> {
            if (registry.findById(id, TENANT).isPresent()) originalConfigs.put(id, cfg);
        });
        var ids = ProfileCharacterIds.forProfile(profile, originalConfigs.keySet(), registry, TENANT);
        var worldConfigs = new HashMap<String, SocialConfig>();
        originalConfigs.forEach((original, cfg) ->
                worldConfigs.put(ids.worldId(original), cfg.remapIds(ids.renamed())));

        var pipeline = ManorCognitivePipelineBuilder
                .create(new InMemoryMindMapStore(), TENANT, new InMemoryCbrRecordStore())
                .agentRegistry(registry)
                .characterIds(ids)
                .socialConfigs(worldConfigs)
                .seedDrives(false)
                .seedCaps(false)
                .seedFormationMemories(false)
                .seedGoals(false)
                .seedPeople(false)
                .build();
        return new Built(pipeline, ids, originalConfigs, registry);
    }

    @ParameterizedTest
    @EnumSource(ProfileMode.class)
    void every_character_gets_its_descriptor_constraints_and_a_derived_personality(ProfileMode profile) {
        var built = build(profile);
        var neutral = CognitiveDerivationEngine.derive(new DescriptorView("x", null, List.of(), List.of(), null));

        assertThat(built.pipeline().cognitions()).isNotEmpty();
        for (var entry : built.pipeline().cognitions().entrySet()) {
            String worldId = entry.getKey();
            var desc = built.registry().findById(built.ids().originalId(worldId), TENANT).orElseThrow();
            var hard = desc.constraints().stream().filter(c -> c.severity() == ConstraintSeverity.HARD).toList();

            assertThat(entry.getValue().constraints())
                    .as("%s %s: constraints from its descriptor", profile, worldId)
                    .containsAll(hard)
                    .hasSize(desc.constraints().size());
            assertThat(entry.getValue().cognitiveDefaults().moodBaseline())
                    .as("%s %s: personality derived from its descriptor, not the neutral one", profile, worldId)
                    .isNotEqualTo(neutral.moodBaseline());
        }
    }

    @ParameterizedTest
    @EnumSource(ProfileMode.class)
    void personality_facets_reach_derivation(ProfileMode profile) {
        var built = build(profile);
        var cognitions = built.pipeline().cognitions();

        for (var entry : cognitions.entrySet()) {
            String original = built.ids().originalId(entry.getKey());
            var facets = built.originalConfigs().get(original).personalityFacets();
            if (facets.isEmpty()) continue;

            CognitiveDefaults withFacets = entry.getValue().cognitiveDefaults();
            var desc = built.registry().findById(original, TENANT).orElseThrow();
            var axesOnly = CognitiveDerivationEngine.derive(ManorCognitiveSetup.toDescriptorView(
                    desc, built.originalConfigs().get(original)).withFacets(List.of()));

            assertThat(withFacets.descriptor().personalityFacets())
                    .as("%s %s: facets in the derivation input", profile, original)
                    .hasSize(facets.size());
            assertThat(java.util.Arrays.asList(withFacets.appraisalWeights(), withFacets.habituationConfig(),
                               withFacets.recurringThoughtConfig()))
                    .as("%s %s: facet-driven fields differ from the axes-only derivation", profile, original)
                    .isNotEqualTo(java.util.Arrays.asList(axesOnly.appraisalWeights(), axesOnly.habituationConfig(),
                                          axesOnly.recurringThoughtConfig()));
        }

        // Hostility 40 (ant-hill-mob) lowers negative reactivity below neutral.
        var mob = cognitions.get(built.ids().worldId("ant-hill-mob"));
        if (mob != null) {
            assertThat(mob.cognitiveDefaults().appraisalWeights().negativeReactivity())
                    .as("%s ant-hill-mob negative reactivity", profile).isNotEqualTo(1.0);
        }
        // Callousness 90 vs 5: different relationship weight.
        var claw = cognitions.get(built.ids().worldId("hooded-claw"));
        var penelope = cognitions.get(built.ids().worldId("penelope-pitstop"));
        if (claw != null && penelope != null) {
            assertThat(claw.cognitiveDefaults().appraisalWeights().relationshipWeight())
                    .as("%s hooded-claw vs penelope-pitstop relationship weight", profile)
                    .isNotEqualTo(penelope.cognitiveDefaults().appraisalWeights().relationshipWeight());
        }
    }

    /** Map-backed registry; the app's lookups are {@code findById} only. */
    static final class MapAgentRegistry implements AgentRegistry {
        private final Map<String, AgentDescriptor> byId = new ConcurrentHashMap<>();

        @Override public void register(AgentDescriptor d) { byId.put(d.agentId() + "|" + d.tenancyId(), d); }

        @Override public Optional<AgentDescriptor> findById(String agentId, String tenancyId) {
            return Optional.ofNullable(byId.get(agentId + "|" + tenancyId));
        }

        @Override public List<AgentMatch> find(AgentQuery query) { return List.of(); }
    }
}
