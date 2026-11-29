# Wacky Manor: an EMERGENT profile beside the briefed ones

Read-only investigation, 2026-11-29. Paths are under `/home/user/examples/wacky-manor/` unless stated. "Verified" means I read the code; "likely" means I inferred it and a test should confirm it.

## Summary

To get a really emergent cast, it is not enough to delete the briefings. Character text reaches the actor through four host paths that neocortex never sees: the eidos system prompt, about twenty host-written sections that `CharacterCognition` puts in every turn's user message, the response-format block, and the plan, goal and summariser sub-models. So an EMERGENT profile needs four things:
1. A new descriptor file and social-config file holding only the name, numeric personality (PID-5 facets, disposition axes, attachment numbers), numeric relationship seeds and game mechanics.
2. Biography memories written as events.
3. A profile switch that sends the actor's system prompt through neocortex's EMERGENT renderer and drops the host's trait prose.
4. A host-side lint at FAIL in tests on the fully assembled actor prompt.

The existing profiles get `CharacterSource.BRIEFED` set explicitly. That keeps them the same inside neocortex, which now defaults to EMERGENT.

Two things the owner should know first:
- **Today's profiles already mix the two streams.** They are briefed at the host, but `manor.appraisal.enabled=true` and `manor.regulation.enabled=true` mean they also run neocortex's emergent appraisal and regulation every tick.
- **GENERIC is renamed, but it is not free of pop-culture priors.** The plot is *The Perils of Penelope Pitstop*. The original agentIds (`penelope-pitstop`, `hooded-claw`) reach the system prompt. The narrator prompt says "Wacky Races". One voice block anchors a Hooded-Claw laugh.

The cost of emergent emotion is mostly paid already, because appraisal and regulation are on. The extra cost is small next to the actor calls (§4). An emergent character will have no accent, no catchphrase and no stage-comedy conventions unless memories happen to produce them.

