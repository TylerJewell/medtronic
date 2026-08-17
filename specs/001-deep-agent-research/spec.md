# Feature Specification: Continuous Deep-Agent Framework Research

**Feature Branch**: `001-deep-agent-research`
**Created**: 2026-08-17
**Status**: Draft
**Input**: User description: "Vijay at Medtronic was doing research on DeepAgents (he should have been looking at Akka's AutonomousAgent that is at doc.akka.io). He was doing research on comparing different frameworks. It was tedious, and he shouldn't have to do that work on his own. Design an Akka-based agentic workflow and continuously running system for his deep agent research."

## Problem

A technology researcher evaluating agentic-AI frameworks does the work by hand: find the candidate
frameworks, read each project's documentation, infer how each one handles the concerns that matter,
write it all into a comparison table, and then watch it go stale. Two failures follow from this.

The first is cost: the reading and tabulating is slow, repetitive, and has to be redone every time a
framework ships a release or the evaluation question changes.

The second is worse and is the failure that actually occurred: **the comparison silently omitted a
framework the researcher never found.** Vijay evaluated DeepAgents without ever surfacing Akka's
Autonomous Agents. A comparison is only as good as its candidate list, and a hand-built candidate
list is bounded by what one person happened to already know. Nothing in the manual process reports
its own blind spots.

This feature replaces that manual loop with a system that continuously discovers, researches, and
compares agentic frameworks on the researcher's behalf, and that reports what it does *not* know as
explicitly as what it does.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ask a comparison question, get an evidence-backed answer (Priority: P1)

The researcher states an evaluation question in plain language — for example, "compare the leading
agentic frameworks on durable multi-step execution and multi-agent coordination." The system returns
a comparison matrix: candidate frameworks down one axis, evaluation dimensions across the other, a
graded rating in each cell, and behind every rating the specific source passages that justify it,
each with its publication and retrieval date. Ratings the evidence does not support are reported as
"Unknown — no source found," never guessed.

**Why this priority**: This alone replaces the tedious work. Even with no scheduling, no monitoring,
and no discovery, a researcher who can ask one question and get a cited matrix in minutes instead of
days has the whole of the original value.

**Independent Test**: Submit a comparison question naming a set of frameworks and dimensions.
Verify a matrix comes back, that every non-Unknown cell links to at least one retrievable source
passage, and that the answer is reproducible from the stored evidence without re-reading the web.

**Acceptance Scenarios**:

1. **Given** a watchlist containing several agentic frameworks with researched evidence, **When** the
   researcher asks to compare them on a named set of dimensions, **Then** the system returns a matrix
   covering every framework × dimension pair, with each rated cell carrying at least one citation.
2. **Given** a dimension for which no source material addresses a particular framework, **When** the
   matrix is produced, **Then** that cell reads "Unknown — no source found" and is excluded from any
   summary ranking, rather than being rated by inference.
3. **Given** a produced comparison, **When** the researcher opens any individual cell, **Then** the
   system shows the quoted source passage, the source URL, the publication date, and the date the
   system retrieved it.
4. **Given** two sources that contradict each other on the same claim, **When** the cell is produced,
   **Then** the conflict is shown with both sources rather than resolved silently to one of them.

---

### User Story 2 - The system finds what the researcher didn't know to look for (Priority: P2)

The system continuously scans for agentic frameworks that are not on the watchlist and proposes them
as candidates, with a short justification of why each is in scope. The researcher accepts or rejects
each proposal. An accepted candidate is researched to the same depth as the rest and appears in
subsequent comparisons.

**Why this priority**: This is the failure that motivated the request. A researcher asking about
DeepAgents should be told that Akka Autonomous Agents exists and occupies the same problem space,
without having to know the name in advance. It ranks below P1 only because a cited comparison of a
known list is already useful; a comparison that repairs its own blind spots is the real goal.

**Independent Test**: Seed the watchlist with a deliberately incomplete list — DeepAgents only — and
run discovery. Verify the system proposes additional in-scope frameworks, including Akka Autonomous
Agents, each with a justification and a source, and that accepting a proposal causes that framework
to appear in the next comparison.

