---
description: "Task list for 001-deep-agent-research"
---

# Tasks: Continuous Deep-Agent Framework Research

**Input**: Design documents from `/specs/001-deep-agent-research/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/console-pages.md

**Tests**: Included. Constitution III makes test coverage non-negotiable, and the feature's central
invariant (evidence grounding, research R-004) is only credible if it is tested adversarially.

**Organization**: Grouped by user story so each is independently implementable and testable.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story the task serves

## Path Conventions

Akka service, single project. `src/main/java/com/example/{domain,application,api}`,
`src/test/java/com/example/…`, resources under `src/main/resources/`.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Configuration and packaging that everything else assumes.

- [X] T001 Set dev-mode HTTP port 9009 and research cadences in src/main/resources/application.conf
- [X] T002 [P] Create Java/Maven .gitignore covering target/, *.class, .idea/, .env* in .gitignore
- [X] T003 [P] Create the console stylesheet in src/main/resources/static-resources/console.css
- [X] T004 [P] Remove the scaffold placeholder package-info files under src/main/java/com/example/

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: The pure domain layer and the persistence components every story reads and writes.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

### Domain (pure Java, no Akka types — constitution II)

- [X] T005 [P] Define Grade and AssessmentOutcome sealed interface in src/main/java/com/example/domain/AssessmentOutcome.java
- [X] T006 [P] Define Evidence and Classification in src/main/java/com/example/domain/Evidence.java
- [X] T007 [P] Define SourceRef, SourceKind, AccessPolicy in src/main/java/com/example/domain/SourceRef.java
- [X] T008 [P] Define SourceSnapshot and RetrievalOutcome in src/main/java/com/example/domain/SourceSnapshot.java
- [X] T009 [P] Define Dimension and Rubric with versioning in src/main/java/com/example/domain/Rubric.java
- [X] T010 [P] Define Framework, FrameworkState, Discovery, CandidateProposal in src/main/java/com/example/domain/Framework.java
- [X] T011 [P] Define FrameworkEvent sealed interface in src/main/java/com/example/domain/FrameworkEvent.java
- [X] T012 [P] Define Assessment and AssessmentEvent sealed interface in src/main/java/com/example/domain/Assessment.java
- [X] T013 Implement the verbatim grounding check (research R-004) in src/main/java/com/example/domain/EvidenceGrounding.java
- [X] T014 [P] Implement staleness computation in src/main/java/com/example/domain/Staleness.java
- [X] T015 [P] Implement robots/rate-limit access policy decision in src/main/java/com/example/domain/AccessPolicyCheck.java

### Domain tests (write before the entities that depend on them)

- [X] T016 [P] Test grounding accepts a real quote and rejects a fabricated one in src/test/java/com/example/domain/EvidenceGroundingTest.java
- [X] T017 [P] Test staleness boundary conditions in src/test/java/com/example/domain/StalenessTest.java
- [X] T018 [P] Test access-policy refusal is distinct from unreachable in src/test/java/com/example/domain/AccessPolicyCheckTest.java

### Persistence components

- [X] T019 [P] Implement FrameworkEntity (Event Sourced) with lifecycle invariants in src/main/java/com/example/application/FrameworkEntity.java
- [X] T020 [P] Implement AssessmentEntity (Event Sourced) rejecting ungrounded grades in src/main/java/com/example/application/AssessmentEntity.java
- [X] T021 [P] Implement RubricEntity (Event Sourced) with monotonic versioning in src/main/java/com/example/application/RubricEntity.java
- [X] T022 [P] Implement SourceSnapshotEntity (Key Value, write-once) in src/main/java/com/example/application/SourceSnapshotEntity.java
- [X] T023 [P] Implement FrameworkDirectoryView over FrameworkEntity in src/main/java/com/example/application/FrameworkDirectoryView.java
- [X] T024 [P] Implement AssessmentMatrixView over AssessmentEntity in src/main/java/com/example/application/AssessmentMatrixView.java

### Entity tests

- [X] T025 [P] Test AssessmentEntity rejects a graded outcome with no evidence in src/test/java/com/example/application/AssessmentEntityTest.java
- [X] T026 [P] Test FrameworkEntity state transitions and required reasons in src/test/java/com/example/application/FrameworkEntityTest.java

### Rendering foundation

- [X] T027 Implement the HTML escaping chokepoint with no raw-output path (research R-008) in src/main/java/com/example/api/Html.java
- [X] T028 [P] Test that Html escapes angle brackets, quotes, and ampersands in src/test/java/com/example/api/HtmlTest.java
- [X] T029 Implement ConsoleAssetsEndpoint serving /assets/** from static-resources in src/main/java/com/example/api/ConsoleAssetsEndpoint.java

**Checkpoint**: Domain and persistence complete and tested. User story work can begin.

---

## Phase 3: User Story 1 — Ask a comparison question, get an evidence-backed answer (Priority: P1) 🎯 MVP

**Goal**: A researcher opens the console and reads a cited comparison matrix, drilling into the
evidence behind any cell.

**Independent Test**: Seed frameworks and assessments directly, then load `/compare` and any
`/cell/{f}/{d}`. Every graded cell links to evidence with a source and retrieval date; unrated cells
read `Unknown — no source found`. No model and no network involved.

### Tests for User Story 1

- [X] T030 [P] [US1] Contract test: every page returns 200 text/html in src/test/java/com/example/api/ConsolePagesTest.java
- [ ] T031 [P] [US1] Test a comparison of a framework with assessments renders graded and Unknown cells in src/test/java/com/example/api/ComparisonRenderingTest.java

### Implementation for User Story 1

- [X] T032 [P] [US1] Implement rubric seeding of the v1 dimensions in src/main/java/com/example/application/RubricSeed.java
- [X] T033 [P] [US1] Implement the watchlist page view model and renderer in src/main/java/com/example/api/pages/WatchlistPage.java
- [X] T034 [P] [US1] Implement the comparison matrix renderer with coverage line in src/main/java/com/example/api/pages/ComparisonPage.java
- [X] T035 [P] [US1] Implement the evidence drill-down renderer in src/main/java/com/example/api/pages/CellPage.java
- [X] T036 [P] [US1] Implement the framework detail renderer with self-comparison disclosure in src/main/java/com/example/api/pages/FrameworkPage.java
- [X] T037 [P] [US1] Implement the rubric page renderer in src/main/java/com/example/api/pages/RubricPage.java
- [X] T038 [US1] Implement ResearchConsoleEndpoint routing for GET /, /compare, /cell, /framework, /rubric in src/main/java/com/example/api/ResearchConsoleEndpoint.java

**Checkpoint**: The console reads and renders stored research. US1 is independently demonstrable.

---

## Phase 4: User Story 2 — The system finds what the researcher didn't know to look for (Priority: P2)

**Goal**: Discovery proposes in-scope frameworks absent from the watchlist — including Akka
Autonomous Agents from a DeepAgents-only seed — and the researcher accepts or rejects each.

**Independent Test**: Seed only DeepAgents, run discovery with a mocked model, and confirm proposals
appear at `/candidates` with rationale and source. Accept one and confirm it becomes tracked.

### Tests for User Story 2

- [X] T039 [P] [US2] Test reject without a reason returns 400 and leaves state unchanged in src/test/java/com/example/api/ConsolePagesTest.java
- [ ] T040 [P] [US2] Test CandidateScout proposes frameworks via TestModelProvider in src/test/java/com/example/application/CandidateScoutTest.java

### Implementation for User Story 2

- [X] T041 [P] [US2] Define task types and typed results in src/main/java/com/example/application/ResearchTasks.java
- [X] T042 [P] [US2] Implement retrieval tools that snapshot before reading in src/main/java/com/example/application/RetrievalTools.java
- [X] T043 [US2] Implement CandidateScout autonomous agent in src/main/java/com/example/application/CandidateScout.java
- [X] T044 [US2] Implement the candidates page with accept/reject forms in src/main/java/com/example/api/pages/CandidatesPage.java
- [X] T045 [US2] Add candidate accept/reject/discovery-run form handling to src/main/java/com/example/api/ResearchConsoleEndpoint.java

**Checkpoint**: Discovery closes the blind spot. US1 and US2 both work.

---

## Phase 5: User Story 3 — Research stays current without anyone re-running it (Priority: P2)

**Goal**: Frameworks are researched by agents and re-researched when sources change materially.

**Independent Test**: Trigger research on a framework with a mocked model; confirm assessments are
recorded with grounded evidence. Change a snapshot's content hash and confirm the affected
assessments are superseded with history retained.

### Tests for User Story 3

- [ ] T046 [P] [US3] Test DimensionAnalyst records grounded assessments and retries on rejection in src/test/java/com/example/application/DimensionAnalystTest.java
- [ ] T047 [P] [US3] Test FrameworkResearcher delegates one subtask per dimension in src/test/java/com/example/application/FrameworkResearcherTest.java

### Implementation for User Story 3

- [X] T048 [US3] Implement assessment-recording tools that return rejection reasons to the model in src/main/java/com/example/application/AssessmentTools.java
- [X] T049 [US3] Implement DimensionAnalyst autonomous agent in src/main/java/com/example/application/DimensionAnalyst.java
- [X] T050 [US3] Implement FrameworkResearcher with Delegation capability in src/main/java/com/example/application/FrameworkResearcher.java
- [X] T051 [US3] Implement the activity page with meta-refresh in src/main/java/com/example/api/pages/ActivityPage.java
- [X] T052 [US3] Add research-trigger and activity routes to src/main/java/com/example/api/ResearchConsoleEndpoint.java
- [ ] T053 [US3] Implement MonitoringCycleWorkflow for the fixed daily cycle in src/main/java/com/example/application/MonitoringCycleWorkflow.java
- [ ] T054 [US3] Implement MonitoringScheduler TimedAction that re-arms its own timer in src/main/java/com/example/application/MonitoringScheduler.java
- [ ] T055 [US3] Implement ChangeLogView over assessment supersession events in src/main/java/com/example/application/ChangeLogView.java

**Checkpoint**: Research runs and stays current.

---

## Phase 6: User Story 4 — A recommendation for a specific situation (Priority: P3)

**Goal**: A situation description yields a ranked shortlist with disqualifying evidence named.

**Independent Test**: Submit a situation with a hard constraint; confirm failing candidates are
excluded with evidence, and that ranking uses only non-Unknown dimensions.

- [ ] T056 [P] [US4] Test constraint elimination and tie reporting in src/test/java/com/example/domain/ShortlistRankingTest.java
- [ ] T057 [P] [US4] Implement deterministic elimination and ordering in src/main/java/com/example/domain/ShortlistRanking.java
- [ ] T058 [US4] Implement SituationInterpreter request-based agent in src/main/java/com/example/application/SituationInterpreter.java
- [ ] T059 [US4] Implement the recommend page and form in src/main/java/com/example/api/pages/RecommendPage.java
- [ ] T060 [US4] Add GET/POST /recommend routes to src/main/java/com/example/api/ResearchConsoleEndpoint.java

---

## Phase 7: User Story 5 — Periodic digest of what changed (Priority: P3)

**Goal**: A period digest reports changes exactly once, and says so when nothing changed.

**Independent Test**: Produce changes across two cycles; confirm the digest contains only changes
since the previous digest.

- [ ] T061 [P] [US5] Test the digest reports each change exactly once in src/test/java/com/example/application/DigestTest.java
- [ ] T062 [US5] Implement digest assembly bounded by lastDigestAt in src/main/java/com/example/application/DigestAssembly.java
- [ ] T063 [US5] Implement the digest page renderer in src/main/java/com/example/api/pages/DigestPage.java
- [ ] T064 [US5] Add GET /digest route to src/main/java/com/example/api/ResearchConsoleEndpoint.java

---

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T065 [P] Test that no page response body contains a script tag in src/test/java/com/example/api/ConsolePagesTest.java
- [X] T066 [P] Test that untrusted framework names and evidence quotes render escaped in src/test/java/com/example/api/ConsolePagesTest.java
- [X] T067 Implement researcher override with author and justification in src/main/java/com/example/application/AssessmentEntity.java
- [ ] T068 Implement comparison pinning to assessment event ids in src/main/java/com/example/application/ComparisonEntity.java
- [ ] T069 Test a regenerated comparison yields identical cell values in src/test/java/com/example/application/ComparisonReproducibilityTest.java
- [ ] T070 Tune CandidateScout search strategy against a curated reference list (plan risk 1) in src/main/java/com/example/application/CandidateScout.java
- [ ] T071 Run the quickstart.md walkthrough end to end against a live model provider

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies.
- **Foundational (Phase 2)**: depends on Setup. **Blocks every user story.**
- **US1 (Phase 3)**: depends on Phase 2 only.
- **US2 (Phase 4)**: depends on Phase 2. Independent of US1 in code; shares the endpoint file, so
  T045 must follow T038.
- **US3 (Phase 5)**: depends on Phase 2. Shares the endpoint file, so T052 must follow T045.
- **US4 (Phase 6)**, **US5 (Phase 7)**: depend on Phase 2; both read data US1 renders.
- **Polish (Phase 8)**: after the stories it covers.

### User Story Dependencies

Every story depends only on the foundational phase. The single sequencing constraint across stories
is `ResearchConsoleEndpoint.java` — one file touched by T038, T045, T052, T060, T064 — which must be
edited in order. Every other cross-story pair is genuinely parallel.

### Within Each User Story

Tests before implementation. Domain before entities, entities before views, views before pages, pages
before endpoint routes.

### Parallel Opportunities

- T002–T004 (Setup).
- T005–T012 (all domain types, different files).
- T016–T018 (domain tests).
- T019–T024 (entities and views).
- T033–T037 (page renderers).

---

## Parallel Example: Foundational Phase

```text
# All domain types together — different files, no shared state:
Task: "Define Grade and AssessmentOutcome in src/main/java/com/example/domain/AssessmentOutcome.java"
Task: "Define Evidence and Classification in src/main/java/com/example/domain/Evidence.java"
Task: "Define SourceRef, SourceKind, AccessPolicy in src/main/java/com/example/domain/SourceRef.java"
Task: "Define SourceSnapshot and RetrievalOutcome in src/main/java/com/example/domain/SourceSnapshot.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 only)

Phases 1 → 2 → 3. That yields a console rendering evidence-backed comparisons from stored data, with
no model and no network. It is demonstrable on its own and is the honest MVP: it replaces the
tabulating half of the tedium.

### Incremental Delivery

1. Setup + Foundational → the grounding invariant exists and is tested.
2. + US1 → readable, cited comparisons (MVP).
3. + US2 → the blind spot closes; this is the feature's headline.
4. + US3 → research runs itself and stays current.
5. + US4, US5 → decisions and reporting.

### Notes

- The load-bearing test is T016. If a fabricated quote can be recorded as evidence, every downstream
  guarantee is void, so it is written in the foundational phase, before anything depends on it.
- T070 is deliberately its own task. Discovery recall is a search-strategy problem that correct
  machinery does not solve, and it is the requirement the whole feature exists to satisfy.
