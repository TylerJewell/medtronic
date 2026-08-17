# Implementation Plan: Continuous Deep-Agent Framework Research

**Branch**: `001-deep-agent-research` | **Date**: 2026-08-17 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/001-deep-agent-research/spec.md`

## Summary

A continuously running service that discovers agentic-AI frameworks, researches each one against a
shared versioned rubric, and serves the results as an evidence-backed comparison through a
JavaScript-free HTML console.

Three Autonomous Agents do the investigative work in a delegative pattern, with the context boundary
drawn at **one framework × one dimension** — the narrowest unit that still contains a complete
question, and the same unit the data model records. A Workflow driven by a re-arming TimedAction runs
the fixed daily monitoring cycle. Event Sourced Entities hold frameworks and assessments, so
supersession history is the journal rather than an added feature. Views back the pages.

The design's load-bearing decision is that **a graded assessment is rejected unless its quoted
evidence is a verbatim substring of source text the system itself retrieved and stored**. This is
deterministic domain code, not a prompt and not a reviewing model. It is what makes "every rating is
evidence-backed" a structural property instead of an aspiration, and it is what makes the output
trustworthy to a reader who is skeptical of a comparison produced by a system built on one of the
frameworks it compares.

## Technical Context

**Language/Version**: Java 25 (Temurin 25.0.2), targeting the Akka SDK's supported baseline
**Primary Dependencies**: Akka SDK 3.6.3 (`io.akka:akka-javasdk-parent`). One external integration: an
MCP server providing web fetch and search (justified in Complexity Tracking). No template engine, no
front-end framework, no build tooling beyond Maven.
**Storage**: Akka Event Sourced Entities and Key Value Entities; Views for read models. No external
database.
**Testing**: JUnit 5 with `TestKitSupport`; `TestModelProvider` per agent class for deterministic
agent tests (`akka-context/sdk/autonomous-agents/testing.html.md`); pure unit tests for domain logic.
**Target Platform**: Akka runtime, single region (research R-007). Local dev-mode HTTP port **9009**.
**Project Type**: Akka service with an in-service web console — one deployable unit, no separate
frontend.
**Performance Goals**: A comparison of 8 frameworks × 10 dimensions completes within 30 minutes
(SC-001), achieved by fanning out to 4 parallel `DimensionAnalyst` workers per framework with
frameworks researched concurrently. Page rendering reads stored data only — no retrieval, no model
call — so pages return in tens of milliseconds regardless of research activity.
**Constraints**: No JavaScript anywhere in the console (user requirement, research R-001). All
evidence quotes must be verbatim-grounded before a grade is accepted (R-004). All rendered values
escaped at one chokepoint (R-008). Model output is untrusted until grounded (spec A-010).
**Scale/Scope**: Tens of frameworks, ~10 rubric dimensions, one shared watchlist, a small research
team. Not multi-tenant.

**Resolved during Phase 0**: the "pure HTML/CSS in static resources" constraint (R-001), agent
decomposition (R-003), evidence grounding (R-004), external retrieval (R-005), scheduling (R-006), and
the two open spec questions FR-028 and FR-030 (R-009). No `NEEDS CLARIFICATION` remains.

## Constitution Check

*Constitution v1.0.0. Evaluated before Phase 0; re-evaluated after Phase 1 — result unchanged.*

### I. Akka SDK First (NON-NEGOTIABLE) — PASS with one justified dependency

Every component is an Akka primitive: Autonomous Agents, request-based Agent, Workflow, TimedAction,
Event Sourced Entities, Key Value Entities, Views, HTTP Endpoints. State, scheduling, durability, and
coordination all come from the SDK; none is hand-rolled.

One external dependency: an MCP server for web fetch and search. Justified in Complexity Tracking —
retrieving the public web is irreducibly external and the SDK offers no crawler. It is reached through
the SDK's own MCP integration, not a bespoke HTTP client.

Two dependencies deliberately **not** taken, each replaceable by a small amount of application code as
the constitution directs: a server-side template engine (Java text blocks plus a ~40-line escaping
helper) and any front-end framework (excluded by the requirement itself).

### II. Design Principles — PASS

- **Domain independence**: grading, evidence grounding, staleness, access policy, and constraint
  ranking are pure functions over records in the domain package, with no Akka types. The grounding
  check — the feature's most important logic — is unit-testable with no runtime and no model.
- **API isolation**: the console endpoints define their own page-view records. Domain records are
  never rendered directly, and never serialized to a caller.
- **Single responsibility**: each agent holds one concern. `DimensionAnalyst` assesses one dimension
  of one framework and does nothing else; `CandidateScout` only searches; `FrameworkResearcher` only
  decomposes and collects. Matrix composition and ranking are not agents at all, because they are
  projections and arithmetic.
- **Descriptive naming**: `FrameworkResearcher`, `DimensionAnalyst`, `CandidateScout`,
  `MonitoringCycleWorkflow`, `AssessmentEntity`. No `Manager`, `Service`, or `Handler`.

### III. Test Coverage — PASS

- Domain unit tests: evidence grounding (including the adversarial case — a fabricated quote against a
  real snapshot must be rejected), staleness computation, vendor-only-evidence rejection, access-policy
  refusal, constraint elimination and ranking.
- Agent integration tests with `TestModelProvider`: delegation fan-out, task completion, the rejected-
  assessment retry path, iteration-limit exhaustion producing a recorded failure rather than a hang.
- Entity tests: every invariant in `data-model.md`, each asserted as a rejected command.
- Endpoint tests: the eight contract tests in `contracts/console-pages.md`, including the escaping
  tests and the "no `<script>` in any response" test that keeps the console JavaScript-free by
  assertion rather than by intention.

### IV. Simplicity — PASS, with the multi-agent decomposition justified

Simplifications actively taken during design, each recorded because the more elaborate version was the
obvious first instinct:

- **No comparison-composing agent.** The matrix is a View projection. A model here would insert an
  unauditable, non-reproducible step into the one artifact SC-008 requires to be reproducible.
- **No verifier agent** as the primary evidence control. A substring check is deterministic, free, and
  cannot be talked around; a reviewing model is neither.
- **No `Watchlist` entity.** The watchlist is a View over framework state.
- **No `CandidateProposal` entity.** It is the `PROPOSED` state of `Framework`; it has no life after
  the decision.
- **No `Digest` entity.** It is a bounded View query plus one stored timestamp.
- **Ranking split from judgement.** The model produces dimension weights and hard constraints; plain
  code applies them. Auditable and testable without a model.

The one place complexity is genuinely added — four agents rather than one — is justified below.

### Post-Phase-1 re-evaluation

Unchanged. Phase 1 removed three entities relative to a naive reading of the spec's entity list and
added no components. The dependency count is unchanged.

## Project Structure

### Documentation (this feature)

```text
specs/001-deep-agent-research/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/
│   └── console-pages.md # Phase 1 output — the HTML console contract
├── checklists/
│   └── requirements.md  # Spec quality checklist
└── tasks.md             # Phase 2 — created by /akka:tasks, not by this command
```

### Source Code (repository root)

```text
src/main/java/com/example/
├── domain/                          # Pure Java. No Akka types. No I/O.
│   ├── Framework.java               # + FrameworkState, Discovery
│   ├── SourceRef.java               # + SourceKind, AccessPolicy
│   ├── SourceSnapshot.java          # + RetrievalOutcome
│   ├── Evidence.java                # + Classification
│   ├── EvidenceGrounding.java       # THE invariant: verbatim substring check (R-004)
│   ├── Assessment.java              # + AssessmentOutcome (sealed), Grade
│   ├── Rubric.java                  # + Dimension
│   ├── Comparison.java              # + Coverage, CellRef
│   ├── ChangeRecord.java
│   ├── Staleness.java
│   ├── AccessPolicyCheck.java       # robots + rate limit, decided before retrieval
│   └── ShortlistRanking.java        # constraint elimination + ordering, deterministic
│
├── application/
│   ├── FrameworkEntity.java         # Event Sourced
│   ├── AssessmentEntity.java        # Event Sourced — journal is the supersession history
│   ├── RubricEntity.java            # Event Sourced — versioned
│   ├── SourceSnapshotEntity.java    # Key Value — immutable once written
│   ├── ComparisonEntity.java        # Key Value — pinned to assessment event ids
│   ├── FrameworkResearcher.java     # AutonomousAgent — delegates per dimension
│   ├── DimensionAnalyst.java        # AutonomousAgent — one framework × one dimension
│   ├── CandidateScout.java          # AutonomousAgent — discovery
│   ├── SituationInterpreter.java    # request-based Agent — situation → weights + constraints
│   ├── ResearchTasks.java           # Task definitions and typed results
│   ├── RetrievalTools.java          # @FunctionTool — snapshot-then-read
│   ├── AssessmentTools.java         # @FunctionTool — recordAssessment, returns rejection reasons
│   ├── MonitoringCycleWorkflow.java # fixed daily sequence
│   ├── MonitoringScheduler.java     # TimedAction, re-arms its own timer
│   ├── FrameworkDirectoryView.java
│   ├── AssessmentMatrixView.java
│   └── ChangeLogView.java
│
└── api/
    ├── ResearchConsoleEndpoint.java # every page and form target
    ├── ConsoleAssetsEndpoint.java   # /assets/** → static-resources
    ├── Html.java                    # escaping chokepoint; no raw-output method exists
    └── pages/                       # one record + render method per page
        ├── WatchlistPage.java
        ├── ComparisonPage.java
        ├── CellPage.java
        ├── CandidatesPage.java
        ├── FrameworkPage.java
        ├── RecommendPage.java
        ├── DigestPage.java
        ├── ActivityPage.java
        └── RubricPage.java