**Acceptance Scenarios**:

1. **Given** a watchlist seeded with only DeepAgents, **When** discovery runs, **Then** the system
   proposes at least the other widely-documented frameworks in the same problem space — including
   Akka Autonomous Agents — each with a one-line rationale and a source link.
2. **Given** a proposed candidate, **When** the researcher accepts it, **Then** the framework is
   researched across the full rubric and appears in the next comparison for that topic.
3. **Given** a proposed candidate, **When** the researcher rejects it, **Then** it is not proposed
   again for the same topic, and the rejection reason is retained.
4. **Given** a comparison is produced, **When** the researcher reads it, **Then** it states how many
   candidates were considered, how many were rejected, and when discovery last ran — so the reader
   can judge the coverage of the answer rather than assuming it.

---

### User Story 3 - Research stays current without anyone re-running it (Priority: P2)

The system re-examines every tracked framework's sources on an ongoing basis. When a source changes
in a way that alters an existing assessment — a release adds a capability, documentation reverses a
prior claim, a project is archived — the affected cells are re-researched and the change is recorded
with before and after values.

**Why this priority**: A comparison that is correct once and silently decays reproduces the original
problem on a delay. Equal in importance to discovery: both are about the answer being trustworthy
tomorrow, not just today.

**Independent Test**: Point a tracked framework at a source, produce an assessment, then change the
source so a capability claim flips. Verify the next monitoring cycle detects the change, re-researches
only the affected dimensions, and records both the previous and the new rating with the triggering
source.

**Acceptance Scenarios**:

1. **Given** a tracked framework with existing assessments, **When** one of its sources changes
   materially, **Then** the affected assessments are re-researched and superseded, with the prior
   version retained in history.
2. **Given** a source change that does not affect any rated dimension, **When** the monitoring cycle
   runs, **Then** no assessment is rewritten and no change is reported.
3. **Given** an assessment whose supporting evidence has not been re-verified within the freshness
   window, **When** that assessment appears in a comparison, **Then** it is marked as stale with the
   date of last verification.
4. **Given** a source that is unreachable across repeated attempts, **When** the monitoring cycle
   runs, **Then** the framework is flagged as unverifiable for that source and existing assessments
   are retained but marked unconfirmed, rather than being deleted or downgraded.

---

### User Story 4 - A recommendation for a specific situation, not a generic ranking (Priority: P3)

The researcher describes a concrete situation — the workload, the constraints, the non-negotiables —
and the system returns a ranked shortlist for that situation, stating which dimensions drove the
ranking, which candidates were eliminated and on what evidence, and what would have to be true for
the ranking to change.

**Why this priority**: Turns the reference material into a decision. Depends on P1's evidence base
existing, and a researcher can reach the same conclusion by reading the matrix, so it is an
accelerator rather than the core.

**Independent Test**: Submit a situation with an explicit hard constraint. Verify the shortlist
excludes every candidate that fails the constraint, that each exclusion names the evidence, and that
the ranking rationale references only dimensions with non-Unknown ratings.

**Acceptance Scenarios**:

1. **Given** a situation with a stated hard constraint, **When** the shortlist is produced, **Then**
   candidates failing that constraint are excluded with the disqualifying evidence named.
2. **Given** a shortlist, **When** the researcher reads the rationale, **Then** it identifies the
   dimensions that decided the ordering and the conditions under which the order would change.
3. **Given** a situation where the evidence cannot separate the top candidates, **When** the shortlist
   is produced, **Then** the system reports them as tied and names what evidence would break the tie,
   rather than manufacturing a winner.

---

### User Story 5 - Periodic digest of what changed (Priority: P3)

On a regular cadence the researcher receives a digest: newly proposed candidates awaiting a decision,
assessments that changed since the last digest, frameworks that have gone stale or unverifiable, and
open questions the system could not resolve from available sources.

**Why this priority**: Converts a system that must be visited into one that reports. Valuable but
strictly a delivery convenience over data that P2 and P3 already produce.

**Independent Test**: Run two monitoring cycles with a change between them, then request the digest.
Verify it contains exactly the changes since the previous digest and nothing already reported.

