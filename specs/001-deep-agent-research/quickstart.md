# Quickstart: Continuous Deep-Agent Framework Research

**Feature**: `001-deep-agent-research` | **Date**: 2026-08-17

How to run the service locally and walk the originating scenario end to end.

---

## Prerequisites

Verified present on this machine during `/akka:setup`:

- Java 25 (Temurin), Maven 3.9.13, Akka CLI 3.0.70
- Akka download token configured in `~/.m2/settings.xml`

Still required:

- **A model provider API key** in the environment. Currently `GOOGLE_AI_GEMINI_API_KEY` is set and
  `ANTHROPIC_API_KEY` is not. The provider choice is made in `/akka:tasks`; see research R-010.
- **An MCP server providing web fetch and search** (research R-005). The agents need
  `fetch(url) -> text` and `search(query) -> urls`. Without it, discovery and assessment cannot run,
  though the console, entities, and views all work against seeded data.
- **Docker** only for `/akka:deploy`. Installed here but the daemon is not running; local development
  does not need it.

---

## Run it

The service listens on **port 9009** (`src/main/resources/application.conf`), the slot assigned in the
multi-service port registry.

Use the Akka MCP tools rather than raw Maven, per the project's build guidance:

1. `akka_local_status` — **always check first.** If it reports `started`, do **not** call
   `akka_local_start`; the runtime is a single shared daemon and restarting it kills every other
   service running under it.
2. `akka_local_run_service` with this directory to add the service to the running runtime.
3. Open <http://localhost:9009/>.

To stop only this service, use `akka_local_stop_service` with this directory — never `akka_local_stop`.

---

## The walkthrough that proves the feature

This reproduces the situation the feature exists to fix: a researcher looking at DeepAgents who never
learns that Akka Autonomous Agents exists.

### 1. Seed the watchlist with the blind spot intact

Seed exactly one framework — DeepAgents — through the accept path. This is deliberately the wrong
starting point; it is the state Vijay was actually in.

Visit <http://localhost:9009/> and confirm one tracked framework with every dimension `Unknown`.

### 2. Research it

`POST /framework/deepagents/research`, or click **Research** on the framework page.

Watch <http://localhost:9009/activity>, which refreshes itself every ten seconds without JavaScript.
`FrameworkResearcher` fans out one `ASSESS_DIMENSION` task per rubric dimension, up to four analysts
in parallel.

**What to check when it settles**: open any graded cell. It must show a quoted passage, a source URL,
and a retrieval date. If a cell is graded and shows no evidence, the central invariant (R-004) has
been broken and that is a bug, not a display problem.

### 3. Run discovery — the actual test

`POST /discovery/run` with topic `agentic frameworks`.

`CandidateScout` searches for in-scope frameworks absent from the watchlist. When it completes,
<http://localhost:9009/candidates> should list proposals — **and Akka Autonomous Agents must be among
them**, with a rationale and a source link, without anyone having typed its name.

That is SC-004, and it is the acceptance test for the whole feature. If discovery returns proposals
but misses Akka, the scout's search strategy is wrong even though the machinery works.

### 4. Accept and compare

Accept two or three proposals. Each triggers its own research task, running independently — one
framework failing does not stall the others (FR-011).

Then <http://localhost:9009/compare>. You get the matrix Vijay was building by hand, with every cell
traceable to a source, and a coverage line stating how many candidates were considered and when
discovery last ran.

### 5. Confirm the system reports its own limits

The two behaviours that separate this from a plausible-looking summary generator:

- **Unknown appears and is common.** Dimensions no source addresses read `Unknown — no source found`,
  and are excluded from any summary with the excluded count stated. A matrix with no Unknown cells
  after a first run is a warning sign, not a success.
- **Access failures read differently from silence.** A source that could not be fetched produces
  `Unknown — source unreachable`, which is a fixable retrieval problem, not a gap in the ecosystem's
  documentation.

### 6. Watch it stay current

The monitoring cycle runs daily and discovery weekly by default. To exercise it in a test, shorten the
cadence in configuration, point a framework at a source you control, and change that source so a
capability claim flips. The next cycle should re-research only the affected dimensions, record before
and after values, and surface the change in `/digest`.

---

## What good looks like

| Check | Expected |
|-------|----------|
| Graded cells without evidence | Zero, always (SC-002) |
| Discovery from a one-framework watchlist | Proposes Akka Autonomous Agents unprompted (SC-004) |
| Comparison of 8 frameworks × 10 dimensions | Complete within 30 minutes (SC-001) |
| Regenerating an old comparison | Identical cell values, no source re-fetched (SC-008) |
| Restarting the service mid-research | Work resumes; nothing lost, nothing repeated (SC-009, FR-021) |
| Any page's HTML source | Contains no `<script>` tag at all |

---

## Tests

`akka_maven_test` for unit and integration tests; `akka_maven_verify` for the full build.

Agents are tested with `TestModelProvider` registered per agent class
(`akka-context/sdk/autonomous-agents/testing.html.md`), so agent behaviour — including delegation and
task completion — is tested without calling a real model, deterministically and at no cost.

The invariant in R-004 is a pure function and is unit-tested directly: a fabricated quote against a
real snapshot must be rejected. That test is the feature's load-bearing test, and it needs neither a
model nor a running service.
