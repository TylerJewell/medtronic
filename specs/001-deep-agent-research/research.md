# Phase 0 Research: Continuous Deep-Agent Framework Research

**Feature**: `001-deep-agent-research` | **Date**: 2026-08-17

Every decision below is grounded in `akka-context/`, the local copy of the Akka documentation, cited
by file. Nothing here was recalled from memory.

---

## R-001: "Pure HTML/CSS hosted in Akka's static resource serving" — what is actually buildable

**Decision**: Pages are **server-rendered HTML returned from HTTP endpoint methods**; the stylesheet
and other fixed assets are served from `src/main/resources/static-resources`. Zero JavaScript, zero
front-end build step.

**Rationale**: The request contains a constraint that cannot be met as literally stated, and the
difference matters, so it is recorded rather than quietly reinterpreted.

`static-resources` is read **from the service classpath** — `akka-context/sdk/web-applications.html.md:148`
— and the files "are part of the service artifact, so a change to the user interface requires
deploying the service" (`:150`). The service therefore cannot write a page there at runtime. A
comparison matrix built from live assessments is, by definition, runtime content. Serving the console
purely as pre-packaged static files is not possible for anything that displays research results.

What *is* supported is generating HTML in an endpoint: `HttpResponses.of(StatusCodes.OK,
ContentTypes.TEXT_HTML_UTF8, html.getBytes(UTF_8))` — `akka-context/sdk/web-applications.html.md:86-105`
— which "suits pages whose content depends on the request or on current service state" (`:105`). That
is exactly this console.

The user's actual intent — no JavaScript, no SPA framework, no npm build, delivered by the Akka
service itself — is fully satisfied. What arrives at the browser is plain HTML and one CSS file. The
split is:

| Surface | Mechanism | Source |
|---------|-----------|--------|
| `/assets/**` — stylesheet, favicon | `HttpResponses.staticResource(request, "/assets/")` | `web-applications.html.md:44-56` |
| Every data page | `HttpResponses.of(OK, TEXT_HTML_UTF8, …)` | `web-applications.html.md:86-105` |

**Consequences accepted**:

- **Interactivity is hyperlinks and form posts.** Cell drill-down (FR-013) is a link to a per-cell
  page. Accept/reject of a candidate (FR-003) is `<form method="post">` followed by a redirect. No
  JavaScript is required for either.
- **Live progress (FR-022) uses `<meta http-equiv="refresh" content="10">`**, not SSE or WebSockets.
  The SDK offers both (`web-applications.html.md:107-115`) but both need client-side JavaScript.
  A meta-refresh is pure HTML and adequate for watching research advance.
- **No `ETag`/`Cache-Control`, no 304 responses** (`web-applications.html.md:147`). Irrelevant at the
  scale of an internal research console.
- The endpoint serving pages needs an ACL admitting internet traffic, which is not the default
  (`web-applications.html.md:133`).

**Alternatives considered**:

- *Pre-generate HTML files into `static-resources` on each research cycle.* Rejected: impossible, as
  above — the classpath is fixed at build time.
- *Write generated HTML to an object store and serve from there.* Rejected: introduces external
  storage for no benefit, and violates constitution I and IV.
- *SPA calling a JSON API.* Rejected: explicitly excluded by the user.
- *A server-side template library (Thymeleaf, Freemarker).* Rejected: an external dependency where
  Java text blocks plus a ~40-line escaping helper suffice (constitution I and IV). Note the docs
  permit it — "A template library can be used here" (`web-applications.html.md:103`) — so this is a
  simplicity choice, not a limitation.

---

## R-002: Which components carry the research work

**Decision**: Autonomous Agents for the investigative work, a Workflow for the monitoring cycle, a
TimedAction for the schedule, Event Sourced Entities for durable record, Views for the pages.

**Rationale**: `akka-context/sdk/autonomous-agents.html.md:65` draws the line precisely: prefer a
Workflow when "the *sequence of steps* is fixed and the model is consulted at most once inside each
step"; prefer an Autonomous Agent when "the *sequence itself* is a model judgment."

Applying that test to each piece of work:

