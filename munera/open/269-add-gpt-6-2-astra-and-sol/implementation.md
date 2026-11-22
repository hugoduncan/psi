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
