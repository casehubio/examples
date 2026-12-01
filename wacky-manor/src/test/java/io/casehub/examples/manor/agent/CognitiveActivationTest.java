package io.casehub.examples.manor.agent;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.innerlife.InnerLifeConfig;
import io.casehub.neocortex.cognition.innerlife.InnerLifeOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.strategy.StrategyLearningConfig;
import io.casehub.neocortex.cognition.strategy.StrategyLearningOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.drive.AffiliationDrive;
import io.casehub.neocortex.cognition.drive.AutonomyDrive;
import io.casehub.neocortex.cognition.drive.CompetenceDrive;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.goal.GoalEscalationConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator;
import io.casehub.neocortex.cognition.prompt.DrivePromptSection;
import io.casehub.neocortex.cognition.prompt.DirectiveSection;
import io.casehub.neocortex.cognition.prompt.EmergentGoalPromptSection;
import io.casehub.neocortex.cognition.prompt.MentalModelPromptSection;
import io.casehub.neocortex.cognition.prompt.MoodPromptSection;
import io.casehub.neocortex.cognition.prompt.NarrativePromptSection;
import io.casehub.neocortex.cognition.prompt.StrategyPromptSection;
import io.casehub.neocortex.cognition.prompt.UserModelPromptSection;
import io.casehub.neocortex.cognition.memory.ArousalScorer;
import io.casehub.neocortex.cognition.memory.CompositeConfidenceScorer;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestratorImpl;
import io.casehub.neocortex.cognition.memory.RetentionConfig;
import io.casehub.neocortex.cognition.memory.SurpriseScorer;
import io.casehub.neocortex.cognition.memory.WeightedScorer;
import io.casehub.neocortex.memory.cbr.ScopeDecay;
import io.casehub.neocortex.memory.cbr.TemporalDecay;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

public class CognitiveActivationTest {

    public static CognitionCore buildCore(CognitionConfig config) {
        return buildCore(config, null);
    }

    public static CognitionCore buildCore(CognitionConfig config, io.casehub.platform.agent.session.SessionPipeline sessionPipeline) {
        var mood = new MoodOrchestrator(MoodConfig.defaults());
        var cbrStore = new InMemoryCbrRecordStore();
        var narrativeOrch = new NarrativeOrchestrator(new io.casehub.neocortex.cognition.narrative.NarrativeMemory(cbrStore, io.casehub.neocortex.cognition.narrative.NarrativeConfig.defaults()));
        var memoryHygiene = new MemoryHygieneOrchestratorImpl(
                cbrStore,
                new CompositeConfidenceScorer(List.of(
                        new WeightedScorer(new ArousalScorer(), 0.5),
                        new WeightedScorer(new SurpriseScorer(), 0.5))),
                new TemporalDecay.HalfLife(Duration.ofDays(365)),
                new ScopeDecay.Step(1.0), null,
                StrategyLearningConfig.defaults().memoryDomain(),
                List.of(StrategyLearningConfig.defaults().engagementCaseType()),
                () -> RetentionConfig.DEFAULT, 10, 0.7, event -> {});

        io.casehub.neocortex.memory.reflection.ReflectionOrchestrator noOpReflection =
                (agentId, tenantId, since, maxEntries) -> List.of();
        var userModel = new UserModelOrchestrator(
                new io.casehub.neocortex.cognition.usermodel.UserProfileMemory(cbrStore, UserModelConfig.defaults()), UserModelConfig.defaults(), sessionPipeline);
        var mentalModel = new MentalModelOrchestrator(
                new io.casehub.neocortex.cognition.mentalmodel.MentalModelMemory(cbrStore, MentalModelConfig.defaults()), MentalModelConfig.defaults(), java.time.Clock.systemUTC(), sessionPipeline);
        var strategy = new StrategyLearningOrchestrator(
                new io.casehub.neocortex.cognition.strategy.StrategyMemory(cbrStore, StrategyLearningConfig.defaults()), noOpReflection,
                StrategyLearningConfig.defaults(), java.time.Clock.systemUTC(), sessionPipeline);

        var drives = new DriveOrchestrator(
                new CuriosityDrive(new io.casehub.neocortex.mindmap.intelligence.InformationGapDetector(new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore()), new io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer(), 0.5), new CompetenceDrive(strategy),
                new AffiliationDrive(userModel, 0.3, Duration.ofHours(1)),
                new AutonomyDrive(mentalModel, 0.5),
                mood, new DriveComposer(), DriveConfig.defaults());

        var innerLife = new InnerLifeOrchestrator(
                noOpReflection, List.of(), InnerLifeConfig.defaults(), drives, sessionPipeline);

        var goals = new GoalProposalOrchestrator(
                drives, List.of(), null, Optional.empty(),
                null, null, null,
                GoalProposalConfig.defaults(), GoalEscalationConfig.defaults(),
                java.time.Clock.systemUTC());

        var core = io.casehub.neocortex.cognition.core.CognitivePipelineBuilder.create(mood, drives)
                .characterSource(io.casehub.neocortex.cognition.character.CharacterSource.BRIEFED)
                .userModel(userModel).mentalModel(mentalModel).strategy(strategy)
                .narrative(narrativeOrch).goals(goals).memoryHygiene(memoryHygiene)
                .innerLife(innerLife).config(config).sessionPipeline(sessionPipeline)
                .build();
        return core;
    }