App compile: `mvn -o -q --batch-mode -f wacky-manor/pom.xml test-compile` **failed offline here before compiling anything**, because `maven-compiler-plugin:3.13.0` is not in the local repository. The pom also names modules that may have been renamed or moved (`casehub-neocortex-cognitive-eidos`, `-cognitive-observability-core`, `-session-testing`, and agency `social.memory.MemoryHygieneOrchestrator`, which agency's CLAUDE.md says moved to neocortex). Expect compile work before any of this plan runs.

---

## 1. Every path by which text reaches a model

There are 18 paths: 4 to the actor and 14 to sub-models. **10 of them carry briefing or scripting today** (marked ✗).

### Actor paths

**A1 ✗ System prompt.** Opened once per session: `PlaybookOrchestrator.renderPrompt` → injected eidos `EidosSystemPromptRenderer` → `EidosRenderPipeline.assembleMarkdown` (eidos-core). Sections in order:
- `# name` — identity label.
- **`**Agent ID:** penelope-pitstop`** — identity label, and a pop-culture leak in GENERIC: the registry keeps the original ids.
- Role (slot) — label.
- Capabilities, e.g. `accidental-heroism [physical, comedy]`, `discover-hidden-dangers [perception, villain]`. The tags are a game mechanic (see A2); the names are identity labels.
- **"## Behavioral Conventions"** — the template text, which is scripting: "You are a character in a dramatic ensemble story… EMOTIONAL TELEGRAPHING: State your emotions explicitly and with exaggeration… CATCHPHRASE REPETITION: Use your signature phrases regularly… PHYSICAL COMEDY NARRATION…"
- **"## Objectives"** with goal descriptions — briefing or plot: "Kill Clara Bellingham before she finds the treasure"; "Stay in character as the estate manager at all times when others are present".
- **"## Constraints"**, hard and soft — briefing: "You see the best in everyone and trust them by default, even when they are clearly scheming"; "You lie about EVERYTHING… with absolute theatrical confidence" (marked HARD); "You save Clara by accident rather than skill" (marked HARD).
- Disposition axes — personality.
- **"## Operating Principles"** = the briefing: "You are Clara Bellingham — a warm, resourceful Southern socialite…"
- If a `ChatModel` bean resolves, an LLM enrichment pass (S14) rewrites the disposition and goal sections from the briefing and templates. Likely no `ChatModel` is wired: the pom has no agent-router. Verify.
- **The voice fields mostly reach nobody.** The eidos deserializer reads `catchphrases`, `speech-patterns` and the like. GENERIC writes `signature-phrases`, `speech-pattern` and `style-directive`, so those are never parsed. Only `accent` and `register` are parsed, and the eidos MARKDOWN renderer never renders voice. Verified in `AgentDescriptorDeserializer.deserializeVoice` and `assembleMarkdown`. Voice-manner reaches the actor through the briefing and the templates, not through `voice:`.

**A2 ✗ Per-turn user message.** `PlaybookOrchestrator.runAutonomousTicks` → `ObservationBuilder.build()` + `CharacterAgentLoop.RESPONSE_FORMAT_INSTRUCTION` + an optional CAPS assessment instruction. Its parts:

- *World / game rules (legitimate in both kinds).* `ManorWorldObservationProvider`: Current Location (room descriptions in `mansion/rooms.yaml`), Exits, What You See (with affordances), Who's Here, Keen Observations (gated by the `perception` capability tag), Directed to You, Remembered. Also What You're Carrying, Recent Activity (drain), "A Moment Ago", and the action vocabulary.
- *Memory.* Past Experience, Insights (reflections), relationship notes per person present, "What's On Your Mind" (the actor's own last `thinking`), "What You've Experienced" (`ObservationSegmentCache` history, compacted by S11).
- *Derived cognitive state.* Neocortex `promptSections` via `CognitionObservationBuilder.renderCognitionCoreSections` / `renderTaggedSections`, internal state, theory of mind, beliefs-from-MindMap, social awareness, trust sections.
- *Plan and goals.* `goalsSection(resolveGoals(agentId))`, which is the **descriptor goals with descriptions** (✗), and "Plan: …" sections from S8/S9.
- *Host trait prose in `CharacterCognition.renderCognitiveSections`* (✗; it bypasses neocortex's `EmergentLintGate`):
  - "Your Behavioral Tendencies": "You keep track of everyone's wellbeing…" — briefing.
  - "Social Rules" (norms): "Trust everyone until proven otherwise", "Never help Clara directly" — briefing.
  - "Who You Are": facet `origin` prose when briefing-mode is on, e.g. "Deception sits in your body like a natural posture. You don't have to think about lying — you have to think about not lying." That is briefing written as felt description, and the lint cannot catch it. With briefing-mode off it is "Callousness: 90/100", which is personality.
  - "Where You Come From": the formation memories under "These are the experiences that made you who you are." The episodes are memory; the header is an identity claim.
  - "What Shaped You": psychological-substrate prose, e.g. "You value harmony not as a preference but as a physical need." — briefing.
  - "How You Feel About Those Present": relational-schema descriptions, e.g. "She cannot believe he would harm her." — mixes memory and scripting.
  - Attachment prose: "You don't need people. Not really. When someone tries to get close…" — briefing.
  - "Active Voice": "You are currently presenting as **Pemberton**. Maintain this voice." — scripting.
  - The **"How to Feel"** block (≈1,800 characters, only when `briefing-mode=false`): "Show the sensation, never name it… Discovery verbs: arrives, settles, pools, fizzes… Stay in the body." This is instruction plus scripting of the inner voice.
- *The response format* (game I/O, but it carries scripting):
  - "thinking: … Attend to what feels vivid: body (tension, warmth)… the character's voice belongs in dialogue" scripts the inner voice.
  - "aside: private thoughts for the audience" is theatre framing.
  - The actor-reported `moodImpact` PAD is fed into mood (`InteractionAppraisal` + `seedMoodFallback`). That is a second, actor-authored emotion source.

**A3 ✗ Pull-aside exchange.** `ExchangeRunner.run(..., this::renderPrompt)`: the same system prompt as A1, plus a small exchange format ("thinking: your persistent strategic plan").

**A4 ✗ Scripted mode** — the default, `manor.scenario.mode=scripted`. `CharacterAgentLoop.run` + `SceneDirector`/`callAgentForScene` with `mansion/scenes.yaml` prompts: "Offer to pour her tea. Stay in character as Sneekly."; "React — but remember, you're bumbling, not clever." Trigger `narratorEvent` text: "The Hooded Claw's eyes GLEAM…" This is pure scripting. The triggers are keyed by the original ids, so in GENERIC (remapped ids) they are likely dead.

### Sub-model paths

| # | Call | Built by | Text it carries | Class |
|---|---|---|---|---|
| S1 ✗ | Appraisal, **every tick for every active agent** (`cognitionCore.tick(..., situation)`, situation = `lastActionResult` or "You are in the X.") | neocortex `LlmAppraisalStrategy` | situation, drives, relationship, PID-5 facets **with `origin` prose** ("Personality traits: - Deceitfulness (0.85): Deception sits in your body…") when facets reach `CognitiveDefaults`; the briefing in BRIEFED | derived + briefing via facet origins |
| S2 | Regulation / coping (and coping re-appraisal) | neocortex | appraisal result, state | derived |
| S3 | Deferred BDI extraction per directed dialogue | `cognitionCore.deferredBdiExtraction` | the dialogue | memory |
| S4 | User-model / mental-model / strategy LLM paths | neocortex orchestrators | interaction history | derived |
| S5 | External CAPS classification (`classify:` session) | `PipelineSituationClassifier` | trajectory text | derived |
| S6 ✗ | Goal formation | `ManorGoalFormationStrategy` | "Agent: id", current goals **with descriptions**, insights, memories | plot / briefing via goal text |
| S7 ✗ | Goal revision | `ManorGoalRevisionStrategy` | goal descriptions, success rates, needs | same |
| S8 ✗ | Plan formation | `ManorPlanFormationStrategy` | goal descriptions ("Stay in character as…") → plan steps that come back in A2 | same |
| S9 | Plan revision | `ManorPlanRevisionStrategy` | steps, failures | derived |
| S10 | Reflection | `ManorReflectionSynthesizer` | memories | memory |
| S11 ✗ | Observation summariser | `ManorLlmSummariser` | "concise event summariser for a **cartoon** mansion game" → output in A2's history | genre framing |
| S12 ✗ | Narrator | `NarratorSummariser` ("narrator of a **Wacky Races** cartoon special… CAPITAL LETTERS") | output goes to the UI **and into the MindMap subgraph `narrator-summaries`**, from which it may reach characters through the temporal or entity indexes (likely; verify) | pop-culture and genre |
| S13 | Consolidation: curiosity description, community summary, LLM goal recogniser/decomposer, behavioural-synthesis classifier | mindmap-intelligence | memories, graph | derived |
| S14 ✗ | eidos semantic enrichment (only if a `ChatModel` resolves) | `SemanticEnrichmentStep` | briefing + templates | briefing |

Not calling a model today:
- Inner life: `innerLife.observe` only buffers; nothing calls `tick`.
- `MindMapExtractor`, `LlmSituationClassifier` and `LlmReflectionSynthesizer`: excluded in `application.properties`.

### What `manor.cognitive.briefing-mode` switches today

It is a host rendering switch only, and neither setting is emergent.

| | `briefing-mode=true` (default) | `briefing-mode=false` |
|---|---|---|
| Drive snapshots | the drives' prose descriptions | "Drive: scheming (intensity 0.9)" |
| "Who You Are" | facet `origin` prose | facet scores |
| "What Shaped You" (substrate) | added | not added |
| "How to Feel" instruction block | not added | added |

It does not touch the eidos system prompt, the templates, the goals or neocortex's `CharacterSource`. Recommendation: rename it for what it is, e.g. `manor.cognitive.host-prose=PROSE|EMBODIED`, and keep it for the briefed profiles only.

### Also found (each needs a test)

**Fixed 2026-12: B1–B3.** World id ↔ original id is now one class, `ProfileCharacterIds` (built by `PlaybookOrchestrator`, passed to `ManorCognitivePipelineBuilder.characterIds(...)`); every descriptor, social-config and biography lookup goes through `originalId(worldId)`. B1: the builder looks descriptors up by original id, so GENERIC characters keep their constraints and descriptor-derived personality. B2: `ManorBiographyImporter` reads `META-INF/eidos/biographies/<originalId>` from the classpath and imports under the world id. B3: `ManorCognitiveSetup.toDescriptorView(descriptor, socialConfig)` passes the social config's `personality-facets` to `DescriptorView.withFacets` (0–100 converted to neocortex's 0–1, in `toPersonalityFacets`). Note the social configs carry only some facets (no Anxiousness, Emotional Lability, Depressivity, Anhedonia); the fuller AMPD scores in `biographies/<id>/personality-profile.yaml` still reach only MindMap node properties, not derivation. Tests: `ProfileCharacterWiringTest`, `ManorBiographyImporterTest`, both over all five profiles.

- **B1 (verified in code).** `ManorCognitivePipelineBuilder.build()` looks descriptors up by `socialConfigs` keys. In GENERIC those keys are the remapped slugs (`clara-bellingham`), so `agentRegistry.findById` returns empty. Every GENERIC character then gets no hard constraints in `CharacterCognition` and `CognitiveDerivationEngine.derive` from an empty `DescriptorView`, which means neutral derived personality.
- **B2 (verified).** Biography import resolves `src/main/resources/META-INF/eidos/biographies/<socialConfigKey>`, a path relative to the working directory, keyed by the remapped id. So in GENERIC no biography is imported.
- **B3 (verified).** Social-config `personality-facets` never reach derivation: `ManorCognitiveSetup.toDescriptorView` does not call `withFacets`. PID-5-driven appraisal weights, reactivity and recurring-thought thresholds are therefore neutral. Facets reach the actor only as host text.
- **B4.** CLAUDE.md is stale. `RelationalModelEvalTest` and `SleepDerivationEvalTest` moved to neocortex `caps-llm-classifier/src/test/.../eval/`.

---

## 2. GENERIC, character by character

GENERIC's descriptors carry no Wacky Races names, but it is not free of priors:
- The plot is *Perils of Penelope Pitstop*: an heiress, a guardian who is secretly the villain and wants her dead, seven bumbling protectors, a gallant suitor and a con man.
- The original agentIds leak through A1.
- The narrator prompt (S12) says "Wacky Races".
- `hooded-claw` keeps "Keh-heh-heh-HAAAH!", and the descriptor's own comment says it is a prescribed anchor because "model priors give Hooded Claw 'Nyah-ha-ha-HA!' for free".

GENERIC has 5 characters. The other 12 of the 17 exist only in COMPOSITE and `mansion/characters.yaml`, under their cartoon names.

What is already available as emergent input:
- PID-5 (AMPD) facets, attachment numbers, OCEAN/MBTI and similar in `biographies/<id>/personality-profile.yaml`, and facet scores in `social-config-generic.yaml`.
- Disposition axes on every descriptor (`socialOrient`, `ruleFollowing`, `riskAppetite`, `autonomy`, `conflictMode`).
- Relationship seeds (`relationships.yaml`, and social-config PAD and `relational-schemas` trust/intimacy/utility).
- Life events with PAD, OCC and sub-thoughts (`life-events.yaml`), and `formation-memories` in social-config, written in second person.

The tables say where each assertion must come from in EMERGENT. "Facet" means a PID-5 score already present unless marked *new*. **CANNOT** means it cannot be expressed without scripting.

**Clara Bellingham (penelope-pitstop)**

| Assertion today | EMERGENT source |
|---|---|
| warm, sees the best in people | facets Callousness 5, Hostility 5, Suspiciousness 10 (present); axes cooperative/accommodating (present); attachment secure (0.2/0.1, present); memories (chose her excluded friend over the group, age 13 — present) |
| resourceful, "sharper than her manner suggests" | memories: the locked box at 5, the cave at 11 (present). PID-5 has no intelligence facet; the capability `riddle-solving` stays a game mechanic |
| Southern socialite; warm Southern accent; drawn vowels; colloquialisms; capitalising key words | **CANNOT.** A `cultural-context` biography entry (where she grew up) may lead the model to use dialect from its own prior. That is the model's prior, not scripting, and it will not be reliable |
| trusts everyone by default "even when they are clearly scheming" | trust seed 0.95 toward Pemberton (numeric) + memory of him raising her; low Suspiciousness. Drop "even when clearly scheming": whether trust survives evidence is exactly what emergence is meant to show |
| "completely oblivious to personal danger" | Anxiousness 15 (partial). **CANNOT** make her not notice; drop it |
| find the diamond, have a delightful adventure | world fact (a memory of the will mentioning the diamond) + curiosity drive. Declared goals: see decision Q2 |
| tendencies, norms ("Stay positive…") | drop; facets and memories |
| relational descriptions ("cannot believe he would harm her") | keep the facts as memories, drop the stance |

**Vincent Marsh (hooded-claw)**

| Assertion today | EMERGENT source |
|---|---|
| callous, manipulative, deceitful, grandiose, suspicious | facets 90/85/85/80/70 (present); facet `origin` prose dropped |
| resentment over the inheritance | life event, below |
| two voices (Pemberton / true self); "never reveal your true identity" (HARD) | world fact + memory: he took the post under the name Pemberton. Concealment must come from Deceitfulness and the stakes. "Maintain this voice" is **CANNOT**; see decision Q3 |
| "Keh-heh-heh-HAAAH!" | **CANNOT.** An emergent character has no catchphrase unless a memory gives it one, and an authored memory that exists only to plant a laugh is scripting in disguise (the lint will not catch it) |
| "kill Clara" (PRIMARY goal) | can only form from drives, memories and stakes. Expect it not to form within one run. The tea-poisoning plot will then not happen |
| "elaborate, theatrical schemes" (SOFT) | drop |

**James Hartwell (peter-perfect)**

| Assertion today | EMERGENT source |
|---|---|
| earnest, brave, plans everything | axes strict/bold (present) + memories of preparing; Risk Taking (present) |
| devoted to Clara | relationship seed (PAD, trust) + memories from school |
| "narrates his own heroism in the third person"; formal mid-Atlantic diction | **CANNOT** |
| over-prepares so things go wrong | drop: an outcome script |

**Reginald Foxworth (dick-dastardly)**

| Assertion today | EMERGENT source |
|---|---|
| deceitful, grandiose, wants recognition | facets Deceitfulness, Grandiosity, Attention Seeking (check the scores) + memories of being passed over for a medal |
| "lies about EVERYTHING" (HARD) | **CANNOT** as a rule; Deceitfulness makes lying likely, not total. Remove it from HARD (it is a script, not a guardrail) |
| "schemes always backfire, never learns" | **CANNOT**: an outcome script. Neocortex CAPS learning makes him learn, by design |
| upper-class affected English | **CANNOT** (see Q1) |

**The Brixton Boys (ant-hill-mob)**

| Assertion today | EMERGENT source |
|---|---|
| seven lads speaking as a collective, leader Danny | **CANNOT**: a group voice is scripting. Make it one character (Danny), or keep the group only as a world fact |
| loyal protectors of Clara | relationship seeds + memories of her father |
| "save her by accident, bumbling" (HARD); no direct accusations | drop: outcome scripts |
| Cockney rhyming slang | **CANNOT** (see Q1) |

**Example biography entry**, as a memory of something that happened (new file `biographies-emergent/vincent-marsh/life-events.yaml`, in the format of the existing `life-events.yaml`):

```yaml
type: life-event
entries:
  - id: le-vm-reading-of-the-will
    confidence_origin: STATED
    timestamp: "age-15"
    description: "The solicitor read the will in the study. The house, the land and the accounts went to my cousin Clara, who was nine. I was named caretaker until she came of age. Afterwards she asked me to help her find her skipping rope, and I did."
    domain: experience
    event_type: observation
    subject: "Vincent Marsh"
    period: "adolescence"
    related_entities: ["Clara Bellingham"]
    pad: {pleasure: -0.6, arousal: 0.4, dominance: -0.5}
    occ_emotions:
      - {type: resentment, intensity: 0.6, source: INTRINSIC}
```

It says what happened. It does not say "You resent her", and it does not use Vincent's trait vocabulary. Run `EmergentLint.checkSeedText` on every seed; the existing second-person `formation-memories` ("You found a locked box…") should be rewritten in first person.

`BackstorySeeder` is the other seeding route: catalogue entries (e.g. `attachment-dismissive`) expanded into repeated formative experiences with PAD. The `catalogue:` tags already in the YAML can drive it.

**The trade-off.** Emergent characters will be quieter, less theatrical and less funny, and will probably not drive the authored plot. Accent, catchphrase, "bumbling" and backfiring are comedy machinery, and that machinery is scripting. What you gain is behaviour that comes out of the character's own state and that changes as it learns.

---

## 3. Minimal host changes

The guiding idea: the profile decides `CharacterSource` in one place, and every host path branches on it.

1. **`model/ProfileMode.java`**: add `EMERGENT`, plus `CharacterSource characterSource()` (BRIEFED for the five existing profiles) and `boolean renamesCharacters()` (GENERIC, EMERGENT). Replace `== GENERIC` in `PlaybookOrchestrator` with `renamesCharacters()`.
2. **`META-INF/eidos/descriptors-emergent.yaml`** (new). 5 descriptors keeping the original agentIds, so the id-keyed config still works.
   - Keep: name, slot, tenancyId, disposition axes (optionally a `dispositionProfile`, so neocortex's renderer prints a Personality block), and capabilities with neutral names but the same mechanical tags (`perception`, `deception`, `social`). The tags drive the Keen Observations filter and concealment in `NarrativeEventBuilder`.
   - Drop: briefing, voice, templates, archetype and soft constraints.
   - Hard constraints only for real guardrails, e.g. "Use only the actions in the action vocabulary".
   - Goals: none, unless Q2 says otherwise.
3. **`META-INF/eidos/social-config-emergent.yaml`** (new). `ManorSocialConfigLoader.loadForProfile` picks it up by name.
   - Keep: facet *scores* with no `origin`; relationship PAD; relational-schema trust/intimacy/utility with no `description`; attachment numbers; first-person formation memories (or move them into biographies).
   - Leave out: tendencies, norms, prose drives, substrate, goals, persona-constraint and author initial-beliefs.
   - Keep the drive *types and intensities* only if Q4 says so.
4. **`biographies-emergent/<id>/`** (new; reuse the existing life events after review) and a fix for B2: resolve the directory with the registry id, from the classpath rather than a relative filesystem path.
5. **`agent/ManorCognitivePipelineBuilder.java`**:
   - Add `characterSource(CharacterSource)` and `emergentLint(LintPolicy)`, passed through to `CognitivePipelineBuilder.characterSource(...)` / `.emergentLint(...)`.
   - Take a `Function<String,String> registryId` to fix B1.
   - In `deriveDefaults`, call `withFacets(...)` with score/100 and `origin = null` (B3). Do this for EMERGENT; for the briefed profiles it changes behaviour, so the owner decides.
   - BRIEFED explicitly for the existing profiles.
6. **`agent/PlaybookOrchestrator.java`**:
   - `renderPrompt`: for EMERGENT use `cognitionCore.systemPromptRenderer()` (neocortex, EMERGENT mode: name, personality, hard constraints, "Your Mind"). Keep eidos for the briefed profiles.
   - Refuse to start EMERGENT with `mode=scripted`: scenes and scene prompts are scripting.
   - `resolveGoals` returns neocortex-formed goals for EMERGENT.
   - Pass `moodImpact` into mood only when briefed (Q5).
   - For EMERGENT, either disable the narrator or give it a neutral prompt that does not write into the MindMap.
   - Give `ManorLlmSummariser` a neutral system prompt for EMERGENT ("events in a house", no "cartoon").
   - Run a **host lint gate** on each assembled observation, *before* the response format is appended: `EmergentLint.check(observation, desc)`, under policy `manor.cognitive.emergent-lint` (WARN in production, FAIL in `%test`). This is the place a brief slips past neocortex's own gate.
7. **`agent/CharacterCognition.java`**: replace `boolean briefingMode` with an enum `HostSections {PROSE, EMBODIED, EMERGENT}`. PROSE and EMBODIED are today's `true` and `false`, unchanged. EMERGENT emits:
   - world-derived and neocortex sections, beliefs-from-MindMap, social awareness, theory of mind, internal state, trust;
   - facet scores ("Callousness: 90/100");
   - formation memories under a neutral header ("Things you remember");
   - no tendencies, norms, "Who You Are" prose, substrate, attachment prose, relational descriptions, persona section or "How to Feel".
8. **`agent/CharacterAgentLoop.java`**: an EMERGENT response format with the fields and the action vocabulary only. It has no inner-voice coaching, and Q5 decides whether it keeps `aside`/`moodImpact`. Keep it a constant and lint it once in a test with `checkSubModelPrompt` (instructions allowed, no briefing).
9. **`agent/ManorConfigProducer.java` / `ManorConfig`**: add `characterSource` (from the profile) and `emergentLint`. Keep `briefing-mode` as the PROSE/EMBODIED switch for the briefed profiles.
10. **New tests**, with `-Dcasehub.cognition.emergent-lint=FAIL` in the surefire `systemPropertyVariables`:
    - `EmergentProfileLintTest`: `EmergentLint.check(emergentDescriptors).assertClean()`; for each character, assemble the full A2 observation from a test world with `HostSections.EMERGENT` and `assertClean()` it with its descriptor; render the A1 prompt and `assertClean()` it; report `checkSeedText` over every seed. One assertion with no lint: the assembled prompt contains none of `penelope|pitstop|dastardly|hooded|claw|sneekly|muttley|wacky|nyah|keh-heh`.
    - `BriefedProfilesUnchangedTest`: a golden prompt for one GENERIC character, so BRIEFED is shown to be unchanged.
    - A B1 regression test: GENERIC derived defaults are not neutral.

**Tests that break, and how to keep them:**
- **`VoiceProfileRendererTest`** and **`DirectiveMinimalIntegrationTest.minimalDirective…`**: they build `new CognitiveSystemPromptRenderer(CognitionConfig.all())`, which is now EMERGENT, and assert that the voice and the briefing are present. They break whatever this plan does, because neocortex changed. Fix: `new CognitiveSystemPromptRenderer(CognitionConfig.all(), CharacterSource.BRIEFED)`, and add one EMERGENT assertion that they are absent.
- **`PromptInspectionTest`**: prints only (no assertions) with the same constructor. Same one-line fix, or print both modes. Its template-args check is unaffected.
- **`ProfileAwareDescriptorRegistrarTest`** (`@EnumSource(ProfileMode)`, expects 5): passes if `descriptors-emergent.yaml` has 5.
- **`experiment/PromptQualityTest`** (llm-eval, loops over `ProfileMode.values()` with `BriefingTransform`): exclude EMERGENT from the loop. BriefingTransform is meaningless for it.
- **`ManorResourceProfileTest`** (`dto.briefing()` contains "Penelope Pitstop"): unaffected; it reads BASELINE.
- `SignalPropagationBoundaryTest` and other users of the `CharacterCognition` constructor: give the constructor a default (PROSE) so their call sites stay as they are.

---

## 4. Cost

**Today, per acting character turn (autonomous mode):**
- 1 actor call on the `claude` backend (model not set in the app; the run names suggest Opus): about 4–8k input tokens per turn (`tick-timing-phase1-150.log`: 16.6k–32k characters) plus a cached system prompt, and about 0.4–0.85k output.
- Every tick, for every **active** agent, whether it acts or not: 1 appraisal call, plus regulation or coping when it fires.
- About 0.5 BDI calls per directed dialogue (S3).
- Occasional calls from S5–S11, about 0.1–0.3 per turn amortised, plus the narrator every 5 events or 15 s.

Inline classification rides on the actor call.

**Per-call figures from neocortex's real-model report** (`neocortex/docs/research/2026-11-29-real-model-first-run.md` §6, Haiku-class through the CLI):
- about 3.1k input and 0.33k output tokens per call;
- $0.20 for 435 calls, about $0.00046 per call as the CLI reports it;
- 2.25–2.9 sub-model calls per exchange measured; about 4–6 with the full pipeline.

Convert the actor tokens at your own model's rate; I did not price them.

**17 characters, about 200 events:**
- 200 events ≈ 130 actor turns, assuming about 1.5 events per turn (the era5 300-tick run: 336 events).
- With cadences of 1–4 ticks, about 9 agents act per tick, so the run is about 15 ticks.

| Calls | Today (briefed + live appraisal) | EMERGENT, full (inner life on) |
|---|---|---|
| Actor | 130 (≈0.85M input, ≈80k output) | same, about 1–2k fewer input tokens per turn (no templates or trait prose) |
| Appraisal | 17 × 15 = 255 | 255 |
| Regulation + coping + re-appraisal | about 0.5 per appraisal → 130 | 130 |
| BDI / other sub-models | about 80 | about 80 |
| Inner life | 0 (never ticked) | up to 255 if ticked every tick; realistically about 50 |
| Sub-model total | about 465 → about $0.21 at the measured rate | about 520–720 → $0.24–0.33 |

**Reading:**
- The actor calls dominate, by about 100× in tokens on a large model.
- Compared with **today**, emergent emotion costs almost nothing extra, because it is already on.
- Compared with a *clean* briefed profile (appraisal and regulation off, which is what the owner's rule describes), EMERGENT adds about 2.5–3 Haiku-class calls per agent per tick.
- Latency: appraisal before regulation is about 12 s per tick through the CLI and about 5 s on the API, for 17 agents in parallel under the gate (`casehub.platform.agent.gate.concurrency.max=10`).

**Fix worth making for EMERGENT:** appraise only on ticks that carry something new for the agent. Today a non-acting agent re-appraises "You are in the kitchen." every tick. Passing `null` as the observation when `lastActionResult` has not changed would cut appraisal calls by roughly the inverse of the mean cadence, about 40%.

---

## 5. Evaluation: EMERGENT against GENERIC-briefed

| Instrument | What it measures | Use for the comparison |
|---|---|---|
| Drive expression (`docs/eval/classify_emotions.py`, full mode; reads the drive list of `social-config-generic.yaml`) | per-drive quality, differentiation, register, trigger rate | Score EMERGENT transcripts **against GENERIC's drive rubric**. This asks whether emergence recovers the character the author had in mind. **Confound:** briefed characters are told those drives and conventions, so they score high by construction; read EMERGENT's score as recovery, not as the same quantity |
| Personality emergence (`RelationalModelEvalTest`, now in neocortex `caps-llm-classifier`) | "emerged vs scripted", 0–5, single-event micro tests | Category B ("social-config rendering") is the right mode: point it at the EMERGENT social config |
| Sleep derivation (`SleepDerivationEvalTest`, same place) | quality of consolidated attractors and tendencies | Measures consolidation, not briefing; compare EMERGENT with GENERIC directly |

**Success for emergence:**
1. A blind classifier can tell the characters apart from behaviour alone.
2. Each character is consistent with itself over time: first half against second half of the run.
3. No pop-culture leakage: zero keyword hits, and a judge asked "which franchise is this?" does no better than with neutral text.
4. Behaviour follows experience: a betrayal visibly changes trust afterwards.

**The smallest experiment that would show distinguishability.** Run three autonomous runs of 5 characters, about 130 turns each:
- EMERGENT;
- GENERIC-briefed (the upper bound);
- a **null control**: EMERGENT with neutral facets and axes and no biographies. This separates "personality made them different" from "names and positions made them different".

Then:
- Sample 20 dialogue+thinking excerpts per character per run (n = 100 per run). Replace names with A–E and strip every proper noun.
- Task 1, match: the judge sees only the five facet vectors plus axes (no prose) and assigns each excerpt to one of them. Chance is 20%. At n = 100, 35% or more rejects chance at p < 0.01.
- Task 2, same-speaker: 200 excerpt pairs per run, "same character?", scored by AUC.
- Consistency: Task 1 accuracy computed separately on the first and second halves of the run.
- Expected order if emergence works: briefed ≥ EMERGENT ≫ null ≈ chance.

Cost: 3 × 130 actor turns plus the sub-models (§4), plus about 900 Haiku-class judge calls, about $0.40 at the measured rate. The actor calls dominate.

This needs B1–B3 fixed first. Otherwise the null control and EMERGENT may be the same thing, because derivation never sees the facets.

---

## 6. Decisions for the owner

- **Q1. Speech layer.** Is accent or dialect allowed as a separate "speech layer" outside character — a post-processor, or one instruction such as "render dialogue in East London dialect" that is labelled as presentation, not character?
  - Either: allow it, which brings back much of the comedy but is author text reaching the actor, so the run is no longer purely emergent.
  - Or: forbid it.
  - **Recommendation: forbid it in EMERGENT**, and test it later as a separate EMERGENT+SPEECH variant. Evidence: in GENERIC the voice fields reach the actor almost nowhere today (unparsed keys, not rendered), and accent comes from the briefing and template sentences. So the speech layer's contribution is unmeasured and should be its own condition.
- **Q2. Declared descriptor goals.** Do they count as briefing?
  - Either: yes, drop them (goals form from drives and memories).
  - Or: keep them as world/plot objectives.
  - **Recommendation: drop the character goals; keep plot facts as memories or world state.** Evidence: "Stay in character as the estate manager" and "Kill Clara" pass straight through A2, S6 and S8 into the actor prompt and the plans, and neocortex's own table lists declared goals as "ambiguous, unchanged".
- **Q3. Hidden identity and plot obligations** (Pemberton's disguise, "never reveal").
  - Either: a game rule, kept as a world fact the engine enforces (for example, an unmasking ends the scenario).
  - Or: a character script, dropped.
  - **Recommendation: a world fact plus a memory, with no constraint text.** Neocortex `social-inference` already models hidden roles from evidence. Accept that the tea-poisoning plot may not happen.
- **Q4. Named custom drives** (scheming 0.9, gloating 0.7).
  - Either: keep them as numeric seeds. They are character-specific motives chosen by the author: briefing in numeric form.
  - Or: use only neocortex's four derived drives.
  - **Recommendation: drop them for EMERGENT**, but keep the drive rubric for scoring (§5). This is the cleanest test of whether those motives emerge.
- **Q5. Actor-reported emotion** (`moodImpact` PAD and the `aside` "for the audience").
  - Either: keep them.
  - Or: in EMERGENT, take emotion only from appraisal and drop `aside`.
  - **Recommendation: drop both in EMERGENT.** Evidence: `moodImpact` feeds mood through `InteractionAppraisal` and `seedMoodFallback` alongside live appraisal, which is a second, actor-authored emotion source and exactly the stream-mixing the rule forbids. `aside` is theatre framing.
- **Q6. The existing profiles mix streams.** They are briefed and run emergent appraisal and regulation.
  - Either: leave them as "legacy hybrid" and label them so.
  - Or: turn appraisal and regulation off for them, which makes them clean briefed profiles but moves their eval baselines.
  - **Recommendation: label them hybrid now; add a clean `GENERIC_BRIEFED` (appraisal off) only if the §5 comparison needs a cost-matched baseline.**
- **Q7. Cast size.** Is the first EMERGENT run 5 characters, or 17?
  - **Recommendation: 5.** The other 12 have no neutral names, facets or biographies; they exist only in COMPOSITE under cartoon names.

## Risks

1. **The host is the leak.** Most briefing reaches the actor through host code that neocortex's gate never sees (A1, A2's `CharacterCognition` sections, S6, S8, S11, S12). The lint is heuristic, and it misses third-person trait prose and memories invented to plant a trait. So the EMERGENT path must leave this text out *by construction* (a separate enum branch, separate config files) and use the lint only as a backstop at FAIL in tests.
2. **The comparison can be invalid without anyone noticing.** B1–B3 mean facets and descriptors may not reach derivation in renamed profiles. An EMERGENT run built on that would compare characters whose personality never reached the pipeline. Fix B1–B3 and test them before any eval.
3. **The demo changes character.** EMERGENT loses accents, catchphrases, comedic conventions and the scripted plot. In the drive-expression instrument it will score lower than briefed by construction. Read it with the confound in mind, and judge it on distinguishability and consistency, not on rubric score.
