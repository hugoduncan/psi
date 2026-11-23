# 269 — Add GPT-6.2 Astra and Sol

## Intent

Make GPT-6.2 Astra and GPT-6.2 Sol selectable built-in OpenAI models that
complete real psi agent-session turns, with evidenced metadata and explicit
auth-dependent transport policy. Add both models without replacing existing
Astra/Sol entries or changing configured defaults.

## Context and authorities

1. The built-in OpenAI catalog currently includes `gpt-6-astra` and
   `gpt-5.6-sol`, not the requested 6.2 models. These are distinct models,
   not aliases for the new entries.
2. Catalog metadata belongs to the AI component; runtime auth-dependent
   transport policy belongs to its model registry. Selection, dispatch and
   frontend adapters consume those shared contracts.
3. Procedure: `mementum/memories/add-built-in-model-procedure.md`.
   OAuth evidence rules: `mementum/memories/oauth-runtime-policy-evidence-source.md`.
   Precedents: closed tasks 246 and 259. Live session proof recipe:
   `mementum/memories/live-session-proof-piped-console.md`.
4. Existing related work remains separately owned: task 261 (derived OAuth
   test coverage), 263 (context-window semantics), 264 (tiered pricing),
   265 (transport-specific limits), and 266 (response-mode test seams).
   Task 260 records a known full-suite baseline failure.

### Provider facts verified 2026-11-22

Both official markdown model pages returned HTTP 200:

- https://developers.openai.com/api/docs/models/gpt-6.2-astra.md
- https://developers.openai.com/api/docs/models/gpt-6.2-sol.md

| Attribute | GPT-6.2 Astra | GPT-6.2 Sol |
|---|---|---|
| Model id | `gpt-6.2-astra` | `gpt-6.2-sol` |
| Maximum input tokens | 922,000 | 922,000 |
| Advertised total context | 1,050,000 | 1,050,000 |
| Maximum output tokens | 128,000 | 128,000 |
| Input / output modalities | text + images / text | text + images / text |
| Reasoning, streaming, function calling | supported | supported |
| Native structured output | supported | supported |
| Chat Completions / Responses | supported / supported | supported / supported |
| Input USD / 1M tokens | 8 | 2 |
| Output USD / 1M tokens | 40 | 10 |
| Cached input USD / 1M tokens | 0.4 | 0.1 |
| Cache write USD / 1M tokens | 10 | 2.5 |

Prices are Standard, short-context rates; cache writes use 30-minute retention.
Above 272K input tokens, input/cache rates double and output rates multiply by
1.5 for the whole request. Longer retention and processing tiers have different
rates. These are API prices, not evidence of OAuth subscription charges.

Both pages explicitly reject reasoning effort `none`. psi's current OpenAI
reasoning mapping omits effort for `:off`; omission is not explicit `none`.
Docs establish identity and API capabilities, **not** acceptance under a
ChatGPT OAuth account, Codex limits, or compatibility with psi's full request.

## Decisions and boundaries

### Project decisions retained

- One shared catalog and runtime transport resolver; no UI-specific entries,
  direct state access, aliases, silent fallbacks or model-id conditionals in
  provider request code.
- Prefer additive model data and existing capability composition. Preserve
  existing models, auth policy, defaults, workflow selections and overrides.
- Tests assert outputs/state using real logic and nullable infrastructure.
  Do not introduce new logic mocks or broaden task 266 into this task.

### Task-specific decisions

- Canonical provider is `openai`; ids and display names are the table values.
  Both entries use the existing Chat Completions catalog transport
  (`:openai-completions`, `https://api.openai.com/v1`).
- Catalog context is maximum **input** tokens, `922000`, not advertised total
  context or the `272000` price threshold; maximum output is `128000`.
  Text, image and reasoning support are true. Pin all four base-tier prices
  independently for each model. Do not copy sibling limits or prices.
- Advertise native Chat Completions structured output. An evidenced OAuth
  Codex route must use the existing Codex effective-capability contract,
  rather than retaining Chat Completions request shaping.
- OAuth policy must be decided separately for each id from the actual
  ChatGPT/Codex backend. An accepted sibling is only a control. A platform
  quota error is not evidence of Codex support or rejection.
- Preserve omit-on-`off` semantics; do not claim this disables model-internal
  reasoning. Verify omission and an explicit supported effort (`high`).
  If existing request shapes fail, refine this design before planning a
  mechanism change; do not silently substitute effort, model or transport.

Out of scope: Responses transport expansion, hosted tools, multi-agent beta,
new effort levels, pricing engines, catalog-wide limit normalization, automatic
model upgrades, and unrelated test refactors. Required user documentation must
disclose flat-rate estimates and unevidenced Codex limits without claiming
those separate defects are fixed.

## Acceptance criteria

1. Both ids resolve through built-in catalog/registry lookup and are selectable
   through `/model openai <id>` and existing picker/profile resolution. Tests
   pin each complete catalog attribute map and effective structured capability.
