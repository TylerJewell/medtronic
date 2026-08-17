# Framework Research

Name a problem space. The service finds the frameworks in it, reads their documentation, and gives you a comparison where every rating is traceable to a quoted passage.

Built with **Akka Specify**.

![The research console](docs/images/console.png)

---

## Where it came from

The application — specification, plan, task breakdown, implementation, tests, and documentation — was generated from this prompt:

> Vijay at Medtronic was doing research on DeepAgents (he should have been looking at Akka's AutonomousAgent that is at doc.akka.io). He was doing research on comparing different frameworks. It was tedious, and he shouldn't have to do that work on his own. Design an Akka-based agentic workflow and continuously running system for his deep agent research.

The tedium was the smaller half of the problem. The larger half is that the comparison silently omitted a framework Vijay never found — a hand-built candidate list is bounded by what one person already knows, and nothing in manual research reports its own blind spots.

---

## What it does

From the specification:

- **Every rating is evidence-backed, or it is not a rating.** A grade is refused unless its quoted passage appears in source text the service retrieved and stored itself. This is a check in the domain, not an instruction in a prompt — a model that invents a capability also invents a citation for it, so the only durable defence is one that never consults the model.
- **It finds what you didn't know to look for.** Discovery searches for frameworks absent from the watchlist and proposes each one with a rationale and a source that resolves. Seeded with DeepAgents alone, it should surface Akka Autonomous Agents without anyone naming it.
- **Unknown is a real answer.** A dimension no source addresses reads *"Unknown — no source found"* and is excluded from any summary, with the excluded count stated. A source that could not be read is reported differently, because that is a fixable retrieval problem rather than a gap in what the ecosystem has published.
- **It discloses its own conflict of interest.** The system is built on one of the frameworks it rates. That framework is judged on the same rubric, held to the same evidence standard, and carries a disclosure wherever it appears.

Generated documentation lives at [`docs/index.html`](docs/index.html) — open it in a browser for the entity diagram, the interaction path, and the component reference.

---

## Running it — the short path

You do not need Java, Maven, or the Akka CLI installed. Akka Specify installs them for you.

**1. Install Akka Specify** in Claude Code:

```
/plugin marketplace add akka/ai-marketplace
/plugin install akka@akka-ai-marketplace
```

Restart Claude Code when it asks.

**2. Give it this prompt:**

> Clone https://github.com/TylerJewell/medtronic into a new directory and open it.
> Then run /akka:setup to install everything this project needs, and /akka:build to
> compile it, run the tests, and start it locally.

**3. Open the console** at http://localhost:9009 and sign in with the credentials you set below.

Akka Specify installs the toolchain, provisions the Akka download token, builds the project, runs the tests, and starts the service. Set a console password first, or every request is refused — see [Console access](#console-access).

---

## Running it — the developer path

### Requirements

- Java 21 or newer
- Maven 3.9 or newer
- An Akka download token — run `akka code token` once
- A key for one of the [supported model providers](#model-providers)

### 1. Set the console password

The console has no default password. With none set it refuses every request, so a deployment that forgets to configure one is unreachable rather than open.

```bash
read -rs RESEARCH_CONSOLE_PASSWORD && export RESEARCH_CONSOLE_PASSWORD
```

The username defaults to `researcher`; override it with `RESEARCH_CONSOLE_USERNAME`.

### 2. Set the model key

```bash
read -rs GOOGLE_AI_GEMINI_API_KEY && export GOOGLE_AI_GEMINI_API_KEY
```

See [Model providers](#model-providers) for the other options.

### 3. Start the service

```bash
mvn compile
akka local run
```

The service starts on **port 9009**.

### 4. Open the console

```
http://localhost:9009
```

The watchlist starts empty. Go to **Candidates**, enter a problem space — `agentic frameworks` — and run discovery. Accept the proposals worth tracking; each one is then researched across the rubric. **Comparison** shows the matrix, and every graded cell links to the passage behind it.

### 5. Read the rubric

**Rubric** lists the ten criteria every framework is judged on, and what each one asks. They are versioned data, not code: adding a criterion — regulated-industry concerns such as auditability of agent decisions or data residency — is a change to `RubricSeed`, and existing assessments stay valid while the new dimension starts as unknown.

---

## Console access

Every route requires HTTP Basic credentials. Basic rather than a token because the console has no client-side scripting: a browser will send Basic credentials on ordinary navigation, whereas a bearer token needs JavaScript to attach.

| Variable | Default | Notes |
|---|---|---|
| `RESEARCH_CONSOLE_PASSWORD` | none | With none set, every request returns 503 |
| `RESEARCH_CONSOLE_USERNAME` | `researcher` | |

The console starts model work and remembers declined candidates, so neither belongs on an unauthenticated route. Put TLS in front of it before exposing it beyond localhost — Basic credentials travel in clear over plain HTTP.

---

## Model providers

The three agents run on whichever provider you configure. Nothing in the code is tied to one.

> **Not yet wired.** No provider is selected in `application.conf` and no `MODEL_PROVIDER` switch exists in this project. The console, the entities, and the views all work against stored data without a model, but discovery and assessment need one. Pick a provider in `src/main/resources/application.conf` per the [Akka model provider reference](https://doc.akka.io/sdk/model-provider-details.html), then set the matching key below.

| Provider | Variables to set | Default model |
|---|---|---|
| `googleai-gemini` | `GOOGLE_AI_GEMINI_API_KEY` | `gemini-2.5-flash` |
| `anthropic` | `ANTHROPIC_API_KEY` | `claude-sonnet-5` |
| `openai` | `OPENAI_API_KEY` | `gpt-4o-mini` |
| `mistral-ai` | `MISTRAL_AI_API_KEY`, `MODEL_NAME` | none — set `MODEL_NAME` |
| `vertex-ai` | `VERTEX_AI_API_KEY`, `VERTEX_AI_PROJECT_ID`, `VERTEX_AI_LOCATION`, `MODEL_NAME` | none — set `MODEL_NAME` |
| `azure-openai` | `AZURE_OPENAI_API_KEY`, `AZURE_OPENAI_ENDPOINT`, `AZURE_OPENAI_DEPLOYMENT` | set by deployment |
| `bedrock` | `AWS_REGION`, `BEDROCK_MODEL_ID`, plus your usual AWS credentials | set by `BEDROCK_MODEL_ID` |
| `hugging-face` | `HUGGING_FACE_ACCESS_TOKEN`, `HUGGING_FACE_MODEL_ID` | set by `HUGGING_FACE_MODEL_ID` |

Local providers — `ollama` and `local-ai` — need no key, only a reachable address.

Different agents can reasonably use different models: `CandidateScout` searches broadly and shallowly, while `DimensionAnalyst` reads closely and is where a wrong grade is expensive.

---

## Running the tests

```bash
mvn verify
```

76 tests. The load-bearing ones are in `EvidenceGroundingTest` and `AssessmentEntityTest`: they drive the adversarial cases — a fabricated but plausible quote, a paraphrase of something the source does say, a citation to a snapshot that was never retrieved, and a grade resting only on the vendor's own documentation while independent sources exist. Each must be refused.

`ConsolePagesTest` asserts that no page contains a `<script>` tag and that text drawn from the open web renders escaped. The console renders attacker-influenced content by design, so both are contract tests rather than conventions.

---

## Deploying

```bash
akka auth login

# Store the secrets. Substitute the variable your provider uses.
akka secret create generic model-api --literal key=$GOOGLE_AI_GEMINI_API_KEY
akka secret create generic console --literal password=$RESEARCH_CONSOLE_PASSWORD

# Builds the container image; note the image name and tag it prints
mvn clean install -DskipTests

akka service deploy framework-research medtronic:<tag-from-the-install-output> --push \
  --secret-env GOOGLE_AI_GEMINI_API_KEY=model-api/key \
  --secret-env RESEARCH_CONSOLE_PASSWORD=console/password

akka service list
```

---

## What is not built yet

Stated plainly, because the feature is named for continuous operation and that half is unfinished:

- **Nothing re-runs research on a schedule.** The monitoring workflow and its timer are not implemented, so no source change is detected. Research runs when a person triggers it.
- **No recommendations and no digest.** Ranking a shortlist for a stated situation, and the periodic report of what changed, are specified but unbuilt.
- **Comparisons are not pinned.** Assessments carry a rubric version, but a regenerated comparison reflects current ratings rather than historical ones.
- **The agents have no tests.** `TestModelProvider` is unused, so all three agents are unverified. This is the largest gap.

Full status is in [`specs/001-deep-agent-research/tasks.md`](specs/001-deep-agent-research/tasks.md) — 52 of 71 tasks done.

---

*Built with Akka Specify on the Akka SDK 3.6.3.*
