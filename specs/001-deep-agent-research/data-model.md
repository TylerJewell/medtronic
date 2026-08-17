# Phase 1 Data Model: Continuous Deep-Agent Framework Research

**Feature**: `001-deep-agent-research` | **Date**: 2026-08-17

Domain types are plain Java records with no Akka types, per constitution II (domain independence).
Component mapping is listed separately at the end.

---

## Framework

The candidate under evaluation. **Event Sourced Entity**, keyed by `frameworkId` (slug, e.g.
`akka-autonomous-agents`).

| Field | Type | Notes |
|-------|------|-------|
| `frameworkId` | `String` | Stable slug; the entity key |
| `displayName` | `String` | e.g. "Akka Autonomous Agents" |
| `aliases` | `Set<String>` | Prior and alternate names; supports the rename edge case |
| `publisher` | `String` | Used to set `vendorSourced` on evidence (FR-010) |
| `state` | `FrameworkState` | See below |
| `stateReason` | `String` | Why it is in that state — required for `REJECTED` and `ARCHIVED` |
| `sources` | `List<SourceRef>` | Canonical locations |
| `discoveredBy` | `Discovery` | `SEEDED` or `SCOUT` + the topic that surfaced it |

### FrameworkState

```
PROPOSED ──accept──> TRACKED ──archive──> ARCHIVED
    │                   │
    └───reject────> REJECTED
```

- `PROPOSED` — discovered, awaiting a researcher decision (FR-003).
- `TRACKED` — under active assessment and monitoring.
- `REJECTED` — declined. Terminal **for the topic that proposed it**; `stateReason` retained so the
  same proposal does not recur (FR-003).
- `ARCHIVED` — project abandoned or absorbed. Assessments are retained and remain visible; archival is
  itself a finding and is never a deletion.

**Invariants**

- `REJECTED` and `ARCHIVED` require a non-blank `stateReason`.
- A framework may not enter `TRACKED` without at least one `SourceRef`.
- Transitions out of `REJECTED` require an explicit researcher re-open, not a discovery run.

**Events**: `FrameworkProposed`, `FrameworkAccepted`, `FrameworkRejected`, `FrameworkArchived`,
`SourceAdded`, `SourceRemoved`, `AliasRecorded`.

---

## SourceRef and SourceSnapshot

**SourceRef** is the address; **SourceSnapshot** is what was actually retrieved and is the foundation
of every evidential claim.

`SourceRef` (value type inside `Framework`):

| Field | Type | Notes |
|-------|------|-------|
| `url` | `String` | |
| `kind` | `SourceKind` | `DOCUMENTATION`, `RELEASE_NOTES`, `REPOSITORY`, `ARTICLE` |
| `accessPolicy` | `AccessPolicy` | `ALLOWED`, `EXCLUDED_BY_POLICY` + reason (FR-025) |

**SourceSnapshot** — **Key Value Entity**, keyed by `snapshotId` (content hash of url + retrievedAt):

| Field | Type | Notes |
|-------|------|-------|
| `snapshotId` | `String` | |
| `url` | `String` | |
| `retrievedAt` | `Instant` | The retrieval date required by FR-007 |
| `publishedAt` | `Optional<Instant>` | When the source itself declares one |
| `contentHash` | `String` | Change detection for FR-018 |
| `text` | `String` | Extracted text **as retrieved** |
| `retrievalOutcome` | `RetrievalOutcome` | `RETRIEVED`, `UNREACHABLE`, `EXCLUDED_BY_POLICY` |

**Invariants**

- Immutable once written. A re-fetch produces a *new* snapshot; snapshots are never updated in place.
  Reproducibility (SC-008, FR-026) depends on this absolutely.
- `text` is non-empty when `retrievalOutcome == RETRIEVED`, empty otherwise.

---

## Evidence

A quoted passage drawn from one `SourceSnapshot`. The atomic unit that justifies a rating (FR-007).
Immutable; stored inside the `Assessment` that references it rather than as its own entity, because
evidence has no lifecycle independent of the assessment it supports.

