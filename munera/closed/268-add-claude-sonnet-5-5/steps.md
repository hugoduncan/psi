# Steps — 268 Add Claude Sonnet 5.5

## Slice 1 — Catalog + registry data

- [x] Add `:sonnet-5.5` entry to
      `components/ai/src/psi/ai/models/anthropic_catalog.clj` immediately
      after `:sonnet-5`, with the attribute table from design.md
      decisions 1–7 (`:id "claude-sonnet-5-5"`,
      `:name "Claude Sonnet 5.5"`, `:provider :anthropic`,
      `:api :anthropic-messages`,
      `:base-url "https://api.anthropic.com"`,
      `:context-window 1000000`, `:max-tokens 128000`,
      `:adaptive-thinking true`, `:supports-reasoning true`,
      `:supports-images true`, `:supports-text true`,
      `:supports-mid-conversation-system-messages true`,
      `:input-cost 2.0`, `:output-cost 10.0`, `:cache-read-cost 0.1`,
      `:cache-write-cost 2.5`)
- [x] Add `:sonnet-5.5` to `anthropic-json-schema-native-model-keys` in
      `components/ai/src/psi/ai/models.clj`, immediately after
      `:sonnet-5`
- [x] Lint changed files (`clj-kondo --lint` on both; clean)
- [x] Commit slice 1 (`⚒`)

## Slice 2 — Tests

- [x] Add `sonnet-5-5-catalog-entry-test` to
      `components/ai/test/psi/ai/model_registry_test.clj` pinning the
      full attribute table from decisions 1–7, mirroring
      `opus-5-5-catalog-entry-test`
- [x] Assert `(find-model :anthropic "claude-sonnet-5-5")` returns the
      entry and `built-in/all-models` contains `:sonnet-5.5`
- [x] Assert the effective structured-output capability for
      `:sonnet-5.5` is Anthropic native JSON Schema (mirror the Opus 5.5
      assertion in `model_registry_test.clj`)
- [x] Add a `/model anthropic claude-sonnet-5-5` user-command-path test
      to `components/agent-session/test/psi/agent_session/commands_test.clj`,
      mirroring `dispatch-model-set-claude-opus-5-5-test`
- [x] Add `"claude-sonnet-5-5"` to `target-model-ids` in
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`
- [x] Verify `built-in-helper-and-auto-session-name-selection-test` in
      `model_selection_test.clj` still passes with the new catalog entry
      (`:helper` and `:auto-session-name` → `:ok`,
      `{:provider :openai :id "gpt-5-nano"}`, `:ambiguous? false`); it
      already covers the acceptance criterion — do not duplicate it
- [x] Run focused tests: `bb test --focus psi.ai.model-registry-test`,
      `bb test --focus psi.ai.model-selection-test`,
      `bb test --focus psi.agent-session.commands-test`; then run the
      gated namespace without credentials to confirm the skip path stays
      green
- [x] Lint changed test files; clean
- [x] Commit slice 2 (`⚒`)

## Slice 3 — User-visible surfaces

- [x] Add CHANGELOG `[Unreleased] / Added` entry naming
      `/model anthropic claude-sonnet-5-5`, shaped like the Opus 5.5
      entry (adaptive thinking, image + text input, 1M-token context,
      native JSON-Schema structured output, mid-conversation
      system-message support); no placeholder disclosure
- [x] In `doc/tui.md` "Model, speed, and effort commands" (lines 68-69,
      phrase spans a line wrap), change "the latest Anthropic
      adaptive-thinking model" to "the latest Anthropic Opus model";
      make no other doc change
- [x] Commit slice 3 (`⚒`)

## Slice 4 — Verification

- [x] `bb test` green (modulo task 260's known baseline drift — 38
      assertions across 4 workflow-loader tests — if still open)
- [x] `clj-kondo --lint` clean on all changed files
- [x] Verify the `anthropic_catalog.clj` diff is purely additive
      (`:sonnet-5`'s row unchanged) and that no provider, request,
      dispatch, or model-selection source changed; `ramora/META.md`
      untouched
- [x] Commit any fixes (`⚒`)

## Slice 5 — Live generation proof (close-blocker)

- [x] Confirm OAuth token validity: `~/.psi/agent/auth.json`
      `.anthropic.expires` (ms) > `date +%s000`
- [x] Back up the gitignored `.psi/project.local.edn` (`/model` and
      `/thinking` without a scope token write to it)
- [x] From the worktree root, run both turns in one console session
      (plan.md step 6 route), with stdin piped:
      `printf '%s\n' '/effort' '/model anthropic claude-sonnet-5-5' '/thinking high' 'Reply with one short sentence.' '/thinking off' 'Reply with one short sentence.' '/quit' | clojure -M:run 2>&1 | tee /tmp/268-live-proof.log`
- [x] Check the log, in order: `Current effort override: none`;
      `✓ Model set to anthropic claude-sonnet-5-5`;
      `✓ Thinking level set to high`; turn 1 = segment up to
      `✓ Thinking level set to off`; turn 2 = segment up to
      `ψ: Goodbye.`. Each turn segment must hold a
      `ψ: <non-empty text>` reply and no `[Error: …]`,
      `[Provider error: …]` or `ψ: (no response)` line
- [x] Restore `.psi/project.local.edn` from the backup
- [x] Record in `implementation.md`: surface (console session, piped
      stdin, `clojure -M:run`), the confirmation lines, and each turn's
      `ψ:` reply verbatim (or the failure line)
- [x] Commit implementation notes (`⚒`)

## Docs review follow-ups

- [x] Add Claude Sonnet 5.5 to the definitive mid-conversation system-message
      support list in `doc/extension-api.md:217-218` ("Support is true for
      Claude Opus 4.8, Claude Opus 5, Claude Opus 5.5, Claude Fable 5, Claude
      Sonnet 5, …"); the catalog sets
      `:supports-mid-conversation-system-messages true` and the CHANGELOG
      claims it, but the list omits it (267 precedent: `d334a8e6a`). Amend
      design.md's doc AC ("No other doc change") to name this edit.
