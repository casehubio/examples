package io.casehub.examples.manor.agent;

import io.casehub.eidos.api.AgentRegistry;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.index.CognitiveProfile;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.experience.ExperienceRecorder;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.platform.agent.session.SessionPipeline;
import org.jboss.logging.Logger;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public class ManorCognitivePipelineBuilder {

    private static final Logger log = Logger.getLogger(ManorCognitivePipelineBuilder.class);

    private final @Nullable MindMapStore mindMapStore;
    private final String tenantId;
    private final CbrRecordStore cbrStore;

    private @Nullable SessionPipeline sessionPipeline;
    private @Nullable ManorConfig config;
    private @Nullable CapsEngine capsEngine;
    private @Nullable ExperienceRecorder experienceRecorder;
    private @Nullable AgentRegistry agentRegistry;
    private @Nullable GoalProposalOrchestrator goalOrchestrator;
    private @Nullable CognitionConfig cognitionConfig;
    private @Nullable CognitiveProfile cognitiveProfile;
    private @Nullable AgentExperienceService experienceService;
    private @Nullable SituationClassifier situationClassifier;
    private Map<String, SocialConfig> socialConfigs = Map.of();
    private boolean seedDrives = true;
    private boolean seedCaps = true;
    private boolean seedFormationMemories = true;
    private boolean seedGoals = true;
    private boolean seedPeople = true;
    private boolean briefingMode = true;
    private ProfileCharacterIds characterIds = ProfileCharacterIds.identity();

    private ManorCognitivePipelineBuilder(@Nullable MindMapStore mindMapStore,
                                          String tenantId,
                                          CbrRecordStore cbrStore) {
        this.mindMapStore = mindMapStore;
        this.tenantId = tenantId;
        this.cbrStore = cbrStore;
    }

    public static ManorCognitivePipelineBuilder create(@Nullable MindMapStore mindMapStore,
                                                       String tenantId,
                                                       CbrRecordStore cbrStore) {
        return new ManorCognitivePipelineBuilder(mindMapStore, tenantId, cbrStore);
    }

    public ManorCognitivePipelineBuilder sessionPipeline(@Nullable SessionPipeline pipeline) {
        this.sessionPipeline = pipeline;
        return this;
    }

    public ManorCognitivePipelineBuilder config(ManorConfig config) {
        this.config = config;
        return this;
    }

    public ManorCognitivePipelineBuilder capsEngine(CapsEngine capsEngine) {
        this.capsEngine = capsEngine;
        return this;
    }

    public ManorCognitivePipelineBuilder experienceRecorder(ExperienceRecorder recorder) {
        this.experienceRecorder = recorder;
        return this;
    }

    public ManorCognitivePipelineBuilder agentRegistry(AgentRegistry registry) {
        this.agentRegistry = registry;
        return this;
    }

    public ManorCognitivePipelineBuilder goalOrchestrator(GoalProposalOrchestrator goals) {
        this.goalOrchestrator = goals;
        return this;
    }

    public ManorCognitivePipelineBuilder cognitionConfig(CognitionConfig cognitionConfig) {
        this.cognitionConfig = cognitionConfig;
        return this;
    }

    public ManorCognitivePipelineBuilder cognitiveProfile(@Nullable CognitiveProfile profile) {
        this.cognitiveProfile = profile;
        return this;
    }

    public ManorCognitivePipelineBuilder experienceService(@Nullable AgentExperienceService service) {
        this.experienceService = service;
        return this;
    }

    public ManorCognitivePipelineBuilder situationClassifier(@Nullable SituationClassifier classifier) {
        this.situationClassifier = classifier;
        return this;
    }

    public ManorCognitivePipelineBuilder socialConfigs(Map<String, SocialConfig> configs) {
        this.socialConfigs = configs;
        return this;
    }

    public ManorCognitivePipelineBuilder seedDrives(boolean enabled) {
        this.seedDrives = enabled;
        return this;
    }

    public ManorCognitivePipelineBuilder seedCaps(boolean enabled) {
        this.seedCaps = enabled;
        return this;
    }

    public ManorCognitivePipelineBuilder seedFormationMemories(boolean enabled) {
        this.seedFormationMemories = enabled;
        return this;
    }

    public ManorCognitivePipelineBuilder seedGoals(boolean enabled) {
        this.seedGoals = enabled;
        return this;
    }

    public ManorCognitivePipelineBuilder seedPeople(boolean enabled) {
        this.seedPeople = enabled;
        return this;
    }

    /** How world ids map to original (descriptor / social-config / biography) ids. */
    public ManorCognitivePipelineBuilder characterIds(ProfileCharacterIds ids) {
        this.characterIds = ids != null ? ids : ProfileCharacterIds.identity();
        return this;
    }

    public ManorCognitivePipelineBuilder briefingMode(boolean enabled) {
        this.briefingMode = enabled;
        return this;
    }

    public ManorCognitivePipeline build() {
        var effectiveConfig = cognitionConfig != null ? cognitionConfig : CognitionConfig.all();
        if (config != null && config.appraisal().enabled()) {
            effectiveConfig = effectiveConfig.with("appraisal", true).with("salience", true);
        }
        if (config != null && config.regulation().enabled()) {
            effectiveConfig = effectiveConfig.with("regulation", true);
        }

        var moodOrch = new io.casehub.neocortex.cognition.mood.MoodOrchestrator(
                config != null ? config.mood().toMoodConfig()
                        : io.casehub.neocortex.cognition.mood.MoodConfig.defaults());
        var narrativeOrch = new io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator(
                new io.casehub.neocortex.cognition.narrative.NarrativeMemory(
                        cbrStore, io.casehub.neocortex.cognition.narrative.NarrativeConfig.defaults()));
        var memoryHygiene = new io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestratorImpl(
                cbrStore,
                new io.casehub.neocortex.cognition.memory.CompositeConfidenceScorer(java.util.List.of(
                        new io.casehub.neocortex.cognition.memory.WeightedScorer(
                                new io.casehub.neocortex.cognition.memory.ArousalScorer(), 0.5),
                        new io.casehub.neocortex.cognition.memory.WeightedScorer(
                                new io.casehub.neocortex.cognition.memory.SurpriseScorer(), 0.5))),
                new io.casehub.neocortex.memory.cbr.TemporalDecay.HalfLife(java.time.Duration.ofDays(365)),
                new io.casehub.neocortex.memory.cbr.ScopeDecay.Step(1.0), null,
                io.casehub.neocortex.cognition.strategy.StrategyLearningConfig.defaults().memoryDomain(),
                java.util.List.of(io.casehub.neocortex.cognition.strategy.StrategyLearningConfig.defaults().engagementCaseType()),
                () -> io.casehub.neocortex.cognition.memory.RetentionConfig.DEFAULT, 10, 0.7, event -> {});

        io.casehub.neocortex.memory.reflection.ReflectionOrchestrator noOpReflection =
                (agentId, tid, since, maxEntries) -> java.util.List.of();
        var userModelOrch = new io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator(
                new io.casehub.neocortex.cognition.usermodel.UserProfileMemory(
                        cbrStore, io.casehub.neocortex.cognition.usermodel.UserModelConfig.defaults()),
                io.casehub.neocortex.cognition.usermodel.UserModelConfig.defaults(), sessionPipeline);
        var mentalModelOrch = new io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator(
                new io.casehub.neocortex.cognition.mentalmodel.MentalModelMemory(
                        cbrStore, io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig.defaults()),
                io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig.defaults(), java.time.Clock.systemUTC(), sessionPipeline);
        var strategyOrch = new io.casehub.neocortex.cognition.strategy.StrategyLearningOrchestrator(
                new io.casehub.neocortex.cognition.strategy.StrategyMemory(
                        cbrStore, io.casehub.neocortex.cognition.strategy.StrategyLearningConfig.defaults()),
                noOpReflection,
                io.casehub.neocortex.cognition.strategy.StrategyLearningConfig.defaults(), java.time.Clock.systemUTC(), sessionPipeline);

        var gapDetector = new io.casehub.neocortex.mindmap.intelligence.InformationGapDetector(mindMapStore);
        var curiosityDrive = new io.casehub.neocortex.cognition.drive.CuriosityDrive(
                gapDetector, new io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer(), 0.5);
        var competenceDrive = new io.casehub.neocortex.cognition.drive.CompetenceDrive(strategyOrch);
        var affiliationDrive = new io.casehub.neocortex.cognition.drive.AffiliationDrive(
                userModelOrch, 0.3, java.time.Duration.ofHours(1));
        var autonomyDrive = new io.casehub.neocortex.cognition.drive.AutonomyDrive(mentalModelOrch, 0.5);
        var driveOrch = new io.casehub.neocortex.cognition.drive.DriveOrchestrator(
                curiosityDrive, competenceDrive, affiliationDrive, autonomyDrive,
                moodOrch, new io.casehub.neocortex.cognition.drive.DriveComposer(),
                io.casehub.neocortex.cognition.drive.DriveConfig.defaults());

        var innerLifeOrch = new io.casehub.neocortex.cognition.innerlife.InnerLifeOrchestrator(
                noOpReflection, java.util.List.of(),
                io.casehub.neocortex.cognition.innerlife.InnerLifeConfig.defaults(), driveOrch, sessionPipeline);

        var goals = goalOrchestrator != null ? goalOrchestrator
                : new io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator(
                        driveOrch, java.util.List.of(), null, java.util.Optional.empty(),
                        null, null, null,
                        io.casehub.neocortex.cognition.goal.GoalProposalConfig.defaults(),
                        io.casehub.neocortex.cognition.goal.GoalEscalationConfig.defaults(),
                        java.time.Clock.systemUTC());

        var defaultsRegistry = new CognitiveDefaultsRegistry();
        var cogBuilder = CognitivePipelineBuilder
                .create(moodOrch, driveOrch)
                // The existing profiles are briefed characters: descriptor briefings, voice and soft
                // constraints are meant to reach the prompts (neocortex defaults to EMERGENT).
                .characterSource(io.casehub.neocortex.cognition.character.CharacterSource.BRIEFED)
                .config(effectiveConfig)
                .userModel(userModelOrch)
                .mentalModel(mentalModelOrch)
                .strategy(strategyOrch)
                .narrative(narrativeOrch)
                .goals(goals)
                .memoryHygiene(memoryHygiene)
                .innerLife(innerLifeOrch)
                .mindMapStore(mindMapStore)
                .needTierMappingProvider(new ManorNeedTierMappingProvider())
                .sessionPipeline(sessionPipeline)
                .effectiveDefaults(effectiveDefaultsOver(defaultsRegistry));

        if (config != null && config.appraisal().enabled() && sessionPipeline != null) {
            cogBuilder.appraisal(
                    new io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy(sessionPipeline),
                    new io.casehub.neocortex.cognition.salience.ConcernBasedSalienceStrategy());
            cogBuilder.situationClassifier(situationClassifier);
        }

        var cognitionCore = cogBuilder.build();
        var seeder = mindMapStore != null ? new ManorCognitiveSeeder(mindMapStore) : null;
        var cognitions = new HashMap<String, CharacterCognition>();

        for (var entry : socialConfigs.entrySet()) {
            String agentId = entry.getKey();
            SocialConfig socialCfg = entry.getValue();

            io.casehub.eidos.api.AgentDescriptor desc = null;
            java.util.List<io.casehub.eidos.api.AgentConstraint> constraints = java.util.List.of();
            if (agentRegistry != null) {
                desc = agentRegistry.findById(characterIds.originalId(agentId), tenantId).orElse(null);
                if (desc != null) {
                    constraints = desc.constraints();
                }
            }

            var cogDefaults = desc != null
                    ? ManorCognitiveSetup.deriveDefaults(desc, socialCfg)
                    : io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine.derive(
                            new io.casehub.neocortex.cognitive.index.DescriptorView(
                                    agentId, null, java.util.List.of(), java.util.List.of(), null));
            defaultsRegistry.register(cogDefaults);

            ManorCognitiveSeeder.SeedResult seedResult = null;
            if (seeder != null) {
                if (seedDrives) {
                    seedResult = seeder.seed(agentId, socialCfg, tenantId);
                }
                if (seedGoals && goals != null) {
                    seeder.seedGoals(agentId, socialCfg, goals, tenantId);
                }
                if (seedCaps && capsEngine != null) {
                    seeder.seedCapsState(agentId, socialCfg, tenantId, capsEngine);
                }
                if (seedFormationMemories && experienceRecorder != null) {
                    int count = seeder.seedFormationMemories(agentId, socialCfg, tenantId, experienceRecorder);
                    if (count > 0) {
                        log.infof("Seeded %d formation memories for %s", count, agentId);
                    }
                }
            }

            cognitions.put(agentId, new CharacterCognition(
                    agentId, experienceService, cogDefaults, socialCfg, constraints,
                    cognitiveProfile, new ManorContextStrategy(), cognitionCore, seedResult, tenantId,
                    mindMapStore, ManorTrustEvolutionConfigLoader.load(), situationClassifier, briefingMode));
        }

        if (seeder != null && seedPeople) {
            seeder.seedPeople(socialConfigs, tenantId);
        }

        return new ManorCognitivePipeline(cognitionCore, mindMapStore, cognitions, defaultsRegistry, tenantId);
    }



    /**
     * Neocortex now reads per-agent defaults through {@link io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults};
     * the app's explicitly registered defaults (one per character, registered in {@link #build()}) are its
     * explicit layer, and the base view of each agent is the descriptor view those defaults carry.
     */
    private static io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults effectiveDefaultsOver(
            CognitiveDefaultsRegistry registry) {
        var viewSource = new io.casehub.neocortex.cognitive.index.DescriptorViewSource() {
            @Override
            public java.util.Optional<io.casehub.neocortex.cognitive.index.DescriptorView> find(String tenant, String agent) {
                return registry.forAgent(agent).map(io.casehub.neocortex.cognitive.index.CognitiveDefaults::descriptor);
            }

            @Override
            public java.util.List<String> agentIds(String tenant) {
                return java.util.List.copyOf(registry.allAgentIds());
            }
        };
        io.casehub.neocortex.cognitive.index.PersonalityStateSource noState = (tenant, agent, now) -> java.util.Optional.empty();
        return new io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults(registry, viewSource, noState);
    }
}