| Work | Sequence known in advance? | Component |
|------|---------------------------|-----------|
| Research one framework on one dimension — which page to read, whether the answer is there, whether to look further | No. Each read determines the next. | **Autonomous Agent** |
| Discover frameworks not on the watchlist | No. Open-ended search. | **Autonomous Agent** |
| Daily monitoring cycle: list tracked → re-fetch sources → diff → enqueue re-research | Yes. Fixed, every cycle. | **Workflow** |
| Build a comparison matrix from stored assessments | Yes, and no model needed at all. | **View + endpoint** |
| Map a stated situation to dimension weights and hard constraints | One judgement, one round-trip. | **request-based Agent** |
| Apply those constraints to eliminate and rank candidates | Deterministic. | **Plain domain code** |

The last two rows are the important split. Deciding *what matters* for a situation is model work;
*applying* it is arithmetic. Keeping them apart makes the ranking auditable (FR-015, FR-016) and
testable without a model.

**Alternatives considered**:

- *One large agent with all tools.* Rejected on the documentation's own grounds: "A single agent
  loaded with too many concerns, competing objectives, and unrelated information loses clarity"
  (`autonomous-agents.html.md:20`).
- *An agent to compose the comparison matrix.* Rejected. It is a projection over stored data. Using a
  model would insert an unaudited, non-reproducible step into the one artifact SC-008 requires to be
  reproducible.
- *A Workflow for per-framework research.* Rejected: the investigation order is not fixed, which is
  the documented criterion against Workflows here.

---

## R-003: Agent decomposition and coordination pattern

**Decision**: **Delegative (fan-out/fan-in)** — `autonomous-agents/coordination.html.md:67-82` — with
three Autonomous Agents and one request-based Agent.

| Agent | Kind | Accepts | Coordination |
|-------|------|---------|--------------|
| `FrameworkResearcher` | Autonomous | `RESEARCH_FRAMEWORK` | `Delegation.to(DimensionAnalyst.class).maxParallelWorkers(4)` |
| `DimensionAnalyst` | Autonomous | `ASSESS_DIMENSION` | none — leaf worker |
| `CandidateScout` | Autonomous | `DISCOVER_CANDIDATES` | none |
| `SituationInterpreter` | request-based | — | — |

**Rationale**: The docs warn that the intuitive split — one agent plans, another implements, a third
reviews — "often means each agent needs most of the same context, making the separation artificial"
(`coordination.html.md:168`). Effective boundaries "follow context rather than problem structure."

The natural context boundary here is **one framework × one dimension**. A `DimensionAnalyst` studying
"does LangGraph survive process restarts" needs the LangGraph persistence documentation and nothing
else — not the other nine dimensions, not the other seven frameworks. That is the narrowest context
that still contains a complete question, and it is exactly the unit that FR-006 records. The agent
boundary and the data model agree, which is the sign the decomposition is right.

Delegation is the correct capability because context is **partitioned**: "Each worker sees only its
slice… The coordinator receives the typed task result back, nothing else" (`coordination.html.md:77,132`).
Analysts must not see each other's conclusions — FR-010 requires contradictions to be *surfaced*, and
they cannot be surfaced if one analyst anchors on another's finding. The docs name this directly under
Independence: "When agents see each other's work, they converge, anchoring on early ideas"
(`coordination.html.md:148`).

Parallelism follows for free and is what makes SC-001 (eight frameworks × ten dimensions inside 30
minutes) achievable — 80 independent assessments, four at a time per framework.

**Why multi-agent is justified here** despite constitution IV: `coordination.html.md:161` lists
"Explainability and auditability are requirements" as a reason to use multiple agents. FR-024 (uniform
treatment with disclosure) and FR-026 (reproducibility) make auditability a hard requirement of this
feature, not a nicety.

**Alternatives considered**:

- *Team leadership (collaborative).* Rejected. Shared backlog and peer messaging invite exactly the
  groupthink FR-010 exists to prevent.
- *Handoff.* Rejected. Nothing here transfers ownership; the coordinator needs results back.
- *Per-framework agent only, no per-dimension worker.* Rejected: one agent holding ten dimensions of
  context for one framework is the diluted-context case the docs argue against, and it serialises what
  is naturally parallel.

---

## R-004: Making "no rating without evidence" enforceable rather than aspirational