| Field | Type | Notes |
|-------|------|-------|
| `snapshotId` | `String` | The snapshot the quote came from |
| `quote` | `String` | Verbatim passage |
| `vendorSourced` | `boolean` | True when the snapshot host belongs to the framework's publisher (FR-010) |
| `classification` | `Classification` | Fixed at `PUBLIC` this release; present so widening the corpus is an enforcement change, not a migration (research R-009) |

**Invariant — the one that carries the feature (FR-008, R-004)**

```
isGrounded(evidence, snapshot) ==
    snapshot.retrievalOutcome == RETRIEVED
    && normalize(snapshot.text).contains(normalize(evidence.quote))
```

`normalize` collapses whitespace and normalizes Unicode; it does not lowercase or strip punctuation,
since a quote that only matches after aggressive normalization is not the same claim.

A pure function over `(quote, snapshotText)`. No Akka types, no model, unit-testable in isolation.

---

## Dimension and Rubric

**Rubric** — **Event Sourced Entity**, keyed by `rubricId`; carries a monotonically increasing
`version`. One rubric applies to all frameworks (FR-005).

`Dimension` (value type):

| Field | Type | Notes |
|-------|------|-------|
| `dimensionId` | `String` | e.g. `durable-execution` |
| `name` | `String` | |
| `definition` | `String` | What the dimension means; injected into the analyst's task instructions |
| `gradeScale` | `List<Grade>` | The ordinal values permitted |

`Grade` is ordinal, not numeric (spec A-004): `ABSENT`, `PARTIAL`, `SUPPORTED`, `FIRST_CLASS` — plus
`UNKNOWN`, which is not a grade but the absence of one (see `Assessment`).

**Invariants**

- Adding a dimension increments `version` and never alters existing dimensions.
- Removing a dimension is not permitted; a dimension is retired by marking it inactive, so historical
  comparisons pinned to an earlier version remain renderable (FR-026, SC-008).

**Rubric v1 dimensions** (research R-009 — the regulated overlay arrives as v2, a data change):
`durable-execution`, `multi-agent-coordination`, `state-persistence`, `observability`,
`tool-integration`, `deployment-model`, `language-support`, `licensing`, `maturity`,
`typed-results`.

---

## Assessment

One `Framework` × one `Dimension`. **Event Sourced Entity**, keyed by `frameworkId:dimensionId`.
Event sourcing is the mechanism for FR-019 — history is not an added feature, it is the journal.

| Field | Type | Notes |
|-------|------|-------|
| `frameworkId`, `dimensionId` | `String` | |
| `rubricVersion` | `int` | Version in force when assessed |
| `outcome` | `AssessmentOutcome` | See below |
| `evidence` | `List<Evidence>` | Non-empty when graded |
| `assessedAt` | `Instant` | Drives staleness (FR-020) |
| `supersedes` | `Optional<String>` | Event id of the prior assessment |
| `override` | `Optional<ResearcherOverride>` | FR-027 |

### AssessmentOutcome

A sealed interface, so "unknown" cannot be confused with a grade:

- `Graded(Grade grade)` — requires non-empty, grounded evidence.
- `UnknownNoSource` — sources were read; none addressed this dimension.
- `UnknownInaccessible(String reason)` — sources could not be read (FR-009 — a different problem with
  a different fix, so a different type).
- `Contradicted(List<Evidence> conflicting)` — sources disagree; both retained, neither chosen
  (FR-010).

**Invariants**

- `Graded` with empty evidence is rejected at the entity boundary; the command fails and the caller
  receives the reason. A model cannot route around this.
- Every `Evidence` in a `Graded` or `Contradicted` outcome must satisfy `isGrounded`.
- `Graded` may not rest **solely** on `vendorSourced` evidence when a non-vendor snapshot exists for
  the same framework and dimension (FR-010, spec edge case).
- `ResearcherOverride` requires author and justification, and never removes the superseded
  system assessment from the journal (FR-027).

**Derived**: `isStale(now) == now - assessedAt > freshnessWindow` (default 30 days, spec A-005).
Computed, never stored — a stored staleness flag is wrong the moment the clock moves.

**Events**: `AssessmentRecorded`, `AssessmentSuperseded`, `AssessmentOverridden`,
`AssessmentMarkedUnverifiable`.

---

## CandidateProposal

