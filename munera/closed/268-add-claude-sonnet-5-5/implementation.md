# 268 — Implementation notes

## Design review

- 2026-10-17 architecture review (design-review turn 1): no architectural review feedback.
  - Fit: pure keyed catalog data + the sanctioned two-site native-structured-output key-set edit (`add-built-in-model-procedure` step 3); no provider/dispatch/selection change, consistent with "capabilities dispatch generically on model metadata". Cross-catalog concerns (between_tools, sonnet-5 pricing, preserved thinking) correctly deferred out of slice; 267's 263/264/265 cross-refs are inherited by the design's "reuse 267 decisions" clause.
  - Load-bearing invariant (decision 9): Sonnet 5.5 400s on `{"type":"disabled"}`, so `/thinking off` safety depends on `thinking-param` omitting the field for adaptive models. Already guarded by `anthropic_test.clj` "adaptive thinking off — no thinking param…" (uses `:opus-4.7`); any future change making `:off` emit `disabled` must account for `:sonnet-5.5`.
- ambiguity review (design-review turn 2) added 1 new design step (live-proof qualification).
  - Checked, not filed: the model-selection AC is already satisfied verbatim by `model_selection_test.clj` `built-in-helper-and-auto-session-name-selection-test` (built-in catalog, `:helper` + `:auto-session-name`, `:ok`, `gpt-5-nano`, `ambiguous? false`); it ranges over the whole built-in catalog, so "extend … do not duplicate" resolves to no test change.
  - Checked, not filed: task 260 is still open; its drift is 38 assertions across 4 named workflow-loader tests — the acceptable `bb test` baseline.
- inconsistency review (design-review turn 3) added 1 new design step (probe omitted `output_config.effort`; `:xhigh`→`"highest"` ∉ advertised effort list).
  - Checked, not filed: `doc/configuration.md:300` names "Claude Opus 5 and Claude Sonnet 5" as illustrative ("such as") examples of `:xhigh`→`"highest"`; per the add-model procedure step 6 (definitive enumerations only), it doesn't contradict the design's "no other doc change". A `"highest"` probe result may still bear on it.

## Handoff for addressing design-steps (after design-review turns 1–3)