**Decision**: FR-008 is enforced by a **domain invariant in the `Assessment` entity**, not by a prompt
and not by a model-based reviewer. A graded assessment is rejected unless every referenced evidence
item resolves to a stored `SourceSnapshot` **and its quoted passage is a verbatim substring of that
snapshot's retrieved text**.

**Rationale**: This is the decision the whole feature's credibility rests on. Spec A-010 states that
model output is an untrusted proposal until grounded. A prompt instructing the model to cite sources
is not a control — it fails silently and exactly when it matters, since a fabricated capability claim
arrives with a plausible fabricated citation attached.

A substring check over text the system itself retrieved and stored cannot be satisfied by a model that
invented the quote. It is deterministic, fast, unit-testable without a model, and it makes SC-002
("zero graded cells without evidence") a structural property rather than an observed statistic.

The check lives in the domain layer as a pure function over `(quote, snapshotText)`, with no Akka
types, satisfying constitution II domain independence.

**Consequence**: `DimensionAnalyst` cannot write assessments directly. It calls a `recordAssessment`
`@FunctionTool` which attempts the write and returns the rejection reason to the model on failure. The
model then either finds a real passage or concludes Unknown. The failure path is a normal part of the
loop, not an error.

**Alternatives considered**:

- *A verifier agent that reads the assessment and judges whether the evidence supports it.* Rejected
  as the primary control: it replaces one unverifiable model judgement with another, at double the
  cost. It remains viable as a *later* quality layer for SC-006 (does the evidence support the
  *grade*, a genuinely semantic question) — but grounding must come first and must be deterministic.
- *Structured output schema requiring an evidence field.* Rejected: guarantees the field is populated,
  not that its contents are real.

---

## R-005: Retrieval of external sources

**Decision**: Web retrieval and search reach the agents as **tools backed by an MCP endpoint**
registered on the agent definition, not as a hand-written HTTP client.

**Rationale**: Constitution I requires external dependencies to be justified. Reading the public web
is irreducibly external — the SDK has no crawler, and no amount of application code substitutes for
one. The Akka-native integration point is MCP, which agent definitions support alongside function
tools (`autonomous-agents/defining.html.md`, MCP endpoints section; `sdk/mcp-endpoints.html.md`).

Every retrieval stores a `SourceSnapshot` — URL, retrieved text, retrieval timestamp — **before** any
model reads it. This ordering is what makes R-004's verbatim check possible and what gives FR-026
reproducibility: the corpus is a first-class stored artifact, not a transient fetch.

**Access policy (FR-025)** is enforced in domain code before retrieval is attempted: robots directives
and a per-host rate limit. A refusal is recorded as `EXCLUDED_BY_POLICY`, which is a distinct state
from both "not found" and "unreachable" (FR-009).

**Open item**: the specific MCP server is a deployment choice, not an architectural one — the tool
contract is `fetch(url) -> text` and `search(query) -> urls`. Named in `/akka:tasks`.

---

## R-006: Scheduling the continuous loop

**Decision**: A `MonitoringScheduler` TimedAction re-arms a single timer on each firing
(`sdk/timed-actions.html.md:80,147`), starting a `MonitoringCycleWorkflow`. Workflow durability
(`sdk/workflows.html.md`) plus task durability (`autonomous-agents.html.md:18`) together satisfy
FR-021 and SC-009.

**Rationale**: The docs state tasks are "the durable record of the work: its status and typed result
are recovered after restarts" and that there is "no need to wrap the call in a Workflow for durability"
(`autonomous-agents.html.md:125`). So the Workflow here is not for durability — it is for the fixed
step order of the monitoring cycle. Restart safety comes from the components themselves.

Timer retries "continue indefinitely by default" (`timed-actions.html.md:209`), which is the desired
behaviour for a monitoring loop that must not stop.

**Cadence** (spec A-005): source monitoring daily, discovery weekly, digest weekly. Configuration
values, not code.

---

## R-007: Multi-region

**Decision**: Single region for this feature.

**Rationale**: "Autonomous Agents are not replicated to other regions… Multi-region replication of
Autonomous Agent state might be added later" (`autonomous-agents.html.md:149`). Tasks and entities do
replicate. Nothing in the spec asks for multi-region, and designing around a documented gap would be
speculative work (constitution IV).

