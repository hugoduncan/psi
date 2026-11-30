# Plan — 268 Add Claude Sonnet 5.5

## Approach

Pure catalog-data change following the Opus 5.5 precedent (task 267)
and `mementum/memories/add-built-in-model-procedure.md`. All provider
facts are verified in design.md (live `/v1/models` probe, live
`/v1/messages` request-shape and effort probes, and the pricing page —
all 2026-10-17).

1. Add a `:sonnet-5.5` entry to `anthropic_catalog.clj` immediately
   after `:sonnet-5` (append site: `anthropic_catalog.clj:240-256`),
   using the attribute table in design.md decisions 1–7 verbatim
   (verified pricing 2.0/10.0/0.1/2.5; `:context-window 1000000` from
   `max_input_tokens`, never mirrored; `:max-tokens 128000`).
2. Add `:sonnet-5.5` to `anthropic-json-schema-native-model-keys`
   (`models.clj:493`), immediately after `:sonnet-5`.
3. Tests: dedicated `sonnet-5-5-catalog-entry-test` pinning the full
   attribute table plus registry/structured-output assertions in
   `model_registry_test.clj` (mirroring `opus-5-5-catalog-entry-test`
   at `:403` and the structured-output assertion at `:313`); a user
   command-path test in `commands_test.clj` (mirroring
   `dispatch-model-set-claude-opus-5-5-test` at `:397`); and
   `"claude-sonnet-5-5"` in `target-model-ids`
   (`anthropic_models_api_test.clj:8`, gated; skip path stays green).
4. Model-selection acceptance criterion is expected to be already
   satisfied: `built-in-helper-and-auto-session-name-selection-test`
   ranges over the whole built-in catalog (implementation.md,
   design-review pass 1). Verify by running it after the catalog change;
   add nothing unless it fails or does not cover the criterion.
5. CHANGELOG `[Unreleased] / Added` entry shaped like the Opus 5.5
   entry; `doc/tui.md` lines 68-69: "the latest Anthropic
   adaptive-thinking model" → "the latest Anthropic Opus model";
   `doc/extension-api.md` mid-conversation system-message support list
   gains "Claude Sonnet 5.5". No other doc change
   (`doc/configuration.md` `:xhigh` paragraph stays).
6. Live generation proof (close-blocker, last step): two real
   agent-session turns on `claude-sonnet-5-5` in one session of a
   running psi, through the user command path and dispatch —
   (a) `/model anthropic claude-sonnet-5-5`, `/thinking high`, prompt;
   (b) `/thinking off`, prompt. Precondition: `/effort` reports `none`.
   Success per turn: non-empty assistant text, no error surfaced.
   Record surface and results in implementation.md. Provider-level
   nREPL calls or catalog probes do not qualify.
   **Route (single, pinned):** the console session (`psi.main` default
   mode, repo-local source) with the line sequence piped to stdin, run
   from the worktree root:

   ```bash
   printf '%s\n' '/effort' '/model anthropic claude-sonnet-5-5' \
     '/thinking high' 'Reply with one short sentence.' \
     '/thinking off' 'Reply with one short sentence.' '/quit' \
     | clojure -M:run 2>&1 | tee /tmp/268-live-proof.log
   ```

   `cli/run-cli-loop!` reads each line as typed input: slash lines go
   through `commands/dispatch-in`; other lines go through `run-prompt!`,
   which blocks until the turn ends and takes the model from session
   state. Use `clojure -M:run`, not the installed `psi` launcher (which
   may not carry the new catalog entry), and no `--model` /
   `--thinking-level` flags (they bypass the command path). The captured
   log is the evidence. Expected lines, in order: `Current effort
   override: none`, `✓ Model set to anthropic claude-sonnet-5-5`,
   `✓ Thinking level set to high`, turn-1 reply, `✓ Thinking level set
   to off`, turn-2 reply, `ψ: Goodbye.`. Prompt lines are not echoed, so
   each turn's output is the segment between its surrounding
   confirmations: turn 1 between `✓ Thinking level set to high` and
   `✓ Thinking level set to off`, and turn 2 between `✓ Thinking level
   set to off` and `ψ: Goodbye.`. A turn succeeds iff its segment holds a
   `ψ: <non-empty text>` reply and no `[Error: …]`, `[Provider error: …]`
   or `ψ: (no response)` line. Any other expected line missing or
   different (e.g. `Unknown model: …`, or thinking clamped to `off`)
   fails the proof.
   `/model` and `/thinking` with no scope token persist to the
   gitignored `.psi/project.local.edn`; back it up before the run and
   restore it afterwards.

No provider, request, dispatch, or model-selection code change
(design decision 9, established by the probe tables): every request
shape psi emits for `:off` through `:high` is accepted; the `:xhigh` →
`"highest"` rejection is pre-existing cross-model behaviour, out of
scope. No `claude-code-version` bump (2.1.280 accepted live).

## Key decisions

- Model id `claude-sonnet-5-5`, verified live against `GET /v1/models`
  rather than inferred (memory step 1 close-blocker discharged in
  design.md).
- Pricing, limits, and capability flags are verified — single exception
  `:supports-mid-conversation-system-messages true`, a sanctioned
  placeholder mirroring `:sonnet-5` / `:opus-5.5` (design decision 6;
  deferred, not a close-blocker).
- Thinking level for the live proof is `:high` (probe-accepted);
  `:xhigh` does not qualify (known rejection, out of scope).
- Live-proof surface is the piped-stdin console session (step 6): one
  command, typed-input semantics through `commands/dispatch-in` and
  `run-prompt!`, stdout as the evidence. The rejected alternatives were
  nREPL driving (no public prompt entry point; `--nrepl` overwrites and
  then deletes the cwd `.nrepl-port`) and the TUI tmux harness (heavier,
  pane-scraping evidence).
- Mirror the 267 test structure; do not invent new test files.
- Catalog diff is additive; `:sonnet-5`'s row is not edited (its
  pricing discrepancy is a recorded out-of-scope follow-up).

## Risks

- `:supports-mid-conversation-system-messages` is unverified; pinned by
  the catalog-entry test so it cannot drift unnoticed.
- The gated live models-API test skips without credentials
  (`PSI_LIVE_ANTHROPIC_MODELS_API=1` + `ANTHROPIC_API_KEY`); it cannot
  serve as generation proof. Mitigated: the id is live-verified and the
  live generation proof is a separate explicit step.
- The live proof needs a valid OAuth token (check `.anthropic.expires`
  in `~/.psi/agent/auth.json` against `date +%s000` first). The pinned
  piped-console route (step 6) starts its own runtime, so no
  pre-existing psi session or nREPL is needed. Do not try to launch a
  console and attach to it later: without a terminal it reads EOF at
  once and exits, stopping any `--nrepl` server with it.
- `bb test` baseline: task 260's known drift (38 assertions across 4
  workflow-loader tests) is acceptable if still open.

## Slice order

1. Catalog entry + native JSON-Schema key membership.
2. Tests (catalog/registry, structured output, command path, gated live
   target id, model-selection verification).
3. CHANGELOG + `doc/tui.md` wording fix.
4. Verification: `bb test`, lint, additive-diff check.
5. Live generation proof (two session turns via the piped console
   route), recorded in implementation.md.
