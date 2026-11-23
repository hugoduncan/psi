# Munera plan

## Open tasks (suggested execution order)

Not yet started:

- `munera/open/269-add-gpt-6-2-astra-and-sol/` — add GPT-6.2 Astra and Sol as selectable built-in OpenAI models. Evidence gates resolved; implementation plan/checklist reviewed in-process. Implementation and four live OAuth agent-session proofs complete; focused verification/lint pass. Full-suite workflow failures reproduced before the addition. Ready for implementation review.
- `munera/open/268-add-claude-sonnet-5-5/` — add Claude Sonnet 5.5 (`claude-sonnet-5-5`) as a selectable built-in Anthropic model; id, limits, pricing and request shapes live-verified 2026-10-17 (no request-layer change, no client-version bump). Design-only.
- `munera/open/260-workflow-review-prompt-contract-baseline/` — repair the drift between the simplified review follow-up prompts (`7fa6522b0`) and the contract tests still pinning their deleted wording; restores a green `bb test`. Blocks full-suite validation for every other task. Design-only.
- `munera/open/261-derive-codex-model-id-test-coverage/` — derive the five hardcoded OAuth/Codex model-id test lists from the production set in `model_registry.clj` so new ids cannot silently miss coverage. Design-only; deferred from 259.
- `munera/open/262-full-suite-assertion-count-variance/` — attribute the ~709-assertion swing `bb test` reports across runs on an unchanged tree. Design-only; deferred from 259.
- `munera/open/263-catalog-context-window-semantics/` — give `:context-window` one documented meaning across the catalog; today the key holds several incompatible conventions and is read by consumers that disagree about its meaning (inventory and convention table: that task's `design.md`, Context — sole authority, do not restate the counts here). Includes a live defect: the real gate is a fixed-reserve rule (`window - 16384`), so `400000` entries cut over at `383616`, past their 272,000 input limit. Must reconcile with 265's transport dimension. Design-only; deferred from 259.
- `munera/open/264-tiered-pricing-cost-understatement/` — the footer's `$` total applies flat catalog rates unconditionally: it understates spend up to 2x for `gpt-6-astra` above 272K input tokens, and on the OAuth/Codex transport (every codex-routed entry) it is notional, since those sessions bill against the ChatGPT plan rather than per token. Verify the billing basis, then model or disclose. Design-only; deferred from 259.
- `munera/open/265-transport-aware-context-window/` — `with-openai-codex-transport` overrides `:api`/`:base-url`/capability but not `:context-window`, so codex-routed models carry a Chat Completions-documented window onto a backend whose real window is unevidenced; risks late compaction on the only path OAuth sessions use. Design-only; deferred from 259.
- `munera/open/249-workflow-resume-validation-error/` — clarify or improve workflow resume behavior when a run is `:running` rather than blocked. Design-only; auto-generated and pending human review.
- `munera/open/202-document-at-bounds-in-scheduler-doc/` — (from master) document the resolved-millisecond-delay absolute `:at` bounds in `doc/scheduler.md`. NNN collides with closed `202-reusable-review-follow-up-step` (left as-is per convention).
- `munera/open/206-emacs-buffer-local-widget-mutation-timers/` — move Emacs widget-projection mutation watchdog timers from a module-global hash into buffer-local `psi-emacs-state` and cancel them in `psi-emacs--teardown-buffer`, fixing orphaned/non-deterministic/cross-buffer timers when a psi buffer is killed mid-mutation. Design-only.
- `munera/open/203-task-lifecycle-chained-workflow/` — renumbered from 198 (NNN collision with closed `198-fix-tool-metrics-empty-tools-map`); new orchestration workflow chaining review-task-design → create-task-plan → review-task-plan → implement-task → review-task-implementation. Design-only; open questions on stage gating and context threading.
- `munera/open/197-ui-action-invocation/` — renumbered from 191 (NNN collision); side-effecting UI action invocation deferred from closed 190/194 UI work.
- `munera/open/244-migrate-footer-query-in-with-redefs-to-resolver-seam/` — migrate the `session/query-in` `with-redefs` (logic-boundary) in `rpc-prompt-footer-updated-tolerates-keyword-sentinel-values-test` onto the Pathom resolver/query seam; tracks the standing `¬mock/¬stub` violation task 243 excluded from its frozen scope. Design-only.
- `munera/open/266-migrate-response-mode-test-to-provider-seam/` — migrate the 16 logic-boundary `with-redefs` sites in `response_mode_test.clj` (`execute-live-turn!` / `do-stream!` / `execute-response-in`) onto the per-ctx `:provider-registry` seam, and replace the capture-atom interaction assertion on provider dispatch with a state assertion. Same class as 243/244; the seam is already threaded into the affected test. Design-only; deferred from 259.
- `munera/open/021-emacs-session-tree-buffer-with-magit-sections/`


## Conventions

- `munera/open/` is the canonical source of truth for active work; this file curates order only.
- Completed or abandoned tasks live under `munera/closed/` (no completed-vs-abandoned distinction; reason recorded inside each task).
- Historical per-task completion notes live in git history; they are intentionally no longer duplicated here.
- NNN collisions across concurrent branches: rename, never merge. Closed-task historical collisions are left as-is.