**Acceptance Scenarios**:

1. **Given** changes recorded since the last digest, **When** the next digest is produced, **Then** it
   lists those changes and omits changes already reported in an earlier digest.
2. **Given** no changes since the last digest, **When** the cadence elapses, **Then** the digest states
   that nothing changed rather than being suppressed.
3. **Given** candidate proposals awaiting a decision, **When** the digest is produced, **Then** they are
   listed with the number of days they have been pending.

---

### Edge Cases

- **A source is unreachable, rate-limited, or requires payment.** The dimension is left Unknown and the
  reason is recorded as an access failure, which is reported differently from "the source was read and
  said nothing on this point."
- **Two sources contradict each other.** Both are surfaced against the cell; the system does not pick a
  winner silently. Vendor-published claims are labelled as such and are never the sole basis for a
  rating on a dimension where a neutral source exists.
- **A framework is renamed, absorbed into another project, or archived.** Its history is preserved under
  the new identity, and archived projects are marked rather than deleted, since "this was abandoned" is
  itself a finding.
- **A dimension no source addresses.** Reported as Unknown. The system never fills a gap by reasoning
  from the framework's general design.
- **The corpus contains marketing material for one of the compared frameworks.** Ratings must be
  traceable to a specific claim in a source; promotional language is not usable as evidence for a
  capability rating.
- **A source's terms of use or robots directives prohibit automated retrieval.** That source is skipped
  and recorded as excluded-by-policy, which is visible in coverage reporting.
- **Two frameworks are at different maturity levels.** Maturity is itself a rated dimension rather than
  a hidden adjustment applied to other dimensions.
- **The evaluation rubric changes after assessments exist.** Existing assessments remain valid for the
  dimensions they covered; newly added dimensions start as Unknown and are queued for research rather
  than back-filled by inference.
- **Research on one framework fails or exceeds its effort budget.** The comparison is still produced,
  with that framework marked incomplete and the reason stated. One failure does not void the report.
- **Discovery proposes something that is not actually an agentic framework.** The researcher rejects
  it; the rejection is retained so the same proposal does not recur.

## Requirements *(mandatory)*

### Functional Requirements

**Watchlist and discovery**

- **FR-001**: System MUST maintain a watchlist of agentic frameworks under evaluation, each with an
  identity, a canonical set of sources, and a lifecycle state (proposed, tracked, rejected, archived).
- **FR-002**: System MUST continuously search for in-scope frameworks absent from the watchlist and
  record each as a proposed candidate with a rationale and at least one source.
- **FR-003**: System MUST require explicit researcher approval before a proposed candidate becomes
  tracked, and MUST retain rejections so a rejected candidate is not re-proposed for the same topic.
- **FR-004**: System MUST report, with every comparison, how many candidates were considered, how many
  were rejected, and when discovery last ran.

**Evidence and assessment**

- **FR-005**: System MUST evaluate every tracked framework against a shared, versioned rubric of
  evaluation dimensions, so that all frameworks are judged on identical criteria.
- **FR-006**: System MUST record every rating as an assessment linking one framework, one dimension,
  one graded value, and one or more evidence items.
- **FR-007**: System MUST store each evidence item with the quoted source passage, source location,
  publication date where available, and the date the system retrieved it.
- **FR-008**: System MUST reject any assessment that carries a graded value without at least one
  evidence item, and MUST record the dimension as Unknown instead.
- **FR-009**: System MUST distinguish "Unknown — no source addresses this" from "Unknown — the source
  could not be accessed" and report the two differently.
- **FR-010**: System MUST surface contradictory evidence on the same claim rather than selecting one
  source, and MUST label evidence originating from a framework's own publisher as vendor-sourced.
- **FR-011**: System MUST research frameworks independently of one another, so that a failure or
  timeout on one framework does not prevent assessments of the others from completing.

**Comparison and recommendation**

- **FR-012**: Researchers MUST be able to request a comparison of a chosen set of frameworks across a
  chosen set of dimensions and receive a matrix of rated, evidence-linked cells.