2. Auth-aware resolution has deterministic tests for each model's evidenced
   policy: API-key transport remains Chat Completions; OAuth uses Codex only
   with backend evidence. Explicit rejection is surfaced, never hidden by
   fallback. Existing model routing and selection behavior remain covered.
3. Request-boundary tests cover text generation, function/tool request support,
   structured response mode and effort omission versus `high` for both ids
   on supported transports. New tests use the established provider seam.
4. Before closure, each supported OAuth model completes two real agent-session
   turns through user commands and dispatch: select the id, `/thinking high`,
   prompt; then `/thinking off`, distinct prompt. Each returns non-empty text
   without a surfaced error. Record runtime surface, date, selected/returned
   id, auth kind and results, never credentials. Direct provider probes and
   catalog lookup alone do not satisfy this criterion. If OAuth is unsupported,
   resolve the intended support boundary with the user before planning.
5. Relevant connected Allium contracts, tests, code and definitive model lists
   agree. Review `spec/ai-abstract-model.allium` and its connected contracts;
   refine behavior locally where necessary, without creating an isolated spec.
   Review README and `doc/{configuration,tui,cli,emacs-ui}.md` model/transport
   claims. Add a user-facing CHANGELOG `[Unreleased]` entry at implementation,
   not at task creation. No new architectural intent is proposed.
6. Focused tests pass; changed Clojure files lint clean. Run `bb test` and
   distinguish any reproduced task-260 baseline failure from new regressions.
   Record opt-in live evidence separately from deterministic suite results.

## Evidence gates before planning

The historical gates below are resolved by the evidence and prerequisite
resolution recorded below. The implementation plan and checklist now record the execution sequence.

- Probe each exact id against the runtime-equivalent OAuth/Codex endpoint,
  with a known-good control, and record sanitized status/model evidence here.
- Verify actual request behavior for omitted effort and `high`; settle any
  incompatibility before declaring this a data-only addition.
- Record available Codex limit evidence separately from API limits. If absent,
  explicitly decide the inherited-limit qualification against task 265;
  do not label a successful short prompt as proof of a 922K Codex window.

Resolve these gates in this design before creating `plan.md` or `steps.md`.

### OAuth probe evidence — 2026-11-22

Direct streaming POSTs to `https://chatgpt.com/backend-api/codex/responses`
using the local OpenAI OAuth credential, account claim and `originator: psi`
completed successfully for both exact ids and the `gpt-5.6-sol` control.
For each id, both omitted reasoning effort and explicit `high` returned HTTP
200, `response.created` and `response.completed`, echoing the requested model
id with no response error. Credentials were neither printed nor persisted.

The minimal requests used text input, instructions and `store: false`.
This establishes exact-id acceptance and basic effort compatibility, not
full psi request compatibility, tool/structured-output support, real
agent-session acceptance criterion 4, or Codex context limits. The production request-shape check must precede planning; no Codex limit was established by
these short prompts.

### Runtime request-shape evidence — 2026-11-22

Twelve live OAuth/Codex requests used the production
`psi.ai.providers.openai/build-codex-request` function and
`psi.ai.structured-output/with-openai-codex-transport`, without mocks or
production edits: both exact requested ids and `gpt-5.6-sol` control ×
`:off`/`:high` × tool/native structured output. Each returned HTTP 200,
`response.completed`, the exact requested model id and no error event.
Tool requests returned a `report` function call with `{"ok":true}` arguments;
native structured requests returned `{"ok":true}` matching the supplied strict
object schema. Requests retained production verbosity, parallel-tool,
tool-choice and reasoning-summary shaping. Local OAuth credentials were used
only in memory, never printed or persisted in probe results.

This clears the tool/structured-output request-shape compatibility check for
these short requests. It does not prove a full agent-session turn, tool-result
round trip, API-key transport execution or Codex context limits. The subsequent prerequisite resolution below settles the inherited-limit
qualification against task 265 and the timing of full-session evidence. Acceptance criterion 4 remains
mandatory before closure.

### Prerequisite resolution — 2026-11-22

- Both exact ids use OAuth/Codex routing, based on the successful exact-id and
  production request-shape evidence above. API-key routing remains unchanged.
- Retain `922000` as the API-documented maximum input in each catalog entry.
  The existing Codex composition inherits that value unchanged. This is an
  explicit inherited limitation, **not a verified Codex input limit**: late
  compaction remains possible if Codex accepts less. Do not invent a smaller
  limit from sibling entries or run expensive near-window probes in this task.
  Task 265 owns transport-aware limits; user documentation must disclose this
  qualification alongside the flat-rate pricing limitation owned by task 264.