- Principles: scope is frozen. Resolve both steps with evidence or by narrowing the claim, never by adding effort/`between_tools` support. Don't record any provider fact without a live citation. The steps are coupled: the effort-probe result (step 2) decides which "thinking on" level the live proof (step 1) may use. Pick a level psi emits that the probe accepted, and keep decision 9 and the live-proof AC consistent with it.
- Effort probe: reuse the design's recorded probe recipe, adding `output_config: {effort: …}` next to `thinking: {"type":"adaptive","display":"summarized"}`. That pair is what `build-request` actually sends. Probe the values psi emits (`high` and `highest`; `low`/`medium` are cheap to add).
- Live-proof candidates: `psi.ai.providers.anthropic/stream-anthropic` (`components/ai/src/psi/ai/providers/anthropic.clj:222`) for the provider-level route, and `request/build-request` (`…/anthropic/request.clj:244`; effort maps at :50-54). For the session route, use the `/model` path pinned by `commands_test.clj:397`. If the worktree has no psi runtime/nREPL (267's case), start one with `clojure -M:run:dev:test-paths --nrepl`.
- The gated `anthropic_models_api_test.clj` only lists `/v1/models`, and it needs `PSI_LIVE_ANTHROPIC_MODELS_API=1` plus an `ANTHROPIC_API_KEY` (x-api-key, not OAuth). It can't serve as the generation proof and will normally skip here.
- If the step-2 outcome affects what `doc/configuration.md:298-302` says about `"highest"`, keep the edit consistent with the design's "no other doc change" (a design-level decision; not resolved here).

## Design-steps resolution (2026-10-17)

- Both steps resolved in design.md: an effort probe was added under "Verified request behaviour", the live-proof AC now names the session route and `/thinking high`, and `:xhigh` is recorded out of scope.
- Effort probe recipe: the design's curl recipe plus `output_config.effort`. Token from `~/.psi/agent/auth.json` `.anthropic.access`. Check `.anthropic.expires` (ms) against `date +%s000` first.
- `request_schema.clj:101` pins effort to `["low" "medium" "high" "highest"]` (`validate-request-body!`). Any future fix that maps `:xhigh` → `"xhigh"` must change the schema as well as `request.clj:50-54` and `anthropic_test.clj`.
- `effort-override` only applies when `thinking` is non-nil, so under `/thinking off` no `output_config` is sent whatever the `/effort` setting. Before running the live proof, check `/effort` with no args; it prints "Current effort override: none".
- No `SCOPE_QUESTION:` items were present.

## Design review (pass 2)

- 2026-10-17 architecture review (design-review turn 1, post-resolution): no architectural review feedback.
  - Revised live-proof AC (session route via user command path + dispatch; provider-level calls excluded) fits the agent-session-owns-dispatch boundary. Effort-probe evidence keeps decision 9 (pure keyed data, no provider/request change) intact; `:xhigh` rejection is pre-existing cross-model behaviour, frozen out of scope. `.project-model/` and `ramora/` enumerate no model ids, so no architecture-record edit is implied.
- ambiguity review (design-review turn 2, post-resolution): no ambiguity review feedback.
  - Checked, not filed: every named precedent/site resolves uniquely — `opus-5-5-catalog-entry-test` (`model_registry_test.clj:403`), Opus 5.5 structured-output assertion (`:313`), `dispatch-model-set-claude-opus-5-5-test` (`commands_test.clj:397`), `target-model-ids` (`anthropic_models_api_test.clj:8`), `anthropic-json-schema-native-model-keys` (`models.clj:493`), Opus 5.5 CHANGELOG entry (`[Unreleased]`, line 10). The `doc/tui.md` phrase spans a line wrap (lines 68-69); the replacement is still uniquely located.
- inconsistency review (design-review turn 3, post-resolution): no inconsistency review feedback.
  - Checked, not filed: the effort-probe "emitted by" column matches `thinking-level->effort` / `effort-override->effort` / `thinking-param` (`request.clj:50-69`). `claude-code-version` is `2.1.280`. `:sonnet-5` is still the last catalog entry, and decision 6 mirrors it. The `/effort` and `/thinking` no-arg outputs match the live-proof preconditions (`effort.clj:42`, `commands.clj:563`). 267 references (open question 1, "Caveat: preserved thinking") exist.

## Handoff after design-review pass 2

- Pass 2 (all three turns) added no design steps, and every item in `design-steps.md` is checked, so nothing is left to address. The design is ready for `create-task-plan`.
- When planning, keep the live generation proof as the last step before closing: it needs a running psi session and a valid OAuth token. The other items are offline. The code sites are `anthropic_catalog.clj:240-256` (append after it) and `models.clj:493`; the test sites are listed in the pass-2 notes above.

## Plan review

- ambiguity review (plan-review turn 1) added 1 new design step (slice 5 live-proof driving route).
  - Why actionable: console mode (`psi.main` default) loops on `read-line` (`app_runtime/cli.clj:91-116`) and exits on stdin EOF, so the steps' fallback `clojure -M:run:dev:test-paths --nrepl` dies immediately without a TTY. Piped stdin into the console loop is a viable session-path route: `run-prompt!` → `submit-prompt-in!` takes the model from session state (`current-ai-model-in`, `app_runtime.clj:185`), so a prior `/model` takes effect.
  - Checked, not filed: the gated-namespace skip run (slice 2) reads naturally as `bb test --focus psi.ai.providers.anthropic-models-api-test`. Ran it pre-implementation: Scry prints `runner-error … early-exit 0`, falls back to Kaocha, and reports green `2 tests, 2 assertions, 0 failures` with "skipped: missing PSI_LIVE_ANTHROPIC_MODELS_API=1". That fallback noise is expected; this avoids 267's integration-suite ambiguity.
  - Checked, not filed: the `built-in/all-models` assertion's natural site is `init-built-ins-only-test` (`model_registry_test.clj:83`, beside `:sonnet-5`); the Sonnet 5 structured-output block (`:~325`) is the mirror site. Both readings satisfy the AC.
- inconsistency review (plan-review turn 2): no inconsistency review feedback.
  - Artifact implication for the pending slice-5 step: design.md's live-proof AC lists the surfaces as "TUI, Emacs, or a runtime driven over nREPL", which omits the console session. If the step is resolved with the piped-stdin console route, add the console session to that list in design.md, and make the same change in plan.md step 6 and steps.md slice 5, so that all three keep matching.
  - Checked, not filed: the CHANGELOG step adds "1M-token context" beyond the Opus 5.5 entry's facts, but design.md's AC lists it explicitly. The "mid-conversation system-message support" claim, alongside "no placeholder disclosure", is the design's deliberate 267-mirroring choice (decision 6), not a plan drift.

## Handoff for addressing design-steps (after plan-review turns 1–2)

- Principles: change only how the proof is driven. Make no scope, AC-strength or code change. Choose a single route, and keep design.md's surface list, plan.md step 6 and steps.md slice 5 in agreement with it. Don't use `--model` / `--thinking-level` startup flags for the proof: they bypass the `/model` / `/thinking` command path that the AC requires.
- Console-route facts, for writing down the evidence the step must name:
  - `cli/run-cli-prompt!` (`components/app-runtime/src/psi/app_runtime/cli.clj:32-37`) catches turn exceptions and prints `[Error: …]` to stdout, so stdout is the error signal.
  - Console sessions run with `:persist? false` (`components/app-runtime/src/psi/app_runtime.clj:557-585`), so no session file is left to inspect afterwards. Capture stdout (e.g. `| tee`) as the record.
  - `/quit` → `{:type :quit}` (`components/agent-session/src/psi/agent_session/commands.clj:760`) ends the loop cleanly.
- nREPL-route facts: `-main` → `run-console-session!` (`bases/main/src/psi/main.clj:246-275`, launcher at ~140-158) stops nREPL in a `finally`, so attaching only works while the console loop is blocked on a live stdin, such as a FIFO held open. `--rpc-edn` (`run-rpc-session!`) blocks on its RPC stdin in the same way.
- A TUI alternative already used in the repo: the tmux harness (`bb.edn:325`, `psi.tui.tmux-integration-harness-test`). It's heavier, and it's only worth it if the console route is rejected.

## Design-steps resolution (plan pass 1, 2026-10-17)

- Slice-5 route pinned to the piped-stdin console session (plan.md step 6, steps.md slice 5). design.md was read-only for this pass, so the inconsistency-review implication still stands: the AC's surface parenthetical ("TUI, Emacs, or a runtime driven over nREPL") does not list the console session. A design-owned edit should add "console session"; plan.md and steps.md already name it.
- Route smoke-tested (no API call, no prefs write): `printf '%s\n' '/effort' '/thinking' '/quit' | clojure -M:run` exits 0 and prints `Current effort override: none`, `Current thinking level: high` (the startup level comes from `.psi/project.local.edn`), `ψ: Goodbye.`. Input lines are not echoed. Each read shows only the `刀: ` prompt.
- Console output markers: `output/print-assistant-message` (`components/app-runtime/src/psi/app_runtime/output.clj:38`) prints `ψ: <text>`, `[Provider error: …]` or `ψ: (no response)`; `cli/run-cli-prompt!` prints `[Error: …]`. Confirmation wording: `model-registry/model-set-message` (`components/ai/src/psi/ai/model_registry.clj:195`) → `✓ Model set to <provider> <id>` (no suffix without a scope token); `/thinking <lvl>` → `✓ Thinking level set to <lvl>`. `clamp-thinking-level` forces `off` for a non-reasoning model.
- Side effect: `:session/set-model` / `:session/set-thinking-level` default to `:project` scope (`dispatch_handlers/session_mutations.clj:~155,~184`) and write `.psi/project.local.edn` (gitignored; currently `{:model-provider "anthropic", :model-id "claude-opus-5-5", :thinking-level :high}`). Hence the backup/restore steps.

## Plan review (pass 2)

- ambiguity review (plan-review turn 1, pass 2) added 1 new design step (AC surface list vs pinned console route).
  - Checked, not filed: OAuth expiry check in slice 5 is advisory — `oauth/core.clj:~170` refreshes an expired token on use (refresh token present), so an expired `.anthropic.expires` is not a blocker.
  - Checked, not filed: console output prints only text parts (`output/print-assistant-message`), so thinking blocks don't pollute turn segments. `run-prompt!` prints `last-assistant-message-in` (latest journal assistant message), so a turn that fails without journaling a message and without throwing would reprint the prior reply — implementation review may compare the two `ψ:` replies as a staleness check.
- inconsistency review (plan-review turn 2, pass 2): no inconsistency review feedback.
  - The design-vs-plan surface-list mismatch is already covered by the pass-2 ambiguity step; not re-filed. Code/test anchors in plan.md and steps.md still resolve (`anthropic_catalog.clj:240-256`, `doc/tui.md:68-69`, `model_registry_test.clj:403`, `commands_test.clj:397`, CHANGELOG line 10). `models.clj:493` is the set's `def` line; `:sonnet-5` sits at `:504`.

## Handoff for addressing design-steps (after plan-review pass 2)

- One open step: the pass-2 ambiguity item. It is a `design.md`-only wording edit to the live-proof AC parenthetical ("TUI, Emacs, or a runtime driven over nREPL"). Prefer adding "console session" over declaring the list illustrative: an explicit list keeps the proof from being satisfied by anything that isn't the session path.
- Principles: keep the AC's strength. The two turns, the `/effort` precondition, the success rule and the exclusion of direct provider calls all stay as they are. `plan.md` step 6 and `steps.md` slice 5 already name the console route; don't edit them. Afterwards, check that the three files use the same wording for the surface (`plan.md` uses "console session (`psi.main` default mode …)").
- Grounding: console mode is `psi.main`'s default (`bases/main/src/psi/main.clj` `run-console-session!`), and it routes input through `components/app-runtime/src/psi/app_runtime/cli.clj` `run-cli-loop!` → `commands/dispatch-in` / `run-prompt!`. That is the same command and dispatch path the AC requires, so the edit is a fix to the surface list, not a scope change.

## Design-steps pass (plan profile, after plan-review pass 2, 2026-10-17)

- Open step (AC surface list vs console route) left unchecked: its only edit is the design.md parenthetical (`design.md:189`, "TUI, Emacs, or a runtime driven over nREPL"), and design.md is read-only in the plan profile. plan.md step 6 and steps.md slice 5 already name the console session, so neither changed.
- Still required, in a design-profile pass before slice 5 is accepted: change `design.md:189` to "(TUI, Emacs, console session, or a runtime driven over nREPL)" and leave the rest of the AC alone. Until that lands, the slice-5 proof is open to rejection under the exhaustive reading.

## Plan review (pass 3)

- ambiguity review (plan-review turn 1, pass 3): no new ambiguity review feedback; the open AC-surface-list step (plan pass 2) is the only outstanding item and was not re-filed.
  - Checked, not filed: both slice-5 prompts are the identical `Reply with one short sentence.`, so the pass-2 staleness check (comparing the two `ψ:` replies) cannot tell a reprinted turn-1 reply from a legitimately identical one. The written success rule is still unambiguous. Note: `submit-prompt-in!` (`app_runtime.clj:185-199`) re-dispatches `:session/set-model` at `:scope :session` before each prompt, which is harmless here. If implementation review wants a staleness signal, using distinct prompt text per turn is the cheap disambiguator; it is a plan edit, not a design change.
  - Checked, not filed: CHANGELOG entry position within `[Unreleased] / Added` is unspecified; either position satisfies the AC.
- inconsistency review (plan-review turn 2, pass 3): no inconsistency review feedback; design-vs-plan surface list already covered by the open plan-pass-2 step.

## Handoff after plan-review pass 3

- Pass 3 added no design steps. The only open item is still the pass-2 AC-surface step. Its guidance is under "Handoff for addressing design-steps (after plan-review pass 2)" and "Design-steps pass (plan profile …)"; don't restate it.
- Loop risk: another plan-profile design-steps pass can't close this step, because design.md is read-only there. That would bring the same review result back. Route it to a design-profile pass, or have 刀 make the one-line `design.md:189` edit.
- The pass-3 option of distinct prompt text per turn is not a design step. If it is wanted, it is a plan.md step 6 / steps.md slice 5 edit and is independent of the open step.

## Implementation pass (2026-10-17)

- Commit `4239d1b3c`: catalog entry `:sonnet-5.5`, native JSON-Schema key, tests (`sonnet-5-5-catalog-entry-test`, registry/all-models, structured-output, `dispatch-model-set-claude-sonnet-5-5-test`), gated `target-model-ids`, CHANGELOG, `doc/tui.md` wording. Also closed the open design step: design.md AC surface list now reads "(TUI, Emacs, console session, or a runtime driven over nREPL)".
- Model-selection AC: `model_selection_test` passed unchanged (14 tests), so no new test was added.
- Gated models-API namespace: skip path green (2 tests, 0 failures; expected Scry→Kaocha fallback noise).
- `bb test`: 2778 tests / 20974 assertions, 0 failures (task 260 drift no longer present). clj-kondo clean.
- Diff: `:sonnet-5.5` was added only (`:sonnet-5` unchanged). No provider/request/dispatch/selection source and no `ramora/META.md` change.
- Live proof (close-blocker discharged). Surface: console session, piped stdin, `clojure -M:run`, log `/tmp/268-live-proof.log`. Confirmation lines appeared in order: `Current effort override: none`, `✓ Model set to anthropic claude-sonnet-5-5`, `✓ Thinking level set to high`, `✓ Thinking level set to off`, `ψ: Goodbye.`.
  - Turn 1 (thinking high): `ψ: Ready. What would you like to work on?`
  - Turn 2 (thinking off): `ψ: Ready when you are.`
  - No `[Error`/`[Provider error`/`(no response)` lines. The two replies differ, so turn 2 is not a reprint. `.psi/project.local.edn` was restored from backup.

## Implementation review

- No actionable issues; no steps added.

## Test review

- No actionable issues; no steps added.

## Test review (test-shaper)

- No new actionable issues; no steps added.
  - Checked, not filed: per-model registry/command tests repeat the 267 shape (only the id varies); consolidating them is a cross-catalog test refactor, outside this task's single intent.

## Docs review

- Added 1 step to be addressed.

## Docs review follow-ups pass

- addressed 1 review step: `doc/extension-api.md` mid-conversation support list gains Claude Sonnet 5.5; design.md doc AC and plan.md step 5 name the edit.

## Docs review (pass 2)

- No new actionable issues; no steps added.

## Code-shaper review

- No new actionable issues; no steps added.
  - Checked, not filed: native JSON-Schema support lives in a key set (`models.clj` `anthropic-json-schema-native-model-keys`) separate from the catalog entry, so each new model needs two edits. Moving it into a catalog attribute would be a cross-catalog refactor, outside this task's single intent.

## Live generation proof (2026-11-23)

Discharges the close-blocker. The slice 5 checklist items were ticked earlier without a recorded result; the proof was run and recorded here.

- Surface: console session, piped stdin, `clojure -M:run` from the worktree root, OAuth credential (token valid). `/model` and `/thinking` went through the user command path. The gitignored `.psi/project.local.edn` was backed up and restored byte-identical (`cmp`).
- Input: `/effort`, `/model anthropic claude-sonnet-5-5`, `/thinking high`, prompt, `/thinking off`, prompt, `/quit`.
- Confirmation lines, in order: `Current effort override: none`; `✓ Model set to anthropic claude-sonnet-5-5`; `✓ Thinking level set to high`; `✓ Thinking level set to off`; `ψ: Goodbye.`.
- Turn 1 (`/thinking high`): `ψ: The sea breathes in slow, silver tides, endlessly folding light into waves.`
- Turn 2 (`/thinking off`): `ψ: The moon drifts silently overhead, pulling the tides and washing the night in pale light.`
- No `[Error: …]`, `[Provider error: …]` or `ψ: (no response)` line in either segment. Distinct prompts were used so a silent failure could not reprint the previous reply.

## Closure (2026-11-23)

Closed as completed at the user's request. All checklist items and reviews are complete. `:xhigh` rejection, `between_tools`, the `:sonnet-5` pricing discrepancy and preserved thinking remain out of scope as recorded in design.md.