- **FR-013**: Researchers MUST be able to open any cell and see the evidence behind it.
- **FR-014**: System MUST exclude Unknown cells from any aggregate ranking or score, and MUST state how
  many cells were excluded.
- **FR-015**: Researchers MUST be able to describe a specific situation with hard constraints and
  receive a ranked shortlist that names the disqualifying evidence for each excluded candidate.
- **FR-016**: System MUST report a tie, and what evidence would break it, when the available evidence
  does not separate top candidates.

**Continuous operation**

- **FR-017**: System MUST re-examine every tracked framework's sources on a recurring schedule without
  a researcher initiating the run.
- **FR-018**: System MUST detect material changes in sources and re-research only the assessments those
  changes affect.
- **FR-019**: System MUST retain assessment history so that any superseded rating, its evidence, and the
  change that superseded it remain inspectable.
- **FR-020**: System MUST mark an assessment as stale once its evidence has not been re-verified within
  the configured freshness window, and MUST show that marking wherever the assessment appears.
- **FR-021**: System MUST survive restarts and interruptions without losing in-progress research or
  duplicating completed work.
- **FR-022**: Researchers MUST be able to observe in-progress research — which framework is being
  studied, on which dimension, and what has been produced so far.
- **FR-023**: System MUST produce a periodic digest covering pending candidate proposals, changed
  assessments, stale or unverifiable frameworks, and unresolved questions, reporting explicitly when
  nothing has changed.

**Integrity and governance**

- **FR-024**: System MUST apply the same rubric, the same evidence standard, and the same discovery
  process to every framework, including any framework related to the system's own implementation, and
  MUST disclose that relationship wherever such a framework is rated.
- **FR-025**: System MUST honor source access policies — terms of use, robots directives, rate limits —
  and MUST record any source excluded on those grounds as excluded-by-policy in coverage reporting.
- **FR-026**: System MUST record, for every comparison it produces, the rubric version and the evidence
  set used, so the comparison can be reproduced later without re-retrieving sources.
- **FR-027**: Researchers MUST be able to correct or override an assessment, with the override, its
  author, and its justification recorded and visibly distinguished from system-produced assessments.

**Resolved decisions**

- **FR-028**: The evaluation rubric MUST carry general engineering dimensions in version 1.
  Regulated-industry dimensions — auditability of agent decisions, data residency, validation evidence,
  on-premises deployability — are added as a later rubric version. Because the rubric is versioned data
  (FR-005), this is a content change rather than a structural one.
- **FR-029**: Researchers MUST reach the system through a browsable web console rendered as HTML and
  CSS with no client-side scripting, served by the system itself.
- **FR-030**: The corpus MUST be drawn from public sources only. Every evidence item MUST nonetheless
  carry a classification, fixed at public in this release, so that widening the corpus later is a
  change to what is permitted rather than a change to what is recorded.

### Key Entities

- **Framework**: A candidate under evaluation. Identity, aliases, publisher, lifecycle state
  (proposed / tracked / rejected / archived), and the reason for its current state.
- **Source**: A retrievable location of information about a framework — documentation site, release
  notes, repository, article. Carries an access policy and a last-retrieved timestamp.
- **Evidence**: A quoted passage drawn from a Source at a point in time, with publication and retrieval
  dates and a vendor-sourced flag. The atomic unit that justifies a rating.
- **Dimension**: One criterion in the rubric — for example durable execution, multi-agent coordination,
  observability, deployment model, licensing, maturity. Has a definition and a grading scale.
- **Rubric**: The versioned set of Dimensions applied uniformly to all Frameworks.
- **Assessment**: One Framework × one Dimension → a graded value plus its Evidence, a freshness state,
  and a link to the assessment it supersedes.
- **Research Task**: A unit of investigative work — research this framework on this dimension, verify
  this source, discover candidates for this topic — with a status, a result, and a durable identity
  that outlives the process that runs it.
- **Candidate Proposal**: A discovered Framework awaiting a researcher's accept or reject decision,
  with rationale, supporting source, and time pending.