- Full agent-session proof belongs after catalog/routing implementation and
  before closure (acceptance criterion 4), not before planning. The earlier
  pre-planning full-session wording created a circular dependency: user
  selection requires the new built-in entries. A custom `models.edn` entry is
  not equivalent evidence because it receives the `:custom?` origin marker
  and does not receive built-in-only OAuth treatment. Do not bypass that
  boundary with credential headers or temporary production logic mocks.
- The exact-id, effort and production request-shape gates are satisfied;
  the inherited-limit qualification is now explicit. Design is ready for
  implementation under the reviewed plan/checklist. The catalog/routing/selection slice is implemented and deterministically
  verified. Request-boundary and downstream dispatch proof now pass deterministic tests.
  Next is live acceptance and full-suite verification; no real agent-session
  proof is claimed yet.

### Partial live verification — 2026-11-22

Four command-driven source-console turns returned distinct expected text for
both ids × high/off, with local configuration restored. Returned-id/auth capture
verification remains outstanding because the EQL capture query raised
StackOverflowError. Full `bb test` timed out without results; do not attribute
this to task 260. Focused catalog/request tests pass (174 assertions). Resume
capture diagnosis and full-suite verification before declaring acceptance.

### Completed full-suite attempt — 2026-11-22

`bb test` completed with exit 1 (20,435 passing assertions, 50 failures,
2 errors; 2,776 passing tests, 4 failing tests, 1 error). The reported failures
are in `workflow-implementation-routing-test` and
`workflow-task-lifecycle-implementation-gate-test`, not task 260's four named
review-prompt tests. Structured failure evidence identifies an unexpected
implementation prompt: the test matcher requires `for the task.` while the
current authored prompt says `for the task based on steps.md` (with Markdown
backticks). Do not classify this as the documented task-260 baseline or repair
unrelated workflow contracts within task 269. Focused catalog, request and
response-mode verification passed 20 tests/336 assertions (exit 0).
Live returned-id/auth evidence and final coherence review remain outstanding.

### Pre-addition baseline attribution — 2026-11-22

Ran the two failing workflow namespaces in an isolated detached worktree at
`b5bc7d8bf` (immediately before the catalog addition) and at `3c2f67a4a`.
Both focused Scry CLI runs exited 1: 110 passing assertions, 50 failures,
2 errors; 11 passing tests, 4 failing tests, 1 error. Parsed failure EDN maps
match exactly on `:var`, `:status` and `:assertion-summary` for all five vars.
The baseline also records the unexpected implementation prompt described above.
This establishes these workflow failures predate the model addition, separately
from task 260; it does not prove full-suite equivalence or attribute the earlier
transient background-jobs trace artifact. No unrelated workflow fix was made.
Live returned-id/auth evidence and final coherence review remain outstanding.

### Final live acceptance and coherence — 2026-11-22

Repeated all four turns in the source console (`clojure -M:run --nrepl
53969`), using `/model openai <id>` and `/thinking high` then `/thinking off`.
Normal local OpenAI OAuth discovery routed every turn to
`https://chatgpt.com/backend-api/codex/responses` (`:openai-codex-responses`).
Session `a5540ec0-5c0b-40ca-ae6f-6a6f78d36f95` retained all four completed
response captures:

| Selected and returned model | Effort | Reply | Turn id |
|---|---|---|---|
| `gpt-6.2-astra` | high | `ASTRA-HIGH-269` | `b6c838f3-af3c-4221-bf44-f7ff04dc6cb3` |
| `gpt-6.2-astra` | off | `ASTRA-OFF-269` | `aa94b847-4241-4eae-9361-7b2e9274d81b` |
| `gpt-6.2-sol` | high | `SOL-HIGH-269` | `54876f35-0b14-4426-a044-c21a33e3519a` |
| `gpt-6.2-sol` | off | `SOL-OFF-269` | `acb5c249-d9ca-4ed2-a3a1-c0d2ad8bdcc5` |

Each `response.completed` capture echoed the exact requested model, status
`completed`, and nil response error; the console surfaced no turn errors.
Original local configuration was restored byte-for-byte. No credentials were
printed or recorded. Querying the actual app-runtime context with an explicit
`:psi.agent-session/session-id` and nested reply fields recovered evidence
without a runtime change; the earlier unscoped query failure is not a blocker.

Final review confirms additive catalog/native-capability/OAuth membership only;
existing entries, defaults, profiles and request mechanisms are unchanged.
Connected AI/OpenAI contracts already describe these behaviors (the provider
spec excludes catalog values). README, the four definitive guides, ramora and
CHANGELOG agree. API-key live execution, Codex capacity and tier-aware pricing
are not claimed. Final focused Scry verification: 20 tests/336 assertions pass,
exit 0, empty `.scry-results`; all task-changed Clojure files lint with zero
errors/warnings. The completed full-suite attempt and isolated pre-addition
workflow-failure attribution above remain applicable; no green full suite is
claimed. Implementation acceptance and subsequent reviews are complete. Closed as
completed on 2026-11-23 at the user's request; see implementation.md for final
review and closure evidence.
