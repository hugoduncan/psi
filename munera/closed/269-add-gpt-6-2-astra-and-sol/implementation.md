# Implementation notes

- 2026-11-22 — no architectural review feedback (design reviewed against AGENTS.md, ramora/META.md and doc/architecture.md; scope unchanged).
- 2026-11-22 — no new ambiguity review feedback; existing pre-planning evidence gates remain unresolved.
- 2026-11-22 — no new inconsistency review feedback; scope unchanged and existing pre-planning evidence gates remain unresolved.
- 2026-11-22 — Review handoff: `spec/openai-provider.allium` is the connected transport/reasoning contract. `components/ai/src/psi/ai/providers/openai/reasoning.clj` owns the shared `:off → nil` effort mapping; `components/ai/src/psi/ai/structured_output.clj` owns Codex transport/capability composition and leaves the catalog context window unchanged. Use these boundaries when evaluating evidence-gate results; none of these source checks establishes live backend acceptance or limits.
- 2026-11-22 — Plan ambiguity review: no new actionable ambiguity feedback; review blocked because `plan.md` and `steps.md` are absent. The existing design explicitly gates their creation on unresolved evidence. Later plan-review turns must not treat this pass as plan approval; resume plan review after those gates are resolved and the artifacts exist.
- 2026-11-22 — Plan inconsistency review: no new actionable feedback; blocked by the same missing plan/steps recorded above, not plan approval.

- 2026-11-22 — Implementation prerequisite slice: confirmed plan.md and steps.md are absent by design, then ran six direct OAuth/Codex streaming probes (two efforts × both requested ids plus sibling control). All completed with HTTP 200 and exact returned ids; sanitized evidence is in design.md. Next slice must verify runtime request-shape compatibility and settle the inherited Codex-limit qualification before creating plan/checklist artifacts. No catalog policy or code changed; these probes do not satisfy the real agent-session proof requirement. No human blocker identified.

- 2026-11-22 — Request-shape prerequisite slice: twelve live probes through the
  production Codex request builder passed (three ids × two efforts × tool/native
  structured modes); sanitized outcomes are in design.md. No production code,
  catalog, schema or dependency changed. Diagnostic script/results are ephemeral
  `/tmp/psi-269-shape-{probe.clj,results.edn}` and are not required to recover the
  evidence. Planning/checklist creation remains gated on the design's remaining
  limit qualification and full-session prerequisite; do not mistake these direct
  requests for acceptance criterion 4. No deterministic suite was run for this
  evidence-only slice; no human blocker identified.

- 2026-11-22 — Resolved the remaining planning prerequisites: explicitly retain
  the API input limit under existing Codex composition, with unknown Codex
  limits and late-compaction risk disclosed and still owned by task 265.
  Corrected the circular full-session pre-planning gate to the existing
  before-closure acceptance gate. Custom model configuration is not an
  equivalent built-in OAuth proof (`:custom?` excludes built-in treatment).
  Next slice: create/review plan.md and steps.md, then implement; neither file
  existed on entry and no implementation checklist item is claimed complete.
  Verification: inspected registry routing, Codex composition, custom-model
  schema/docs and task 265; git diff --check passed. Documentation-only slice;
  no Clojure changes or deterministic/live tests run.

- 2026-11-22 — Planning prerequisite slice: created and reviewed plan/checklist
  in-process against the resolved design and existing catalog, routing and
  provider-seam tests. No delegated review is claimed. Next slice is the
  catalog/routing/selection addition, including docs and changelog. Selection
  tests cannot establish transport; retain the downstream transport-keyed echo
  proof. No production code, dependencies or schemas changed. Verification:
  acceptance-to-step mapping reviewed and git diff --check passed; deterministic
  and live tests were not run for this planning-only pass.

- 2026-11-22 — Catalog/routing/selection slice: added both complete entries,
  native-capability keys and evidenced OAuth ids; no defaults, schemas,
  dependencies or request mechanisms changed. Catalog assertions live in
  `psi.ai.gpt-6-2-catalog-test` to keep model_registry_test.clj below 800 lines.
  Existing real registry, command, picker and profile paths cover both ids.
  Reviewed connected ai-abstract-model/OpenAI contracts: generic Model fields,
  transport dispatch and capability composition already describe the addition;
  provider spec explicitly excludes catalog contents/prices, so no spec edit.
  Definitive docs/changelog now disclose pricing and inherited-limit caveats.
  Red phase produced the expected missing-map/capability/routing failures;
  final Scry run across five affected namespaces passed 85 tests/658 assertions
  (exit 0, empty .scry-results); changed-file clj-kondo: zero errors/warnings.
  Next: request builder matrix and provider-seam dispatch proof, then four live
  turns and full bb test. Neither live acceptance nor full-suite success is
  claimed in this slice. No human blocker identified.

- 2026-11-22 — Request/dispatch slice: new `psi.ai.providers.gpt-6-2-request-test`
  covers 24 combinations (two ids × auth transports × off/high × text/tool/native
  schema) through real registry/builders and nullable OAuth infrastructure. The
  existing transport-keyed echo test now proves downstream Codex assistant text
  and positive stop outcomes for both ids; no new logic mocks. No production,
  API, schema or dependency change was needed. Focused Scry run across seven
  AI/provider/turn-runtime namespaces passed 91 tests/946 assertions (exit 0,
  empty .scry-results); changed-file clj-kondo has zero errors/warnings. Next
  slice must collect four command-driven live turns and run bb test; neither
  live acceptance nor full-suite success is claimed here. No human blocker.