- **Comparison**: A produced matrix over a set of Frameworks and Dimensions, pinned to a Rubric version
  and an Evidence set so it is reproducible.
- **Change Record**: A material source change, the Assessments it superseded, and the before and after
  values.
- **Digest**: A periodic report over Change Records, Candidate Proposals, and staleness since the prior
  digest.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A researcher obtains a complete, cited comparison of at least eight frameworks across at
  least ten dimensions within 30 minutes of asking, against a manual baseline of several days.
- **SC-002**: 100% of graded cells carry at least one evidence item with a retrievable source location
  and a retrieval date; zero graded cells exist without evidence.
- **SC-003**: Against a human-curated reference list of in-scope frameworks for a given topic, the
  system's discovery proposes at least 90% of that list within one monitoring cycle, starting from a
  watchlist seeded with a single framework.
- **SC-004**: For the originating scenario — a researcher investigating DeepAgents — the system
  surfaces Akka Autonomous Agents as an in-scope candidate without the researcher naming it.
- **SC-005**: A material change published in a tracked framework's sources is reflected in the affected
  assessments within 24 hours of publication.
- **SC-006**: An independent reviewer sampling 20 graded cells agrees with the rating, given only the
  cited evidence, in at least 90% of cases.
- **SC-007**: No framework is rated more favourably than its evidence supports as measured by SC-006
  applied separately to the framework related to the system's own implementation; agreement rate for
  that framework is within 5 percentage points of the overall rate.
- **SC-008**: Any comparison produced in the past can be regenerated from stored evidence with identical
  cell values, without re-retrieving any source.
- **SC-009**: The system runs unattended for 30 days, surviving restarts, with no lost in-progress
  research and no duplicated completed research.
- **SC-010**: Where the evidence is absent, the system says so: at least 95% of dimensions that a manual
  reviewer judges unaddressed by available sources are reported as Unknown rather than rated.
- **SC-011**: Researcher time spent on framework comparison drops by at least 80% relative to the manual
  baseline, measured over three comparison cycles.

## Assumptions

Recorded defaults where the description did not specify. Each can be revised without restructuring the
feature.

- **A-001**: The primary user is a technology researcher or architect evaluating frameworks for adoption.
  A small team shares one corpus and one watchlist; per-user private watchlists are out of scope.
- **A-002**: The subject domain is agentic-AI and multi-agent orchestration frameworks. The rubric and
  discovery are scoped to that domain, though nothing in the design is specific to it.
- **A-003**: Evidence is drawn from public documentation, release notes, repositories, and technical
  articles. Pending FR-030, no internal or confidential material is in scope.
- **A-004**: Grading uses a small ordinal scale plus an explicit Unknown, not a numeric score, because
  the evidence supports ordinal judgements and not precision.
- **A-005**: The freshness window defaults to 30 days: an assessment not re-verified within 30 days is
  shown as stale. Discovery runs at least weekly; source monitoring at least daily.
- **A-006**: Candidate approval is human-gated by default (FR-003) because an unattended watchlist that
  grows on its own would reintroduce the trust problem this feature exists to solve.
- **A-007**: The system reads sources; it does not install, execute, or benchmark frameworks. All
  ratings are documentary. Empirical benchmarking is a separate, larger feature.
- **A-008**: Rubric authorship is a researcher activity. The system applies the rubric uniformly and
  versions it; it does not invent dimensions without a researcher accepting them.
- **A-009**: Retention is indefinite for assessments, evidence, and change history, since reproducibility
  (SC-008) requires it. Raw retrieved source copies are retained only as the quoted passages needed to
  justify ratings.
- **A-010**: Model-produced text is treated as an untrusted proposal that must be grounded in a stored
  evidence item before it becomes an assessment. This is what makes FR-008 enforceable rather than
  aspirational.

## Out of Scope

- Executing, installing, or performance-benchmarking any framework (see A-007).
- Producing procurement, licensing, or legal advice from the licensing dimension.
- Automatically publishing findings outside the researcher's organization.
- Comparing frameworks outside the agentic-AI domain.
- Replacing the researcher's judgement: the system produces evidence and a shortlist; the adoption
  decision remains human.
