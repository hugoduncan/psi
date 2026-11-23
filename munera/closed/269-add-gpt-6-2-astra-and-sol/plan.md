# Implementation plan

## Approach and decisions

Implement the resolved design as additive catalog data and existing capability
composition. The design's provider-facts table is authoritative for values;
its prerequisite resolution authorizes both exact ids for OAuth/Codex. No
provider request mechanism, default, dependency or schema change is expected.
If production requests require one, revisit the design before proceeding.

## Ordered slices

1. **Planning prerequisite (this pass).** Review design completeness and inspect
   the catalog, routing, test and documentation boundaries. Create this plan
   and the checklist; check every acceptance criterion has an execution step.
2. **Catalog, routing and selection.** Review `spec/ai-abstract-model.allium`
   and connected `spec/openai-provider.allium` contracts; refine only affected
   rules if needed (catalog contents are excluded from the provider protocol).
   Add full-map assertions for both entries in `psi.ai.gpt-6-2-catalog-test` (keeping the existing registry test file
   below 800 lines),
   including independently pinned prices and effective capabilities. Add both
   maps to `components/ai/src/psi/ai/models.clj`, both native-capability keys,
   and both ids to `openai-oauth-codex-model-ids` in `model_registry.clj`.
   Cover API-key and OAuth resolution, leaving unsupported ids unchanged.
   Extend literal command and RPC picker coverage in `commands_test.clj` and
   `command_pickers_test.clj`; exercise existing profile model resolution for
   each id. Selection assertions prove acceptance/persistence, not transport.
   Update definitive model lists in README, `doc/{configuration,tui,cli,emacs-ui}.md`
   and the existing catalog/policy statement in `ramora/META.md`; add CHANGELOG
   Unreleased/Added. Disclose flat base-tier estimates, tier/retention variation,
   OAuth non-token billing, inherited API window and unknown Codex limits.
3. **Request and dispatch proof.** Test real Chat Completions/Codex builders for
   each id × off/high × text/tool/native structured mode. Assert omitted effort
   for off, explicit high, exact model id and transport-appropriate tool/schema
   fields; off does not mean model-internal reasoning is disabled. Use real
   catalog/registry/capability logic. Use the real OpenAI provider in `psi.turn-runtime.response-mode-test` for
   both ids, with Codex SSE response data supplied through nullable HTTP and
   a synthetic account-bearing token. Assert downstream assistant content and
   positive stop outcomes. Verify that changing the dispatched transport to
   Chat Completions fails the content assertion. Do not inject streaming
   behavior, use logic redefinitions, or broaden task 266. The older models
   retain their existing echo-provider coverage outside this repair scope.
4. **Live proof and final verification.** For each id run the source console
   (`clojure -M:run`) with `/model openai <id>`, `/thinking high`, a distinct
   prompt, then `/thinking off` and another distinct prompt. Back up and restore
   `.psi/project.local.edn`, including its original absence. Use normal OAuth
   discovery; never print credentials. Record date, runtime, auth kind,
   selected/returned id and non-empty replies/no surfaced errors for all four
   turns. If console output does not expose returned ids, use sanitized runtime
   response evidence; never infer a returned id from selection alone. Keep this
   opt-in evidence separate from deterministic tests. Run affected focused
   suites, lint/format and `bb test`; attribute any failure before calling it
   the task-260 baseline. Review artifact coherence and remaining checklist.

Each slice updates steps and appends only new handoff facts to implementation
notes, then commits explicit task-related paths. Reload changed Clojure namespaces
in the managed nREPL after code commits as required by project conventions.

## Verification and acceptance mapping

- AC1: full catalog map/capability tests, registry enumeration, command, picker
  and profile resolution (slice 2).
- AC2: API-key versus OAuth transport/capability assertions plus existing
  unsupported-model regression coverage (slice 2); downstream dispatch (slice 3).
- AC3: both request builders and real-provider/nullable-HTTP dispatch (slice 3).
- AC4: four real command-driven agent-session turns (slice 4).
- AC5: connected specification review, local changes where warranted, definitive
  documentation and changelog (slice 2), final coherence review (slice 4).
- AC6: Scry focused suites for changed areas, clean changed-file clj-kondo and
  formatting, full `bb test` with structured result inspection (slice 4).

## Risks and boundaries

- `922000` is API maximum input, not verified Codex capacity; preserve the
  explicit task-265 qualification, not an invented transport limit.
- Flat prices do not model long-context/retention tiers or subscription billing;
  task 264 remains separate. Pin the four design rates rather than sibling rates.
- Existing enumerated-id tests are manually maintained; add both ids at affected
  sites without undertaking task 261's derivation refactor.
- API-key live access is not established. Deterministic API-key request coverage
  is required; do not claim live API-key verification from OAuth successes.
- Credential expiry or backend rejection during live proof requires diagnosis;
  record a human blocker only when it cannot be resolved safely autonomously.

## Plan review

Reviewed in-process on 2026-11-22: the design gates are resolved, all six
acceptance criteria map to checklist work, and no new policy decision is needed.
The existing provider-seam test discriminates transport downstream of dispatch;
selection tests alone do not. No delegated/independent plan review is claimed.

## Current handoff

Slices 1–3 are implemented. The request matrix uses real auth-aware registry
resolution with nullable OAuth credentials and both production request builders;
no request mechanism change was necessary. Slice 4 is now complete as recorded in the final handoff below; deterministic
request/dispatch proof and live acceptance remain separately documented.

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

### Final handoff — 2026-11-22

Slice 4 is complete. Four repeated command-driven OAuth turns have exact returned
model/status evidence; see the final live acceptance table in design.md.
Explicit session-scoped nested EQL resolves capture inspection without code
changes. Coherence/default-preservation review passed. Focused Scry verification
again passes 20 tests/336 assertions and all task-changed Clojure files lint
clean. Full-suite failures are the already isolated pre-addition workflow
failures, not a green suite or task-260 attribution. No implementation follow-up
remains within task 269. Subsequent reviews and knowledge extraction are
complete; closed as completed on 2026-11-23 at the user's request.

### Test-review follow-up — 2026-11-22

The echo-pattern endorsement above is superseded for GPT-6.2 by real provider
logic over nullable HTTP response data. Both new ids now have downstream
content/positive-stop proof without a streaming stub. A temporary dispatched
`:api` mutation to Chat Completions failed both content assertions (empty
content); the mutation was removed. Focused Scry CLI: 21 tests/328 assertions
pass, exit 0, empty `.scry-results`; changed-file lint clean. No production
behavior, public docs, connected spec, or design change was required.