A discovered framework awaiting a decision (FR-002, FR-003). Held as the `PROPOSED` state of
`Framework` plus these fields — not a separate entity, since it has no life after the decision.

| Field | Type | Notes |
|-------|------|-------|
| `rationale` | `String` | Why it is in scope |
| `supportingSnapshotId` | `String` | At least one source (FR-002) |
| `proposedAt` | `Instant` | Days-pending in the digest (US5) |
| `topic` | `String` | The discovery topic that surfaced it |

---

## Comparison

A produced matrix, pinned so it can be regenerated identically (FR-026, SC-008). **Key Value Entity**,
keyed by `comparisonId`.

| Field | Type | Notes |
|-------|------|-------|
| `comparisonId` | `String` | |
| `producedAt` | `Instant` | |
| `rubricVersion` | `int` | Pinned |
| `frameworkIds`, `dimensionIds` | `List<String>` | The axes |
| `cells` | `List<CellRef>` | `(frameworkId, dimensionId, assessmentEventId)` |
| `coverage` | `Coverage` | `candidatesConsidered`, `candidatesRejected`, `discoveryLastRan`, `unknownCellCount` (FR-004, FR-014) |

**Invariant**: cells reference a specific **assessment event id**, not the current assessment. This is
what makes regeneration from stored evidence yield identical values (SC-008) even after the underlying
assessment has been superseded.

---

## ChangeRecord

A material source change and what it superseded (FR-018, FR-019). Emitted by the monitoring cycle;
read through a View for digests.

| Field | Type | Notes |
|-------|------|-------|
| `frameworkId`, `dimensionId` | `String` | |
| `detectedAt` | `Instant` | |
| `triggeringSnapshotId` | `String` | The new snapshot whose hash differed |
| `before`, `after` | `AssessmentOutcome` | Both retained |

---

## Digest

A period report (FR-023, US5). Derived, not stored as an entity: a View query bounded by
`(lastDigestAt, now]`. The only stored state is `lastDigestAt`, held by the scheduler, which is what
guarantees a change is reported exactly once.

Contents: changed assessments, pending proposals with days-pending, newly stale or unverifiable
frameworks, unresolved questions. Reports "nothing changed" explicitly rather than being suppressed.

---

## Research tasks

Not application-defined types. These are Autonomous Agent `Task` definitions whose durable identity,
status, and typed result the runtime provides (`autonomous-agents/tasks.html.md`), satisfying the spec's
"Research Task" entity and FR-021.

| Task | Result type | Accepted by |
|------|-------------|-------------|
| `RESEARCH_FRAMEWORK` | `FrameworkResearchSummary(frameworkId, assessedDimensions, unknownDimensions, failures)` | `FrameworkResearcher` |
| `ASSESS_DIMENSION` | `DimensionAssessment(frameworkId, dimensionId, outcome, evidence)` | `DimensionAnalyst` |
| `DISCOVER_CANDIDATES` | `CandidateFindings(List<CandidateProposal>)` | `CandidateScout` |

Per-framework research tasks are created independently so one framework's failure or iteration-limit
exhaustion cannot prevent the others from completing (FR-011).

---

## Component mapping

| Domain concept | Akka component | Why |
|----------------|----------------|-----|
| Framework | Event Sourced Entity | Lifecycle transitions need an auditable history |
| SourceSnapshot | Key Value Entity | Immutable blob; no meaningful event history |
| Assessment | Event Sourced Entity | The journal **is** FR-019's supersession history |
| Rubric | Event Sourced Entity | Versioning is the point; each version is an event |
| Comparison | Key Value Entity | Written once, read many; pinned by construction |
| Evidence | value type inside Assessment | No independent lifecycle |
| ChangeRecord | event on Assessment + View | Derived from supersession, not separately authored |
| Digest | View query + `lastDigestAt` | Derived; storing it would duplicate the journal |

## Views

| View | Backs | Query |
|------|-------|-------|
| `FrameworkDirectoryView` | watchlist page, pending-proposals page | by `state`, by `topic` |
| `AssessmentMatrixView` | comparison matrix, staleness marking | by `frameworkId` × `dimensionId`, by `assessedAt` |
| `ChangeLogView` | digest | by `detectedAt` range |