src/main/resources/
├── application.conf                 # dev-mode.http-port = 9009; cadences; freshness window
└── static-resources/
    ├── console.css                  # the only stylesheet
    └── favicon.ico

src/test/java/com/example/
├── domain/                          # pure unit tests — no runtime, no model
├── application/                     # entity + agent tests (TestModelProvider)
└── api/                             # endpoint contract tests incl. escaping and no-JS
```

**Structure Decision**: The standard Akka three-package layout (`domain` / `application` / `api`)
already scaffolded in this project, extended in place. There is no `frontend/` directory and no
frontend build — the console is Java rendering HTML plus one CSS file packaged in
`static-resources`, which is the whole point of research R-001. The `api/pages/` subpackage exists so
that adding a page never means editing a large endpoint class, and so each page's escaping is visible
in one small file.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| External MCP dependency for web fetch/search | Reading the public web is the feature's entire input. The SDK has no crawler and no amount of application code substitutes for one. | A hand-written HTTP client would reimplement fetching, extraction, robots handling, and rate limiting — more code, more risk, outside the SDK, against constitution I's preference for SDK-native integration points. MCP is the SDK's own integration path. |
| Four agents rather than one | `coordination.html.md:161` names "explainability and auditability are requirements" as a reason for multiple agents; FR-024 and FR-026 make auditability a hard requirement here. Context isolation is also what FR-010 depends on: analysts that can see each other's conclusions anchor on them, and contradictions stop surfacing. Parallel fan-out is what makes SC-001's 30-minute target reachable across 80 independent assessments. | One agent holding 10 dimensions × N frameworks is the diluted-context case `autonomous-agents.html.md:20` argues against; it also serialises work that is naturally parallel and produces a single opaque reasoning trace where the spec requires per-claim traceability. |
| A Workflow *and* Autonomous Agents in one service | They answer different questions. The monitoring cycle's step order is fixed and known in advance — the documented criterion for a Workflow (`autonomous-agents.html.md:65`). The research inside it is open-ended — the documented criterion for an Autonomous Agent. | Making the cycle an agent would let a model decide the order of a sequence that has no reason to vary, adding cost and nondeterminism to bookkeeping. Making the research a Workflow would require knowing the investigation path before investigating. |

## Post-Design Verification

Traceability from spec requirements to design artifacts:

| Requirement group | Where satisfied |
|-------------------|-----------------|
| FR-001…004 watchlist and discovery | `FrameworkEntity`, `CandidateScout`, `/candidates` + accept/reject forms |
| FR-005…011 evidence and assessment | `RubricEntity`, `AssessmentEntity` invariants, `EvidenceGrounding`, `DimensionAnalyst` |
| FR-012…016 comparison and recommendation | `AssessmentMatrixView`, `/compare`, `/cell/…`, `SituationInterpreter` + `ShortlistRanking` |
| FR-017…023 continuous operation | `MonitoringScheduler`, `MonitoringCycleWorkflow`, task durability, `/activity`, `/digest` |
| FR-024…027 integrity and governance | Uniform rubric application, disclosure rendered from data, `AccessPolicyCheck`, `ComparisonEntity` pinning, override path |
| SC-002 zero ungrounded ratings | Structural — `EvidenceGrounding` at the entity boundary, not a measured statistic |
| SC-004 Akka surfaced unprompted | `CandidateScout`; the acceptance walkthrough in `quickstart.md` |
| SC-008 reproducibility | `ComparisonEntity` pins assessment **event ids**; snapshots immutable |
| SC-009 30-day unattended run | Task and Workflow durability; timer retries indefinitely |

**Two risks carried into implementation**, neither resolvable at planning time:

1. **Discovery recall (SC-003, SC-004) is a search-strategy problem, not an architectural one.** The
   machinery can be correct while the scout still fails to surface Akka Autonomous Agents. This is the
   feature's headline requirement, so it needs its own tuning task and its own test against a curated
   reference list — not just an integration test proving the task completes.
2. **Grade quality (SC-006, SC-007) is not enforced by the grounding check.** Grounding guarantees a
   quote is real; it does not guarantee the quote supports the grade assigned. Closing that gap is the
   place where a verifier agent genuinely earns its cost, and it is deliberately deferred rather than
   forgotten.

## Next

`/akka:tasks` to generate the dependency-ordered task breakdown.