- 2026-11-22 — Live/final-verification partial slice: source console
  (`clojure -M:run --nrepl 53969`) accepted both `/model openai <id>` commands
  and high/off commands. Four turns returned distinct non-empty text:
  Astra high `ASTRA-HIGH-269`, off `ASTRA-OFF-269`; Sol high `SOL-HIGH-269`,
  off `SOL-OFF-269`, with no surfaced turn errors. Original local configuration
  restored. A pre-existing ramora extension-load warning appeared at startup.
  These replies do not establish returned model ids or capture-level auth:
  the post-turn EQL provider-replies query raised StackOverflowError, so AC4
  remains unchecked. Next slice should diagnose the query shape/session scope
  and collect sanitized completed-response model/transport evidence, not infer
  returned ids from selection. No production code or tests changed.
  Focused catalog/request Scry CLI: 2 tests, 174 assertions, exit 0, empty
  .scry-results. `bb test` exceeded a 200-second execution timeout without
  output/results; no full-suite pass or task-260 attribution is claimed.
  Resume full-suite verification with a sufficiently long execution window.
  These are autonomously diagnosable verification failures, not human blockers.

- 2026-11-22 — Full-suite verification slice: completed `bb test` with exit 1;
  counts and workflow prompt-matcher cause recorded in design/plan. This is
  not the task-260 failure set. Focused catalog/request/response-mode Scry run
  passed 20 tests/336 assertions, exit 0, empty failure directory. No code,
  schema, dependencies or local configuration changed. Full-run failure files
  also contained a dispatch trace assertion involving a background-jobs event;
  directory contents changed between inspections, so do not attribute that
  additional artifact to this run without isolated reproduction. Next pass:
  isolate baseline verification and recover live returned-id/auth evidence;
  neither AC4 nor green full-suite acceptance is claimed. No human blocker.

- 2026-11-22 — Baseline-attribution slice: isolated pre-addition commit
  `b5bc7d8bf` reproduces all five workflow failure/error vars with identical
  structured summaries to current `3c2f67a4a`; counts are recorded
  in design/plan. Command: `bb clojure:test:scry --namespace
  psi.agent-session.workflow-implementation-routing-test --namespace
  psi.agent-session.workflow-task-lifecycle-implementation-gate-test`. No production/test changes or new mocks; no credentials or
  local configuration touched. Next slice still needs sanitized live returned
  model/auth evidence and final coherence review. Do not rerun baseline work
  or repair the unrelated workflow matcher as part of this task. Verification:
  both focused Scry runs exit 1 as expected; parsed EDN comparison is equal;
  git diff --check passed. No human blocker identified.

- 2026-11-22 — Final live/coherence slice: repeated four console-command OAuth
  turns and recovered exact returned ids/completed status/nil errors (sanitized
  table in design.md). The capture query needs explicit session identity in
  query-in's third argument and nested reply fields, using app-runtime's actual
  ctx; no provider/runtime patch was needed. Original config restored exactly.
  Reviewed additive code, connected specs and definitive docs; defaults and
  sibling models unchanged. Final focused Scry: 20 tests/336 assertions pass,
  exit 0, empty failure directory; task-changed Clojure lint: zero warnings/errors.
  Prior full-suite baseline attribution stands. No schema/dependency changes,
  new mocks or remaining implementation work; ready for review, not a claim of
  live API-key verification or verified Codex capacity.

- 2026-11-22 — Implementation review: no new actionable issues. Independent
  focused verification: 104 tests/988 assertions pass; changed Clojure lint clean.

- 2026-11-22 — Test review: added 1 step to be addressed.

- 2026-11-22 — addressed 1 review step: GPT-6.2 dispatch uses real provider
  logic with nullable HTTP response data; reconciled plan. Wrong-transport
  mutation failed both content assertions, then removed. Focused Scry: 21
  tests/328 assertions pass; lint clean. Design and task 266 unchanged.

- 2026-11-22 — Test re-review: no new actionable issues; focused Scry verification
  passes 105 tests/980 assertions.

- 2026-11-22 — Test-shaper review of extraction `7975e2711`: no new actionable
  issues; focused verification including the extracted Codex namespace passes
  105 tests/980 assertions.

- 2026-11-22 — Documentation review: no new actionable issues.

- 2026-11-22 — Code-shaper review: no new actionable issues.

- 2026-11-23 — Closed as completed at the user's request after successful
  implementation, test, test-shaper, documentation and code-shaper reviews
  and post-review knowledge extraction. All checklist items are complete;
  final focused review verification passed 105 tests/980 assertions. The
  full suite is not green: recorded workflow failures were reproduced before
  the addition. Live API-key execution and Codex capacity remain unverified;
  pricing remains flat estimates rather than tier-aware or OAuth billing.
  These qualifications remain documented, not resolved by closure.