---

## R-008: Untrusted content rendered into HTML

**Decision**: All interpolated values are HTML-escaped through a single helper; no exceptions, no
"this field is safe" carve-outs.

**Rationale**: This system's defining characteristic is that it renders **text fetched from arbitrary
websites** — evidence quotes, framework names, source titles — into pages an engineer reads. That is a
stored-XSS path from the open internet straight to the console. It is not a hypothetical: attacker
influence over the corpus is the normal operating condition, not an attack scenario.

Escaping at the single rendering chokepoint, with the raw-output path simply not existing in the
helper's API, is what keeps this correct as pages are added later. See also `sdk/sanitization.html.md`.

---

## R-009: Open spec questions

Two `[NEEDS CLARIFICATION]` markers from the spec were not answered. Both are resolved to working
defaults below. **Neither affects the architecture** — which is why planning proceeds rather than
blocking.

### FR-028 — rubric scope (regulated-industry dimensions?)

**Decision**: Ship the general engineering rubric as rubric version 1. Regulated-industry dimensions
(auditability of agent decisions, data residency, validation evidence, on-premises deployability) are
added as **rubric version 2 — a data change, not a code change**.

**Rationale**: `Rubric` is versioned data in the model (FR-005, FR-026). Adding dimensions is an entity
command. Spec edge case "the evaluation rubric changes after assessments exist" already specifies the
behaviour: existing assessments stay valid, new dimensions start Unknown and queue for research. The
question therefore costs nothing to defer, and answering it wrong costs nothing to correct.

**Alternatives considered**: hard-coding one rubric — rejected; it turns a config question into a
migration.

### FR-030 — corpus scope (public only, or internal Medtronic material?)

**Decision**: Public sources only, per spec assumption A-003.

**Rationale**: Internal material is not a bigger version of the same thing — it brings access control,
classification, and a rule that confidential evidence must never surface in a shareable comparison.
That is a distinct feature with its own security surface. Building the public path first is not a
shortcut; a mixed-classification corpus retrofitted onto a system with no classification concept is
the failure mode worth avoiding, so `Evidence` carries a `classification` field from day one, fixed at
`PUBLIC`. Widening later is then an enforcement change, not a schema migration.

**Alternatives considered**: building the classified path now — rejected, speculative (constitution IV)
and unrequested.

---

## R-010: Model provider

**Decision**: Configure per `akka-context/sdk/model-provider-details.html.md`; select the model per
agent definition (`autonomous-agents/defining.html.md`).

**Observation, requiring a decision at implementation time**: this machine currently has
`GOOGLE_AI_GEMINI_API_KEY` set and `ANTHROPIC_API_KEY` unset. Whichever provider is chosen, the key
name follows the project convention and is read from the environment, never committed.

**Model split** — `coordination.html.md:14` notes multi-agent systems permit per-agent model choice:
a cheaper model for `CandidateScout` (breadth-first search, shallow judgement) and a stronger one for
`DimensionAnalyst` (close reading, where a wrong grade is the expensive failure). Deferred to
`/akka:tasks`; the definitions accommodate it either way.

---

## Summary of resolved unknowns

| Unknown | Resolution |
|---------|-----------|
| "Pure HTML/CSS in static resources" | Server-rendered HTML + static CSS asset; no JS (R-001) |
| Which component runs research | Autonomous Agents; Workflow for the fixed cycle (R-002) |
| Agent decomposition | Delegative, boundary at framework × dimension (R-003) |
| Enforcing evidence-backed ratings | Deterministic verbatim check in domain invariant (R-004) |
| External retrieval | MCP-backed tools; snapshot before read (R-005) |
| Continuous operation | TimedAction re-arming a timer → Workflow (R-006) |
| Multi-region | Out of scope; documented SDK gap (R-007) |
| Untrusted content in pages | Single escaping chokepoint (R-008) |
| FR-028 rubric scope | Engineering rubric v1; regulated overlay is data (R-009) |
| FR-029 delivery surface | Answered by user: pure HTML/CSS console (R-001) |
| FR-030 corpus scope | Public only; `classification` field present from the start (R-009) |
| Model provider | Deferred to implementation; key from environment (R-010) |