    @Test void tickRunsWithoutErrorOnFullConfig() {
        var core = buildCore(CognitionConfig.all());
        core.tick("test-agent", "test-tenant", null, (a, t) -> Set.of("other"));
    }

    @Test void allSectionsPresentWithFullConfig() {
        var core = buildCore(CognitionConfig.all());
        core.tick("test-agent", "test-tenant", null, (a, t) -> Set.of("other"));
        var sections = core.promptSections();
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof MoodPromptSection);
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof DrivePromptSection);
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof NarrativePromptSection);
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof UserModelPromptSection);
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof MentalModelPromptSection);
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof StrategyPromptSection);
        assertThat(sections).anyMatch(s -> unwrap(s) instanceof EmergentGoalPromptSection);
    }

    private static io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer unwrap(
            io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer section) {
        return section instanceof DirectiveSection ds ? ds.delegate() : section;
    }

    @Test void sectionAbsentWhenSubsystemDisabled() {
        var config = CognitionConfig.none().with("goals", true);
        var core = buildCore(config);
        core.tick("test-agent", "test-tenant", null, (a, t) -> Set.of());
        var sections = core.promptSections();
        assertThat(sections).anyMatch(s -> s instanceof EmergentGoalPromptSection);
        assertThat(sections).noneMatch(s -> s instanceof MoodPromptSection);
        assertThat(sections).noneMatch(s -> s instanceof NarrativePromptSection);
    }

    record ConfigLevel(String label, CognitionConfig config, int minSections) {}

    static Stream<ConfigLevel> configProgression() {
        var base = CognitionConfig.none()
                .with("goals", true).with("characterDrives", true).with("needsPyramid", true);
        return Stream.of(
                new ConfigLevel("baseline", base, 1),
                new ConfigLevel("+mood", base.with("mood", true), 2),
                new ConfigLevel("+narrative", base.with("mood", true).with("narrative", true), 3),
                new ConfigLevel("+models", base.with("mood", true).with("narrative", true)
                        .with("userModel", true).with("mentalModel", true), 5),
                new ConfigLevel("+strategy", base.with("mood", true).with("narrative", true)
                        .with("userModel", true).with("mentalModel", true).with("strategy", true), 6),
                new ConfigLevel("+drives", CognitionConfig.all().without("memoryHygiene", "innerLife"), 7),
                new ConfigLevel("full", CognitionConfig.all(), 7)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("configProgression")
    void configLevelProducesSections(ConfigLevel level) {
        var core = buildCore(level.config());
        core.tick("test-agent", "test-tenant", null, (a, t) -> Set.of("other"));
        var sections = core.promptSections();
        assertThat(sections).hasSizeGreaterThanOrEqualTo(level.minSections());
    }
}
